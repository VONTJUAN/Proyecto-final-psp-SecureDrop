package server;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.*;
import util.PasswordUtil;

public class UserStore {

    public static class User {
        public final String username;
        public final String salt;
        public final String hash;
        public final Role role;

        public User(String username, String salt, String hash, Role role) {
            this.username = username;
            this.salt = salt;
            this.hash = hash;
            this.role = role;
        }
    }

    public enum Role {
        USER, ADMIN, AUDITOR
    }

    public enum AuthResult {
        SUCCESS,
        WRONG_PASSWORD,
        BLOCKED,
        USER_NOT_FOUND
    }

    private final Map<String, User> users = new HashMap<>();
    private final SecurityPolicy securityPolicy = new SecurityPolicy();

    public UserStore(String path) {
        load(path);
    }

    private void load(String path) {
        try (BufferedReader br = new BufferedReader(new FileReader(path))) {

            String line;

            while ((line = br.readLine()) != null) {

                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;

                // 🔥 ahora esperamos 4 partes
                String[] parts = line.split(":");
                if (parts.length != 4) continue;

                String username = parts[0].trim();
                String salt = parts[1].trim();
                String hash = parts[2].trim();
                Role role = Role.valueOf(parts[3].trim().toUpperCase());

                users.put(username, new User(username, salt, hash, role));
            }

        } catch (IOException e) {
            System.err.println("Error leyendo users.txt: " + e);
        }
    }

    public AuthResult authenticate(String username, String password) {

        User u = users.get(username);

        if (u == null) {
            return AuthResult.USER_NOT_FOUND;
        }

        if (securityPolicy.isBlocked(username)) {
            return AuthResult.BLOCKED;
        }

        // 🔥 HASH CON SALT
        String hashedInput = PasswordUtil.hashPassword(password, u.salt);

        if (u.hash.equals(hashedInput)) {

            securityPolicy.registerSuccess(username);
            return AuthResult.SUCCESS;

        } else {

            securityPolicy.registerFailure(username);
            return AuthResult.WRONG_PASSWORD;
        }
    }

    public int getRemainingAttempts(String username) {
        return securityPolicy.getRemainingAttempts(username);
    }

    public User getUser(String username) {
        return users.get(username);
    }
}