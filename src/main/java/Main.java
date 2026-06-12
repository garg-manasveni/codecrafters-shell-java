import java.io.File;
import java.util.Scanner;
public class Main {
    public static void main(String[] args) {
        Scanner sc =new Scanner(System.in);
        while (true) {
            System.out.print("$ ");
            String input =sc.nextLine();
            input=input.trim();
            if(input.isEmpty()){
                continue;
            }
            if (input.equals("exit") ||input.equals("exit 0")) {
                return;
            }
            if(input.startsWith("echo")){
                System.out.println(input.substring(5));
                continue;
            }
            if(input.startsWith("type ")){
                String command=input.substring(5);
                if(command.equals("echo") || command.equals("exit")  || command.equals("type")){
                    System.out.println(command + " is a shell builtin");
                } else {
                    String path=findExecutable(command);
                    if (path != null) {
                        System.out.println(command + " is " + path);
                    } else {
                        System.out.println(command + ": not found");
                    }
                }
                continue;
            }
            try {
                String parts[]=input.split(" ");
                ProcessBuilder pb=new ProcessBuilder(parts);
                pb.inheritIO();
                Process process=pb.start();
                process.waitFor();
            } catch (Exception e) {
                System.out.println(input+": command not found");
            }
        }
    }
    private static String findExecutable(String command) {
        String path = System.getenv("PATH");
        if(path == null){
            return null;
        }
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