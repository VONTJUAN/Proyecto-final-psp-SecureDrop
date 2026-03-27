package util;

import java.io.*;
import java.security.*;
import java.util.Base64;
import javax.crypto.Cipher;

public class RSAUtil {

    // Generar par de claves RSA
    public static KeyPair generateKeyPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        return generator.generateKeyPair();
    }

    // Cifrar con clave pública
    public static String encrypt(String data, PublicKey publicKey) throws Exception {
        Cipher cipher = Cipher.getInstance("RSA");
        cipher.init(Cipher.ENCRYPT_MODE, publicKey);
        byte[] encrypted = cipher.doFinal(data.getBytes());
        return Base64.getEncoder().encodeToString(encrypted);
    }

    // Descifrar con clave privada
    public static String decrypt(String data, PrivateKey privateKey) throws Exception {
        Cipher cipher = Cipher.getInstance("RSA");
        cipher.init(Cipher.DECRYPT_MODE, privateKey);
        byte[] decrypted = cipher.doFinal(Base64.getDecoder().decode(data));
        return new String(decrypted);
    }

    // Guardar claves en archivo (Base64)
    public static void saveKeyPair(KeyPair keyPair, String path) throws Exception {

        String publicKey = Base64.getEncoder()
                .encodeToString(keyPair.getPublic().getEncoded());

        String privateKey = Base64.getEncoder()
                .encodeToString(keyPair.getPrivate().getEncoded());

        try (BufferedWriter bw = new BufferedWriter(new FileWriter(path))) {
            bw.write(publicKey);
            bw.newLine();
            bw.write(privateKey);
        }
    }

    // Cargar claves desde archivo
    public static KeyPair loadKeyPair(String path) throws Exception {

        try (BufferedReader br = new BufferedReader(new FileReader(path))) {

            String publicKeyStr = br.readLine();
            String privateKeyStr = br.readLine();

            byte[] publicBytes = Base64.getDecoder().decode(publicKeyStr);
            byte[] privateBytes = Base64.getDecoder().decode(privateKeyStr);

            KeyFactory keyFactory = KeyFactory.getInstance("RSA");

            PublicKey publicKey = keyFactory.generatePublic(
                    new java.security.spec.X509EncodedKeySpec(publicBytes));

            PrivateKey privateKey = keyFactory.generatePrivate(
                    new java.security.spec.PKCS8EncodedKeySpec(privateBytes));

            return new KeyPair(publicKey, privateKey);
        }
    }
}
