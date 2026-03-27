package server;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;

public class MessageStore {

    private final File baseDir;
    private final SimpleDateFormat fmt = new SimpleDateFormat("yyyyMMdd_HHmmss");

    public MessageStore(String dir) {
        this.baseDir = new File(dir);

        if (!baseDir.exists()) {
            baseDir.mkdirs();
        }
    }

    public File storeMessage(String username, String message)
            throws IOException {

        String ts = fmt.format(new Date());
        File f = new File(baseDir, username + "_" + ts + ".txt");

        try (Writer w = new OutputStreamWriter(
                new FileOutputStream(f),
                StandardCharsets.UTF_8)) {

            w.write("From: " + username + "\n");
            w.write("Date: " + new Date() + "\n");
            w.write("Message:\n");

            // YA VIENE CIFRADO DESDE CLIENTHANDLER
            w.write(message + "\n");
        }

        return f;
    }

    public List<File> listMessagesForUser(String username) {

        File[] files = baseDir.listFiles(
                (d, name) -> name.startsWith(username + "_")
                        && name.endsWith(".txt"));

        if (files == null) return Collections.emptyList();

        Arrays.sort(files,
                Comparator.comparing(File::getName).reversed());

        return Arrays.asList(files);
    }

    public List<File> listAllMessages() {

        File[] files = baseDir.listFiles(
                (d, name) -> name.endsWith(".txt"));

        if (files == null) return Collections.emptyList();

        Arrays.sort(files,
                Comparator.comparing(File::getName).reversed());

        return Arrays.asList(files);
    }

    public String readFile(File f) throws IOException {

        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(
                        new FileInputStream(f),
                        StandardCharsets.UTF_8))) {

            StringBuilder sb = new StringBuilder();
            String line;

            while ((line = br.readLine()) != null) {
                sb.append(line).append("\n");
            }

            return sb.toString(); // NO descifrar aquí
        }
    }
}