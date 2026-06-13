import java.io.File;
import java.util.*;

public class Main {
    public static void main(String[] args) {

        Scanner sc = new Scanner(System.in);
        File currentDir = new File(System.getProperty("user.dir"));

        while (true) {
            System.out.print("$ ");
            String input = sc.nextLine().trim();

            if (input.isEmpty())
                continue;

            // EXIT
            if (input.equals("exit") || input.equals("exit 0")) {
                return;
            }

            // PWD
            if (input.equals("pwd")) {
                System.out.println(currentDir.getAbsolutePath());
                continue;
            }

            // CD
            if (input.startsWith("cd")) {

                String path = input.substring(2).trim();

                if (path.equals("~")) {
                    path = System.getenv("HOME");
                }

                File newDir;

                if (new File(path).isAbsolute()) {
                    newDir = new File(path);
                } else {
                    newDir = new File(currentDir, path);
                }

                try {
                    newDir = newDir.getCanonicalFile();
                } catch (Exception e) {
                    System.out.println("cd: error resolving path");
                    continue;
                }

                if (newDir.exists() && newDir.isDirectory()) {
                    currentDir = newDir;
                } else {
                    System.out.println("cd: no such file or directory: " + path);
                }

                continue;
            }

            List<String> parts = new ArrayList<>();
            StringBuilder current = new StringBuilder();

            boolean inSingleQuote = false;
            boolean inDoubleQuote = false;

            for (int i = 0; i < input.length(); i++) {
                char c = input.charAt(i);

                // BACKSLASH
                if (c == '\\') {

                    if (!inSingleQuote && !inDoubleQuote) {
                        if (i + 1 < input.length()) {
                            i++;
                            current.append(input.charAt(i));
                        }
                        continue;
                    }

                    if (inDoubleQuote) {
                        if (i + 1 < input.length()) {
                            char next = input.charAt(i + 1);
                            if (next == '"' || next == '\\' || next == '$') {
                                i++;
                                current.append(next);
                                continue;
                            }
                        }
                        current.append('\\');
                        continue;
                    }

                    current.append('\\');
                    continue;
                }

                if (c == '\'' && !inDoubleQuote) {
                    inSingleQuote = !inSingleQuote;
                    continue;
                }

                if (c == '"' && !inSingleQuote) {
                    inDoubleQuote = !inDoubleQuote;
                    continue;
                }

                if (!inSingleQuote && !inDoubleQuote && Character.isWhitespace(c)) {
                    if (current.length() > 0) {
                        parts.add(current.toString());
                        current.setLength(0);
                    }
                } else {
                    current.append(c);
                }
            }

            if (current.length() > 0) {
                parts.add(current.toString());
            }


            if (!parts.isEmpty() && parts.get(0).equals("type")) {

                if (parts.size() > 1) {
                    String command = parts.get(1);

                    if (command.equals("echo") ||
                            command.equals("exit") ||
                            command.equals("type") ||
                            command.equals("cd") ||
                            command.equals("pwd")) {

                        System.out.println(command + " is a shell builtin");

                    } else {
                        String path = findExecutable(command);
                        if (path != null) {
                            System.out.println(command + " is " + path);
                        } else {
                            System.out.println(command + ": not found");
                        }
                    }
                }

                continue;
            }


            try {

                if (parts.isEmpty())
                    continue;

                ProcessBuilder pb = new ProcessBuilder(parts);
                pb.directory(currentDir);
                pb.inheritIO();

                Process process = pb.start();
                process.waitFor();

            } catch (Exception e) {
                System.out.println(input + ": command not found");
            }
        }
    }

    private static String findExecutable(String command) {
        String path = System.getenv("PATH");
        if (path == null)
            return null;

        String[] paths = path.split(File.pathSeparator);

        for (String p : paths) {
            File file = new File(p, command);
            if (file.exists() && file.isFile() && file.canExecute()) {
                return file.getAbsolutePath();
            }
        }
        return null;
    }
}