package server;

import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.util.Base64;
import java.util.List;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import protocol.Protocol;
import util.RSAUtil;

/*
=========================================================
CLIENTHANDLER
=========================================================

Esta clase atiende a UN cliente.

Lee lo que escribe.
Decide qué comando es.
Ejecuta la acción.
Devuelve respuesta.

AQUÍ ES DONDE HAY QUE APLICAR LA SEGURIDAD.
 */
public class ClientHandler implements Runnable {

    private final Socket socket;
    private final UserStore userStore;
    private final MessageStore messageStore;

    private UserStore.User sessionUser = null;
    private KeyPair rsaKeys;

    public ClientHandler(Socket socket, UserStore userStore, MessageStore messageStore, KeyPair rsaKeys) {

        this.socket = socket;
        this.userStore = userStore;
        this.messageStore = messageStore;
        this.rsaKeys = rsaKeys;
    }

    @Override
    public void run() {

        try (
                BufferedReader in = new BufferedReader(
                        new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8)); PrintWriter out = new PrintWriter(
                        new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true)) {

            // ================= RSA HANDSHAKE =================
            try {

                // enviar clave pública
                String publicKeyBase64 = Base64.getEncoder().encodeToString(rsaKeys.getPublic().getEncoded());

                out.println("PUBLIC_KEY " + publicKeyBase64);

            } catch (Exception e) {
                e.printStackTrace();
            }

            String line;

            while ((line = in.readLine()) != null) {
                if (line.length() > 500) {
                    out.println(Protocol.ERR + " Línea demasiado larga");
                    continue;
                }
                // =====================================================
                // TODO 1:
                // Si alguien envía una línea demasiado larga
                // (por ejemplo más de 500 caracteres),
                // rechazarla con error.
                // =====================================================

                line = line.trim();
                if (line.isEmpty()) {
                    continue;
                }

                String cmd;
                String rest = "";

                int firstSpace = line.indexOf(' ');
                if (firstSpace == -1) {
                    cmd = line.toUpperCase();
                } else {
                    cmd = line.substring(0, firstSpace).toUpperCase();
                    rest = line.substring(firstSpace + 1);
                }

                switch (cmd) {

                    case "LOGIN":
                        handleLogin(rest, out);
                        break;

                    case "SEND":
                        requireAuth(out);
                        if (sessionUser != null) {
                            handleSend(rest, out);
                        }
                        break;

                    case "LIST":
                        requireAuth(out);
                        if (sessionUser != null) {
                            handleListMine(out);
                        }
                        break;

                    case "LIST_ALL":
                        requireAuth(out);
                        if (sessionUser != null) {
                            handleListAll(out);
                        }
                        break;

                    case "QUIT":
                        out.println(Protocol.OK + " Bye");
                        return;

                    default:
                        out.println(Protocol.ERR + " Comando desconocido");
                }
            }

        } catch (Exception e) {

            try {
                FileWriter fw = new FileWriter("log.txt", true);
                fw.write("ERROR: " + e.toString() + "\n");
                fw.close();
            } catch (IOException ex) {
                ex.printStackTrace();
            }

        } finally {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
        }
    }

    private void handleLogin(String rest, PrintWriter out) {

        String[] parts = rest.split(" ", 2);
        if (parts.length < 2) {
            out.println(Protocol.ERR + " Uso: LOGIN <user> <pass>");
            return;
        }

        String user = parts[0].trim();
        String pass = parts[1].trim();

        // NUEVO → usar AuthResult
        UserStore.AuthResult result = userStore.authenticate(user, pass);

        switch (result) {

            case SUCCESS:
                sessionUser = userStore.getUser(user);
                out.println(Protocol.OK + " Autenticado como "
                        + sessionUser.username + " (" + sessionUser.role + ")");
                break;

            case BLOCKED:
                out.println(Protocol.ERR + " Usuario bloqueado (espera 2 minutos)");
                break;

            case USER_NOT_FOUND:
                out.println(Protocol.ERR + " Credenciales incorrectas");
                break;

            case WRONG_PASSWORD:

                int remaining = userStore.getRemainingAttempts(user);

                if (remaining > 0) {
                    out.println(Protocol.ERR + " Credenciales incorrectas. Te quedan "
                            + remaining + " intentos");
                } else {
                    out.println(Protocol.ERR + " Usuario bloqueado (espera 2 minutos)");
                }

                break;
        }
    }

    private void handleSend(String message, PrintWriter out) {
        if (message == null || message.trim().isEmpty()) {
            out.println(Protocol.ERR + " Uso: SEND <mensaje>");
            return;
        }

        if (message.length() > 500) {
            out.println(Protocol.ERR + " Mensaje demasiado largo");
            return;
        }

        try {

            // =====================================================
            // TODO 4:
            // Antes de guardar:
            // 1) Comprobar que el mensaje no sea demasiado largo.
            // 2) Cifrar el mensaje con AES antes de guardarlo.
            //
            // AES es un algoritmo de cifrado simétrico:
            // - Usa una clave secreta.
            // - Con esa clave se cifra.
            // - Con la misma clave se descifra.
            // Ahora mismo se guarda en texto normal.
            // =====================================================
            // generar clave AES única
            SecretKey aesKey = util.AESUtil.generateKey();

            // cifrar mensaje
            String cifrado = util.AESUtil.encrypt(message, aesKey);

            // cifrar clave AES con RSA
            String aesKeyBase64 = Base64.getEncoder().encodeToString(aesKey.getEncoded());
            String encryptedKey = RSAUtil.encrypt(aesKeyBase64, rsaKeys.getPublic());

            // guardar TODO junto
            String finalData = encryptedKey + ":" + cifrado;

            messageStore.storeMessage(sessionUser.username, finalData);

            out.println(Protocol.OK + " Mensaje almacenado");

        } catch (Exception e) {
            out.println(Protocol.ERR + " Error guardando mensaje");
        }
    }

    private void handleListMine(PrintWriter out) {

        try {

            List<File> files = messageStore.listMessagesForUser(sessionUser.username);

            out.println(Protocol.OK + " Mensajes de "
                    + sessionUser.username + " (" + files.size() + ")");

            for (File f : files) {

                out.println("--- " + f.getName() + " ---");

                String contenido = messageStore.readFile(f);

                String[] partes = contenido.split("Message:\n");

                if (partes.length < 2) {
                    out.println(contenido);
                    continue;
                }

                String cifrado = partes[1].trim();

                String[] partesData = cifrado.split(":", 2);

                if (partesData.length < 2) {
                    out.println("ERROR: mensaje corrupto");
                    continue;
                }

                String encryptedKey = partesData[0];
                String encryptedMsg = partesData[1];

                // descifrar clave AES con RSA
                String aesKeyBase64 = RSAUtil.decrypt(encryptedKey, rsaKeys.getPrivate());
                byte[] keyBytes = Base64.getDecoder().decode(aesKeyBase64);

                SecretKey aesKey = new SecretKeySpec(keyBytes, "AES");

                // descifrar mensaje
                String descifrado = util.AESUtil.decrypt(encryptedMsg, aesKey);

                out.println(partes[0] + "Message:\n" + descifrado);
            }

            out.println(Protocol.END);

        } catch (Exception e) {
            e.printStackTrace();
            out.println(Protocol.ERR + " Error listando");
            out.println(Protocol.END);
        }
    }

    private void handleListAll(PrintWriter out) {

        // =====================================================
        // TODO 6:
        // Asegurarse de que SOLO ADMIN pueda entrar aquí.
        // Revisar que nadie pueda saltarse esta restricción.
        // =====================================================
        if (sessionUser.role != UserStore.Role.ADMIN) {
            out.println(Protocol.ERR + " Acceso denegado (solo ADMIN)");
            out.println(Protocol.END);
            return;
        }

        try {

            List<File> files = messageStore.listAllMessages();

            out.println(Protocol.OK + " TODOS los mensajes (" + files.size() + ")");

            for (File f : files) {
                out.println("--- " + f.getName() + " ---");

                String contenido = messageStore.readFile(f);

                String[] partes = contenido.split("Message:\n");

                if (partes.length < 2) {
                    out.println(contenido);
                    continue;
                }

                String cifrado = partes[1].trim();

                String[] partesData = cifrado.split(":", 2);

                if (partesData.length < 2) {
                    out.println("ERROR: mensaje corrupto");
                    continue;
                }

                String encryptedKey = partesData[0];
                String encryptedMsg = partesData[1];

                // descifrar clave AES con RSA
                String aesKeyBase64 = RSAUtil.decrypt(encryptedKey, rsaKeys.getPrivate());
                byte[] keyBytes = Base64.getDecoder().decode(aesKeyBase64);

                SecretKey aesKey = new SecretKeySpec(keyBytes, "AES");

                // descifrar mensaje
                String descifrado = util.AESUtil.decrypt(encryptedMsg, aesKey);

                out.println(partes[0] + "Message:\n" + descifrado);
            }

            out.println(Protocol.END);

        } catch (Exception e) {
            out.println(Protocol.ERR + " Error listando");
            out.println(Protocol.END);
        }
    }

    private void requireAuth(PrintWriter out) {

        if (sessionUser == null) {
            out.println(Protocol.ERR + " Debes autenticarte primero (LOGIN)");
        }
    }
}
