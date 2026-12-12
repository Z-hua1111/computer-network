import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.Locale;

/**
 * 应答 ACK · 课程知识库答疑小助手 —— 服务端（A 负责）
 *
 * 约定（题面 4.1 / 4.3）：
 *   TCP + BufferedReader/PrintWriter 字符流，UTF-8，一行一条消息，| 分隔。
 *   连接建立后服务端先发一行 ACK|学号后4位|本机IP|监听端口，客户端先读并打印，不回复。
 *
 * 学号后 3 / 4 位已按 2400470213 填好（后3位 213 / 后4位 0213）。
 * 也可以运行时用命令行参数覆盖：java Server 9213 0213
 */
public class Server {

    // ===== 必填：按组长学号填写 =====
    private static final String LEADER_ID_LAST4 = "0213"; // 学号后4位：0213
    private static final int PORT = 9000 + 213;            // 9000 + 学号后3位（213）= 9213
    // ================================

    public static void main(String[] args) {
        int port = PORT;
        String last4 = LEADER_ID_LAST4;
        if (args.length >= 1) {
            try {
                port = Integer.parseInt(args[0].trim());
            } catch (NumberFormatException e) {
                System.err.println("端口参数不是数字，使用默认端口 " + port);
            }
        }
        if (args.length >= 2) {
            last4 = args[1].trim();
        }

        try {
            DbUtil.init();
            try (ServerSocket serverSocket = new ServerSocket(port)) {
                System.out.println("服务端已启动，监听端口：" + port);
                System.out.println("等待客户端连接……");
                while (true) {
                    Socket socket = serverSocket.accept();
                    System.out.println("客户端接入：" + socket.getRemoteSocketAddress());
                    new Thread(new ClientHandler(socket, last4, port)).start();
                }
            }
        } catch (Exception e) {
            System.err.println("服务端启动失败：" + e.getMessage());
            e.printStackTrace();
        }
    }

    /** 把输出内容里的分隔符和换行过滤掉，保证一行一条消息、| 只作字段分隔 */
    private static String safe(String s) {
        if (s == null) {
            return "";
        }
        return s.replace('|', '｜').replace('\r', ' ').replace('\n', ' ').trim();
    }

    static class ClientHandler implements Runnable {
        private final Socket socket;
        private final String last4;
        private final int port;
        private String username;
        private String role;
        private int loginFailures = 0;

        ClientHandler(Socket socket, String last4, int port) {
            this.socket = socket;
            this.last4 = last4;
            this.port = port;
        }

