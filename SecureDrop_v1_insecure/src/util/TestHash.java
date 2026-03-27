package util;

//main para obtener los hashes reales
public class TestHash {
    public static void main(String[] args) {

        System.out.println("admin: " + PasswordUtil.hashPassword("admin123", "salt1"));
        System.out.println("juan: " + PasswordUtil.hashPassword("1234", "salt2"));
        System.out.println("maria: " + PasswordUtil.hashPassword("abcd", "salt3"));
        System.out.println("auditor: " + PasswordUtil.hashPassword("audit", "salt4"));
    }
}