import java.io.File;
import java.util.*;

public class Main {

    static class Job {
        Process process;
        String command;

        Job(Process process, String command) {
            this.process = process;
            this.command = command;
        }
    }

    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);
        File currentDir = new File(System.getProperty("user.dir"));
        Map<Integer, Job> jobs = new LinkedHashMap<>();

        while (true) {
            reapJobs(jobs);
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
                    Set<String> builtins = Set.of("echo", "exit", "type", "cd", "pwd", "jobs");
                    if (builtins.contains(command)) {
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
            // JOBS
            if (input.equals("jobs")) {
                List<Integer> ids = new ArrayList<>(jobs.keySet());
                for (int i = 0; i < ids.size(); i++) {
                    int id = ids.get(i);
                    Job job = jobs.get(id);
                    String marker = " ";
                    if (i == ids.size() - 1) {
                        marker = "+";
                    } else if (i == ids.size() - 2) {
                        marker = "-";
                    }
                    if (!job.process.isAlive()) {
                        System.out.printf("[%d]%s  Done                    %s%n", id, marker, job.command);
                        jobs.remove(id);
                    } else {
                        System.out.printf("[%d]%s  Running                 %s &%n", id, marker, job.command);
                    }
                }
                continue;
            }

            try {
                if (parts.isEmpty())
                    continue;
                // MULTI COMMAND PIPELINE
                if (parts.contains("|")) {

                    List<List<String>> commands = new ArrayList<>();

                    List<String> currentCmd = new ArrayList<>();

                    for (String token : parts) {

                        if (token.equals("|")) {

                            commands.add(currentCmd);

                            currentCmd = new ArrayList<>();

                        } else {

                            currentCmd.add(token);
                        }
                    }

                    commands.add(currentCmd);

                    List<Process> processes = new ArrayList<>();

                    Set<String> builtins = Set.of(
                            "echo",
                            "type",
                            "pwd",
                            "jobs");

                    for (List<String> cmd : commands) {

                        if (!cmd.isEmpty()
                                && builtins.contains(cmd.get(0))) {

                            String output = runBuiltin(cmd);

                            ProcessBuilder pb = new ProcessBuilder("cat");

                            pb.directory(currentDir);

                            Process p = pb.start();

                            try (
                                    var out = p.getOutputStream()) {

                                out.write(
                                        output.getBytes());
                            }

                            processes.add(p);

                        } else {

                            ProcessBuilder pb = new ProcessBuilder(cmd);

                            pb.directory(currentDir);

                            pb.redirectError(
                                    ProcessBuilder.Redirect.INHERIT);

                            Process p = pb.start();

                            processes.add(p);
                        }
                    }

                    List<Thread> pipes = new ArrayList<>();

                    for (int i = 0; i < processes.size() - 1; i++) {

                        Process from = processes.get(i);

                        Process to = processes.get(i + 1);

                        Thread t = new Thread(() -> {

                            try (

                                    var in = from.getInputStream();

                                    var out = to.getOutputStream()

                            ) {

                                byte[] buffer = new byte[8192];

                                int n;

                                while ((n = in.read(buffer)) != -1) {

                                    out.write(
                                            buffer,
                                            0,
                                            n);

                                    out.flush();

                                    if (!to.isAlive())
                                        break;
                                }

                            } catch (Exception ignored) {
                            }

                        });

                        t.start();

                        pipes.add(t);
                    }

                    Process last = processes.get(
                            processes.size() - 1);

                    last.getInputStream()
                            .transferTo(System.out);

                    last.waitFor();

                    for (Process p : processes) {

                        if (p.isAlive()) {
                            p.destroy();
                        }
                    }

                    for (Thread t : pipes) {
                        t.join(1000);
                    }

                    continue;
                }
                String stdoutFile = null;
                String stderrFile = null;
                boolean appendStdout = false;
                boolean appendStderr = false;
                List<String> cmd = new ArrayList<>();
                for (int i = 0; i < parts.size(); i++) {
                    String token = parts.get(i);
                    if ((token.equals(">") || token.equals("1>")) && i + 1 < parts.size()) {
                        stdoutFile = parts.get(i + 1);
                        appendStdout = false;
                        i++;
                    } else if ((token.equals(">>") || token.equals("1>>")) && i + 1 < parts.size()) {
                        stdoutFile = parts.get(i + 1);
                        appendStdout = true;
                        i++;
                    } else if (token.equals("2>") && i + 1 < parts.size()) {
                        stderrFile = parts.get(i + 1);
                        appendStderr = false;
                        i++;
                    } else if (token.equals("2>>") && i + 1 < parts.size()) {
                        stderrFile = parts.get(i + 1);
                        appendStderr = true;
                        i++;
                    } else {
                        cmd.add(token);
                    }
                }
                boolean background = false;
                if (!cmd.isEmpty() && cmd.get(cmd.size() - 1).equals("&")) {
                    background = true;
                    cmd.remove(cmd.size() - 1);
                }
                ProcessBuilder pb = new ProcessBuilder(cmd);
                pb.directory(currentDir);

                // STDOUT
                if (stdoutFile != null) {
                    File out = new File(stdoutFile);
                    if (!out.isAbsolute()) {
                        out = new File(currentDir, stdoutFile);
                    }
                    if (out.getParentFile() != null) {
                        out.getParentFile().mkdirs();
                    }
                    if (appendStdout) {
                        pb.redirectOutput(ProcessBuilder.Redirect.appendTo(out));
                    } else {
                        pb.redirectOutput(out);
                    }
                } else {
                    pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                }

                // STDERR
                if (stderrFile != null) {
                    File err = new File(stderrFile);
                    if (!err.isAbsolute()) {
                        err = new File(currentDir, stderrFile);
                    }
                    if (err.getParentFile() != null) {
                        err.getParentFile().mkdirs();
                    }
                    if (appendStderr) {
                        pb.redirectError(ProcessBuilder.Redirect.appendTo(err));
                    } else {
                        pb.redirectError(err);
                    }
                } else {
                    pb.redirectError(ProcessBuilder.Redirect.INHERIT);
                }
                Process process = pb.start();
                if (background) {
                    int jobId = getNextJobId(jobs);
                    jobs.put(jobId, new Job(process, String.join(" ", cmd)));
                    System.out.println("[" + jobId + "] " + process.pid());
                } else {
                    process.waitFor();
                }
            } catch (Exception e) {
                System.out.println(input + ": command not found");
            }
        }
    }

    private static String runBuiltin(List<String> cmd) {

        if (cmd.isEmpty())
            return null;

        String name = cmd.get(0);

        if (name.equals("echo")) {

            return String.join(" ",
                    cmd.subList(1, cmd.size())) + "\n";
        }

        if (name.equals("type")) {

            if (cmd.size() < 2)
                return "";

            String c = cmd.get(1);

            Set<String> builtins = Set.of(
                    "echo",
                    "exit",
                    "type",
                    "cd",
                    "pwd",
                    "jobs");

            if (builtins.contains(c)) {
                return c + " is a shell builtin\n";
            }

            return c + ": not found\n";
        }

        return null;
    }

    private static int getNextJobId(Map<Integer, Job> jobs) {

        int id = 1;

        while (jobs.containsKey(id)) {
            id++;
        }

        return id;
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

    private static void reapJobs(Map<Integer, Job> jobs) {
        List<Integer> ids = new ArrayList<>(jobs.keySet());
        for (int i = 0; i < ids.size(); i++) {
            int id = ids.get(i);
            Job job = jobs.get(id);
            if (!job.process.isAlive()) {
                String marker = " ";
                if (i == ids.size() - 1) {
                    marker = "+";
                } else if (i == ids.size() - 2) {
                    marker = "-";
                }
                System.out.printf("[%d]%s  Done                 %s%n", id, marker, job.command);
                jobs.remove(id);
            }
        }
    }
}