import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Scanner;

/**
 * 应答 ACK · 课程知识库答疑小助手 —— 客户端（控制台菜单版）
 *
 * 与服务端约定（题面 4.1 / 4.3）：
 *   TCP + BufferedReader/PrintWriter 字符流，UTF-8，一行一条消息，| 分隔。
 *   连接建立后服务端先发一行 ACK|学号后4位|本机IP|监听端口，本程序先读并打印，不回复。
 *
 * 运行：
 *   java Client                     使用默认 127.0.0.1:9213
 *   java Client 127.0.0.1 9213      指定主机和端口（端口须与服务端一致）
 */
public class Client {

    private static final String DEFAULT_HOST = "127.0.0.1";
    private static final int DEFAULT_PORT = 9213; // 9000 + 学号后3位（213），请按实际修改

    private static final Scanner SCANNER = new Scanner(System.in, "UTF-8");

    public static void main(String[] args) {
        String host = args.length >= 1 ? args[0] : DEFAULT_HOST;
        int port = DEFAULT_PORT;
        if (args.length >= 2) {
            try {
                port = Integer.parseInt(args[1].trim());
            } catch (NumberFormatException e) {
                System.out.println("端口参数无效，使用默认端口 " + DEFAULT_PORT);
                port = DEFAULT_PORT;
            }
        }

        System.out.println("===== 应答 ACK · 课程知识库答疑小助手（客户端）=====");
        System.out.println("正在连接 " + host + ":" + port + " ...");

        try (
                Socket socket = new Socket(host, port);
                BufferedReader in = new BufferedReader(
                        new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                PrintWriter out = new PrintWriter(
                        new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true)
        ) {
            // 1) 先读取并打印服务端标识行（题面硬性要求）
            String banner = in.readLine();
            System.out.println(banner);
            if (banner == null || !(banner.startsWith("AIBAN|") || banner.startsWith("ACK|"))) {
                System.out.println("警告：未收到合法的 AIBAN 标识行，请确认服务端程序正确。");
            }

            // 2) 登录，失败最多重试 3 次
            boolean loggedIn = false;
            String role = null;
            String username = null;
            int tries = 0;
            while (!loggedIn && tries < 3) {
                System.out.println("\n请选择角色：1) 学生 student   2) 教师 teacher");
                System.out.print("请输入序号：");
                String choice = SCANNER.nextLine().trim();
                String r = "1".equals(choice) ? "student" : "2".equals(choice) ? "teacher" : "";
                if (r.isEmpty()) {
                    System.out.println("输入无效，请输入 1 或 2。");
                    continue;
                }
                System.out.print("用户名：");
                String u = SCANNER.nextLine().trim();
                System.out.print("密码：");
                String pw = SCANNER.nextLine();

                String resp = request(out, in, "LOGIN|" + r + "|" + safe(u) + "|" + safe(pw));
                tries++;
                System.out.println("服务端：" + resp);
                if (resp != null && resp.startsWith("OK|")) {
                    loggedIn = true;
                    role = r;
                    username = u;
                } else if (resp != null && resp.startsWith("ERR|登录失败次数")) {
                    System.out.println("登录失败已达上限，连接将被服务端关闭。" );
                    break;
                }
            }

            if (!loggedIn) {
                System.out.println("登录未成功，程序退出。");
                return;
            }

            System.out.println("\n登录成功！当前角色：" + ("teacher".equals(role) ? "教师" : "学生")
                    + "，用户名：" + username);

            // 3) 按角色进入不同功能菜单
            if ("teacher".equals(role)) {
                teacherMenu(out, in);
            } else {
                studentMenu(out, in);
            }

        } catch (IOException e) {
            System.out.println("网络异常：" + e.getMessage());
        }
    }

    /** 学生菜单：答疑 + 提交难点 */
    private static void studentMenu(PrintWriter out, BufferedReader in) throws IOException {
        boolean running = true;
        while (running) {
            System.out.println("\n---------- 学生菜单 ----------");
            System.out.println("1) AI 答疑（输入问题关键词）");
            System.out.println("2) 提交学习难点");
            System.out.println("3) 查看可用关键词提示");
            System.out.println("0) 退出");
            System.out.print("请选择：");
            String c = SCANNER.nextLine().trim();
            switch (c) {
                case "1": {
                    System.out.print("请输入问题关键词（如：三次握手）：");
                    String kw = SCANNER.nextLine().trim();
                    if (kw.isEmpty()) {
                        System.out.println("关键词不能为空。");
                        break;
                    }
                    String resp = request(out, in, "ASK|" + safe(kw));
                    printAnswer(resp);
                    break;
                }
                case "2": {
                    System.out.print("请输入学习难点关键词：");
                    String kw = SCANNER.nextLine().trim();
                    if (kw.isEmpty()) {
                        System.out.println("关键词不能为空。");
                        break;
                    }
                    System.out.println("服务端：" + request(out, in, "FEEDBACK|" + safe(kw)));
                    break;
                }
                case "3":
                    System.out.println("可用关键词：三次握手、UDP、Socket、IP地址、CS架构、OSI（大小写不敏感，支持包含匹配）");
                    break;
                case "0":
                    System.out.println("服务端：" + request(out, in, "QUIT|"));
                    running = false;
                    break;
                default:
                    System.out.println("无效选择，请重新输入。");
            }
        }
    }

    /** 教师菜单：高频问题 + 补充知识库 */
    private static void teacherMenu(PrintWriter out, BufferedReader in) throws IOException {
        boolean running = true;
        while (running) {
            System.out.println("\n---------- 教师菜单 ----------");
            System.out.println("1) 查看高频问题 Top3");
            System.out.println("2) 补充 / 修改知识库");
            System.out.println("0) 退出");
            System.out.print("请选择：");
            String c = SCANNER.nextLine().trim();
            switch (c) {
                case "1":
                    System.out.println("服务端：" + request(out, in, "TOPLIST|"));
                    break;
                case "2": {
                    System.out.print("关键词：");
                    String kw = SCANNER.nextLine().trim();
                    System.out.print("解答：");
                    String ans = SCANNER.nextLine().trim();
                    System.out.print("延伸学习建议：");
                    String adv = SCANNER.nextLine().trim();
                    if (kw.isEmpty() || ans.isEmpty()) {
                        System.out.println("关键词和解答不能为空。");
                        break;
                    }
                    String resp = request(out, in,
                            "ADD|" + safe(kw) + "|" + safe(ans) + "|" + safe(adv));
                    System.out.println("服务端：" + resp);
                    break;
                }
                case "0":
                    System.out.println("服务端：" + request(out, in, "QUIT|"));
                    running = false;
                    break;
                default:
                    System.out.println("无效选择，请重新输入。");
            }
        }
    }

    /** 打印答疑应答：OK|知识点|解答|建议 或 MISS|... 或 ERR|... */
    private static void printAnswer(String resp) {
        if (resp == null) {
            System.out.println("未收到服务端应答。");
            return;
        }
        if (resp.startsWith("OK|")) {
            String[] p = resp.split("\\|", -1);
            System.out.println("\n【知识点】" + (p.length > 1 ? p[1] : ""));
            System.out.println("【解  答】" + (p.length > 2 ? p[2] : ""));
            System.out.println("【学习建议】" + (p.length > 3 ? p[3] : ""));
        } else {
            System.out.println("服务端：" + resp);
        }
    }

    /** 发送一条消息并读取一行应答 */
    private static String request(PrintWriter out, BufferedReader in, String msg) throws IOException {
        out.println(msg);
        return in.readLine();
    }

    /** 过滤分隔符和换行，保证一行一条消息、| 只作字段分隔 */
    private static String safe(String s) {
        if (s == null) {
            return "";
        }
        return s.replace('|', '｜').replace('\r', ' ').replace('\n', ' ').trim();
    }
}