        @Override
        public void run() {
            try (
                    BufferedReader in = new BufferedReader(
                            new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                    PrintWriter out = new PrintWriter(
                            new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true)
            ) {
                String ip = socket.getLocalAddress().getHostAddress();
                out.println("AIBAN|" + last4 + "|" + ip + "|" + port);

                String line;
                while ((line = in.readLine()) != null) {
                    line = line.trim();
                    if (line.isEmpty()) {
                        continue;
                    }
                    System.out.println("收到 [" + (username == null ? "未登录" : username) + "] " + line);
                    String response = handle(line);
                    out.println(response);
                    if (response.startsWith("BYE|") || response.startsWith("ERR|登录失败次数")) {
                        break;
                    }
                }
            } catch (IOException e) {
                System.out.println("客户端断开：" + e.getMessage());
            } finally {
                try {
                    if (!socket.isClosed()) {
                        socket.close();
                    }
                } catch (IOException ignored) {
                    // 关闭失败无需处理
                }
            }
        }

        private String handle(String line) {
            String[] p = line.split("\\|", -1);
            String cmd = p[0].toUpperCase(Locale.ROOT);

            switch (cmd) {
                case "LOGIN":
                    return login(p);
                case "ASK":
                    return ask(p);
                case "FEEDBACK":
                    return feedback(p);
                case "TOPLIST":
                    return topList(p);
                case "ADD":
                    return add(p);
                case "KBLIST":
                    return kbList(p);
                case "PENDINGLIST":
                    return pendingList(p);
                case "QUIT":
                    return quit(p);
                default:
                    return "ERR|未知命令：" + safe(cmd);
            }
        }

        private String login(String[] p) {
            if (p.length != 4) {
                return "ERR|LOGIN 格式错误：LOGIN|角色|用户名|密码";
            }
            String r = p[1].trim();
            String u = p[2].trim();
            String pw = p[3];
            if (!"teacher".equals(r) && !"student".equals(r)) {
                return "ERR|用户名、密码或角色不匹配";
            }
            try {
                if (DbUtil.checkLogin(r, u, pw)) {
                    this.role = r;
                    this.username = u;
                    this.loginFailures = 0;
                    return "OK|" + r + "|欢迎，" + safe(u);
                }
            } catch (SQLException e) {
                return "ERR|数据库异常，请稍后重试";
            }
            loginFailures++;
            if (loginFailures >= 3) {
                return "ERR|登录失败次数超过3次，连接关闭";
            }
            return "ERR|用户名、密码或角色不匹配";
        }

        private String ask(String[] p) {
            if (!"student".equals(role)) {
                return "ERR|越权：只有学生可以提问";
            }
            if (p.length != 2 || p[1].trim().isEmpty()) {
                return "ERR|ASK 格式错误：ASK|关键词";
            }
            String keyword = p[1].trim();
            try {
                String[] hit = DbUtil.match(keyword);
                if (hit == null) {
                    DbUtil.addPending(keyword);
                    return "MISS|已记录，等待教师补充";
                }
                return "OK|" + safe(hit[0]) + "|" + safe(hit[1]) + "|" + safe(hit[2]);
            } catch (SQLException e) {
                return "ERR|数据库异常，请稍后重试";
            }
        }

        private String feedback(String[] p) {
            if (!"student".equals(role)) {
                return "ERR|越权：只有学生可以提交难点";
            }
            if (p.length != 2 || p[1].trim().isEmpty()) {
                return "ERR|FEEDBACK 格式错误：FEEDBACK|关键词";
            }
            try {
                DbUtil.addFeedback(username, p[1].trim());
                return "OK|已收到";
            } catch (SQLException e) {
                return "ERR|数据库异常，请稍后重试";
            }
        }

        private String topList(String[] p) {
            if (!"teacher".equals(role)) {
                return "ERR|越权：只有教师可以查看高频问题";
            }
            if (!(p.length == 1 || (p.length == 2 && p[1].isEmpty()))) {
                return "ERR|TOPLIST 格式错误：TOPLIST|";
            }
            try {
                return "OK|" + safe(DbUtil.topList());
            } catch (SQLException e) {
                return "ERR|数据库异常，请稍后重试";
            }
        }

        private String add(String[] p) {
            if (!"teacher".equals(role)) {
                return "ERR|越权：只有教师可以补充知识库";
            }
            if (p.length != 4 || p[1].trim().isEmpty() || p[2].trim().isEmpty()) {
                return "ERR|ADD 格式错误：ADD|关键词|解答|建议";
            }
            try {
                DbUtil.addKnowledge(p[1].trim(), p[2].trim(), p[3]);
                return "OK|已入库";
            } catch (SQLException e) {
                return "ERR|数据库异常，请稍后重试";
            }
        }

        /** 列出知识库全部条目；登录用户均可查看，供网页展示词条一览。 */
        private String kbList(String[] p) {
            if (username == null) {
                return "ERR|请先登录";
            }
            if (!(p.length == 1 || (p.length == 2 && p[1].isEmpty()))) {
                return "ERR|KBLIST 格式错误：KBLIST|";
            }
            try {
                return "OK|" + DbUtil.listKnowledge();
            } catch (SQLException e) {
                return "ERR|数据库异常，请稍后重试";
            }
        }

        /** 列出待补充问题；仅教师可查看。 */
        private String pendingList(String[] p) {
            if (!"teacher".equals(role)) {
                return "ERR|越权：只有教师可以查看待补充问题";
            }
            if (!(p.length == 1 || (p.length == 2 && p[1].isEmpty()))) {
                return "ERR|PENDINGLIST 格式错误：PENDINGLIST|";
            }
            try {
                return "OK|" + DbUtil.listPending();
            } catch (SQLException e) {
                return "ERR|数据库异常，请稍后重试";
            }
        }

        private String quit(String[] p) {
            if (!(p.length == 1 || (p.length == 2 && p[1].isEmpty()))) {
                return "ERR|QUIT 格式错误：QUIT|";
            }
            return "BYE|";
        }
    }
}
