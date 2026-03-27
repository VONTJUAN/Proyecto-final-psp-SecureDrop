
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.net.Socket;
import java.security.KeyPair;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLServerSocketFactory;
import server.MessageStore;
import server.UserStore;
import util.RSAUtil;

/*
=========================================================
SERVERMAIN
=========================================================

Esta clase:

- Arranca el servidor.
- Abre un puerto.
- Espera clientes.
- Crea un hilo ClientHandler por cada cliente.

 */
public class ServerMain {

    public static final int PORT = 15000;

    public static void main(String[] args) {

        System.out.println("=== SecureDrop Server v1 (INSEGURA) ===");
        System.out.println("Puerto: " + PORT);

        UserStore userStore = new UserStore("users.txt");
        MessageStore messageStore = new MessageStore("data");

        System.setProperty("javax.net.ssl.keyStore", "servidor.jks");
        System.setProperty("javax.net.ssl.keyStorePassword", "123456");
        try {

            SSLServerSocketFactory factory = (SSLServerSocketFactory) SSLServerSocketFactory.getDefault();

            SSLServerSocket serverSocket = (SSLServerSocket) factory.createServerSocket(PORT);

            // GENERAR CLAVES RSA DEL SERVIDOR
            KeyPair rsaKeys = null;
            try {
                File keyFile = new File("rsa.keys");

                if (keyFile.exists()) {
                    System.out.println("Cargando claves RSA...");
                    rsaKeys = RSAUtil.loadKeyPair("rsa.keys");
                } else {
                    System.out.println("Generando claves RSA...");
                    rsaKeys = RSAUtil.generateKeyPair();
                    RSAUtil.saveKeyPair(rsaKeys, "rsa.keys");
                }
                System.out.println("Servidor listo con RSA");
            } catch (Exception e) {
                e.printStackTrace();
            }

            while (true) {

                Socket client = serverSocket.accept();

                System.out.println("[+] Cliente conectado: "
                        + client.getRemoteSocketAddress());

                new Thread(
                        new server.ClientHandler(client, userStore, messageStore, rsaKeys)).start();
            }

        } catch (IOException e) {

            // =====================================================
            // TODO 3:
            // No mostrar detalles técnicos.
            // Mostrar solo mensaje genérico y guardar log.
            // =====================================================
            try {
                FileWriter fw = new FileWriter("log.txt", true);
                fw.write("ERROR SERVER: " + e.toString() + "\n");
                fw.close();
            } catch (IOException ex) {
                ex.printStackTrace();
            }

            System.out.println("Error interno del servidor");
        }
    }
}
