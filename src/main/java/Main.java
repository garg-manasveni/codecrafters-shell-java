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
            System.out.println(input +": command not found");
        }
    }
}