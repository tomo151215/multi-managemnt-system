
package jp.m.multi.tools;

import java.io.Console;
import java.util.Arrays;
import jp.m.multi.security.BcryptPasswordHasher;

/** OSの端末で実行し、DBに保存するハッシュを生成 */
public class PasswordHashCli {
    public static void main(String[] args) {
        if (Arrays.equals(args, new String[]{"--demo-accounts"})) {
            BcryptPasswordHasher hasher = new BcryptPasswordHasher();
            printDemoHashes(hasher, "student", 1000);
            printDemoHashes(hasher, "staff", 10);
            return;
        }
        Console console = System.console();
        if (console == null) {
            throw new IllegalStateException("Run this tool in an interactive terminal");
        }
        char[] password = console.readPassword("Password (not echoed): ");
        if (password == null) {
            return;
        }
        try {
            if (!BcryptPasswordHasher.isValidPassword(password)) {
                throw new IllegalArgumentException("Invalid length");
            }
            BcryptPasswordHasher hasher = new BcryptPasswordHasher();
            console.printf("%s%n", hasher.hash(password));
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    // 公開デモ用。番号順にログイン名と個別ハッシュをタブ区切りで出力する。
    private static void printDemoHashes(BcryptPasswordHasher hasher, String prefix, int count) {
        for (int number = 1; number <= count; number++) {
            String login = prefix + number;
            char[] password = ("test@" + login).toCharArray();
            try {
                System.out.println(login + "\t" + hasher.hash(password));
            } finally {
                Arrays.fill(password, '\0');
            }
        }
    }
}
