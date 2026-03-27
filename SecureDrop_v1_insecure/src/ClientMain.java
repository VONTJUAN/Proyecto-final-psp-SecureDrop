
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import protocol.Protocol;
import util.IOUtil;

public class ClientMain {

    public static void main(String[] args) {

        System.out.println("=== SecureDrop Client v1 (INSEGURA) ===");

        Scanner sc = new Scanner(System.in);

        System.out.print("Servidor (host) [localhost]: ");
        String host = sc.nextLine().trim();
        if (host.isEmpty()) {
            host = "localhost";
        }

        System.out.print("Puerto [15000]: ");
        String portStr = sc.nextLine().trim();
        int port = portStr.isEmpty() ? 15000 : Integer.parseInt(portStr);

        try {
            //Configurar Truststore
            System.setProperty("javax.net.ssl.trustStore", "clienteTrust.jks");
            System.setProperty("javax.net.ssl.trustStorePassword", "123456");

            SSLSocketFactory factory = (SSLSocketFactory) SSLSocketFactory.getDefault();

            SSLSocket socket = (SSLSocket) factory.createSocket(host, port);

            BufferedReader in = new BufferedReader(
                    new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));

            PrintWriter out = new PrintWriter(
                    new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
// ================= RSA HANDSHAKE =================

            String serverMsg = in.readLine();

            if (serverMsg.startsWith("PUBLIC_KEY ")) {

                String publicKeyBase64 = serverMsg.substring(11);

                byte[] keyBytes = java.util.Base64.getDecoder().decode(publicKeyBase64);

                java.security.spec.X509EncodedKeySpec spec
                        = new java.security.spec.X509EncodedKeySpec(keyBytes);

                java.security.KeyFactory kf = java.security.KeyFactory.getInstance("RSA");

                java.security.PublicKey serverPublicKey = kf.generatePublic(spec);

                System.out.println("Conexión segura establecida");
            }

            // ============================
            // LOGIN CON REINTENTOS
            // ============================
            while (true) {

                System.out.print("Usuario: ");
                String user = sc.nextLine().trim();

                System.out.print("Contraseña: ");
                String pass = sc.nextLine().trim();

                out.println("LOGIN " + user + " " + pass);

                String resp = in.readLine();

                // 🔥 SI EL SERVIDOR SE HA CERRADO
                if (resp == null) {
                    System.out.println("Conexión cerrada por el servidor");
                    return;
                }

                System.out.println("SERVER> " + resp);

                if (resp.startsWith(Protocol.OK)) {
                    break; // login correcto
                }

                if (resp.contains("bloqueado")) {
                    System.out.println("Estás bloqueado, espera...\n");
                    continue;
                }

                System.out.println("Login fallido, prueba otra vez\n");
            }

            // ============================
            // MENÚ
            // ============================
            while (true) {

                System.out.println("\n--- Menú ---");
                System.out.println("1) Enviar mensaje");
                System.out.println("2) Listar mis mensajes");
                System.out.println("3) (Admin) Listar TODOS los mensajes");
                System.out.println("0) Salir");
                System.out.print("> ");

                String opt = sc.nextLine().trim();

                if ("1".equals(opt)) {

                    System.out.println("Escribe el mensaje:");
                    String msg = sc.nextLine();

                    out.println("SEND " + msg);
                    System.out.println("SERVER> " + in.readLine());

                } else if ("2".equals(opt)) {

                    out.println("LIST");
                    IOUtil.readMultilineUntilEnd(in);

                } else if ("3".equals(opt)) {

                    out.println("LIST_ALL");
                    IOUtil.readMultilineUntilEnd(in);

                } else if ("0".equals(opt)) {

                    out.println("QUIT");
                    System.out.println("SERVER> " + in.readLine());
                    break;

                } else {
                    System.out.println("Opción no válida.");
                }
            }

        } catch (Exception e) {
            System.err.println("Error cliente: " + e);
            e.printStackTrace();
        }
    }
}
