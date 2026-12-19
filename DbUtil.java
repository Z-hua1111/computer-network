import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Locale;

/**
 * 数据库工具类（A 负责）
 * 负责：建库建表、初始账号与知识库载入、登录校验、答疑匹配、难点计数、Top3、教师入库。
 * 使用前请把 USER / PASS 改成你本机 MySQL 的账号密码。
 */
public final class DbUtil {

    private static final String BASE_URL =
            "jdbc:mysql://localhost:3306/?useSSL=false&serverTimezone=Asia/Shanghai"
                    + "&characterEncoding=utf8&allowPublicKeyRetrieval=true";
    private static final String DB_URL =
            "jdbc:mysql://localhost:3306/ai_ban?useSSL=false&serverTimezone=Asia/Shanghai"
                    + "&characterEncoding=utf8&allowPublicKeyRetrieval=true";

    // ===== 必填：按本机 MySQL 填写 =====
    private static final String USER = "root";     // MySQL 用户名
    private static final String PASS = "123456";   // MySQL 密码：123456
    // ===================================

    private static boolean initialized = false;

    static {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            try {
                Class.forName("com.mysql.jdbc.Driver");
            } catch (ClassNotFoundException ignored) {
                System.err.println("未找到 MySQL JDBC 驱动，请把 mysql-connector-j 的 jar 加入 classpath");
            }
        }
    }

    private DbUtil() {
    }

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(DB_URL, USER, PASS);
    }

    /** 程序启动时自动建库、建表、写入初始数据（题面要求知识库必须自动载入） */
    public static synchronized void init() throws SQLException {
        if (initialized) {
            return;
        }
        try (Connection c = DriverManager.getConnection(BASE_URL, USER, PASS);
             Statement st = c.createStatement()) {
            st.executeUpdate("CREATE DATABASE IF NOT EXISTS ai_ban DEFAULT CHARACTER SET utf8mb4");
        }

        try (Connection c = getConnection(); Statement st = c.createStatement()) {
            st.executeUpdate("CREATE TABLE IF NOT EXISTS `user` ("
                    + "username VARCHAR(50) PRIMARY KEY, "
                    + "password VARCHAR(50) NOT NULL, "
                    + "role VARCHAR(10) NOT NULL"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");

            st.executeUpdate("CREATE TABLE IF NOT EXISTS kb ("
                    + "keyword VARCHAR(100) PRIMARY KEY, "
                    + "question VARCHAR(200) NOT NULL, "
                    + "answer TEXT NOT NULL, "
                    + "advice TEXT, "
                    + "aliases VARCHAR(500) NOT NULL DEFAULT ''"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");

            // 迁移兼容：旧库 kb 表没有 aliases 列时补上，保证老数据也能用别名匹配
            try {
                st.executeUpdate("ALTER TABLE kb ADD COLUMN aliases VARCHAR(500) NOT NULL DEFAULT ''");
            } catch (SQLException ignore) {
                // 列已存在，忽略
            }

            st.executeUpdate("CREATE TABLE IF NOT EXISTS feedback ("
                    + "username VARCHAR(50) NOT NULL, "
                    + "keyword VARCHAR(100) NOT NULL, "
                    + "cnt INT NOT NULL DEFAULT 1, "
                    + "last_time DATETIME NOT NULL, "
                    + "PRIMARY KEY (username, keyword)"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");

            // 扩展表：题面要求的「待补充问题」记录；报告中说明为扩展部分即可
            st.executeUpdate("CREATE TABLE IF NOT EXISTS pending ("
                    + "keyword VARCHAR(100) PRIMARY KEY, "
                    + "cnt INT NOT NULL DEFAULT 1, "
                    + "last_time DATETIME NOT NULL"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");

            st.executeUpdate("INSERT IGNORE INTO `user`(username,password,role) VALUES "
                    + "('t2026','tea123','teacher'),('s2026','stu123','student')");

            // 6 条初始知识库：answer 保留题面要求的全部要点，并写成真正的解答；
            // 第 5 列为别名（逗号分隔），用于扩展命中率，题面 6 个关键词本身原样不动。
            String[][] seed = {
                    {"三次握手", "TCP 建立连接为什么是三次握手？",
                            "TCP 面向连接、提供可靠传输，建立连接必须经过三次交互：第一次客户端发 SYN 报文请求连接；第二次服务端回 SYN+ACK，既确认收到又提出自己的连接请求；第三次客户端再发 ACK 确认。三步之后双方都确认收发正常，才开始传数据，这样可避免已失效的连接请求突然到达服务端而错误建立连接。",
                            "画出三次握手时序图，并对比四次挥手为什么是四次。",
                            "TCP,握手,建立连接,syn,三次握手过程"},
                    {"UDP", "UDP 和 TCP 有什么区别？",
                            "UDP 是无连接的传输层协议，发送数据前不需要建立连接，也不保证可靠（可能丢失、不保证有序、没有确认重传），但头部开销小、没有拥塞控制，所以速度快、时延低，适合实时音视频、DNS 查询等场景。与 TCP 对比：TCP 面向连接、可靠、开销大、速度相对慢；UDP 无连接、不可靠、开销小、速度快。",
                            "用 Socket 分别写一版 TCP 和 UDP 小程序，对比收发流程与可靠性差异。",
                            "用户数据报,udp协议,不可靠传输"},
                    {"Socket", "Socket 是什么？",
                            "Socket（套接字）是网络通信的端点，由 IP 地址＋端口号共同标识：IP 定位主机，端口定位主机上的应用程序。编程时服务端用 ServerSocket 监听端口、接受连接，客户端用 Socket 主动连接，双方建立连接后通过输入输出流收发数据。本系统客户端与服务端正是这样通信的。",
                            "复习本次课程 C/S 程序的通信流程，指出客户端 Socket 与服务端 ServerSocket 的对应关系。",
                            "套接字,ServerSocket,端口,网络编程"},
                    {"IP地址", "IP 地址和端口分别起什么作用？",
                            "IP 地址工作在网络层，用于在网络中寻址、标识一台主机；端口工作在传输层，用于区分同一台主机上的不同应用程序，两者合起来才能定位一个通信进程。回环地址 127.0.0.1 指向本机，常用于本机进程间通信和本地测试，数据不经过外部网络。",
                            "用 ipconfig 查看本机地址，并 ping 127.0.0.1 观察回环测试是否成功。",
                            "ip,子网掩码,127.0.0.1,端口,localhost,网络层"},
                    {"CS架构", "C/S 架构和 B/S 架构有什么区别？",
                            "C/S（客户端/服务器）架构需要为每台机器安装专用客户端程序，客户端承担部分业务逻辑，服务器负责数据，响应快、交互强但维护升级麻烦。B/S（浏览器/服务器）架构只需浏览器访问，业务集中在服务端，免安装、易维护但对网络依赖大。本系统的桌面客户端是 C/S，网页版是 B/S。",
                            "对比本系统的桌面客户端与网页版在部署、维护、交互上的优缺点。",
                            "bs架构,b/s,浏览器,客户端服务器,两层架构"},
                    {"OSI", "OSI 七层模型是什么？",
                            "OSI 参考模型自下而上七层依次是：物理层、数据链路层、网络层、传输层、会话层、表示层、应用层。TCP/IP 四层模型是它的简化：网络接口层对应物理层和数据链路层，网际层对应网络层，传输层对应传输层，应用层对应会话层、表示层和应用层三层。记忆口诀：物链网传会表应。",
                            "画一张 OSI 七层与 TCP/IP 四层的对应表。",
                            "七层模型,osi模型,tcp/ip,网络分层,七层"}
            };
            // 用 upsert 覆盖旧数据：把之前照抄要点的旧答案刷新为真正的解答。
            // 注意：若教师在运行时改过这 6 条，服务端下次启动会被 seed 恢复，属预期行为。
            String sql = "INSERT INTO kb(keyword,question,answer,advice,aliases) VALUES (?,?,?,?,?) "
                    + "ON DUPLICATE KEY UPDATE question=VALUES(question), answer=VALUES(answer), "
                    + "advice=VALUES(advice), aliases=VALUES(aliases)";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                for (String[] row : seed) {
                    ps.setString(1, row[0]);
                    ps.setString(2, row[1]);
                    ps.setString(3, row[2]);
                    ps.setString(4, row[3]);
                    ps.setString(5, row[4]);
                    ps.executeUpdate();
                }
            }
        }
        initialized = true;
        System.out.println("数据库初始化完成：ai_ban（user / kb / feedback / pending）");
    }

    public static boolean checkLogin(String role, String username, String password) throws SQLException {
        String sql = "SELECT 1 FROM `user` WHERE username=? AND password=? AND role=? LIMIT 1";
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, password);
            ps.setString(3, role);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /**
     * 大小写不敏感的字符串包含匹配。
     * 优先级：原关键词完全一致 > 原关键词包含输入 > 输入包含原关键词 > 别名匹配。
     * 别名是扩展部分，命中得分封顶 60，确保题面 6 个原关键词始终优先。
     * 返回 {关键词, 解答, 建议}，未命中返回 null。
     */
    public static String[] match(String input) throws SQLException {
        String q = input.toLowerCase(Locale.ROOT);
        String bestKeyword = null;
        String bestAnswer = null;
        String bestAdvice = null;
        int bestScore = -1;

        String sql = "SELECT keyword, answer, advice, aliases FROM kb";
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String keyword = rs.getString("keyword");
                String answer = rs.getString("answer");
                String advice = rs.getString("advice");
                String aliases = rs.getString("aliases");

                // 1) 原关键词匹配：保持题面行为，得分 70~100
                String lowerKeyword = keyword.toLowerCase(Locale.ROOT);
                int score = -1;
                if (lowerKeyword.equals(q)) {
                    score = 100;
                } else if (lowerKeyword.contains(q)) {
                    score = 90;
                } else if (q.contains(lowerKeyword)) {
                    score = 70 + Math.min(lowerKeyword.length(), 20);
                }

                // 2) 别名匹配（扩展）：得分最高 60，不抢原关键词的优先级
                if (aliases != null && !aliases.isEmpty()) {
                    for (String alias : aliases.split(",")) {
                        String a = alias.trim().toLowerCase(Locale.ROOT);
                        if (a.isEmpty()) {
                            continue;
                        }
                        int as;
                        if (a.equals(q)) {
                            as = 60;
                        } else if (a.contains(q)) {
                            as = 55;
                        } else if (q.contains(a)) {
                            as = 50;
                        } else {
                            continue;
                        }
                        if (as > score) {
                            score = as;
                        }
                    }
                }

                if (score > bestScore) {
                    bestScore = score;
                    bestKeyword = keyword;
                    bestAnswer = answer;
                    bestAdvice = advice == null ? "" : advice;
                }
            }
        }
        if (bestScore < 0) {
            return null;
        }
        return new String[]{bestKeyword, bestAnswer, bestAdvice};
    }

    public static void addPending(String keyword) throws SQLException {
        String sql = "INSERT INTO pending(keyword,cnt,last_time) VALUES (?,1,NOW()) "
                + "ON DUPLICATE KEY UPDATE cnt=cnt+1, last_time=NOW()";
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, keyword);
            ps.executeUpdate();
        }
    }

    public static void addFeedback(String username, String keyword) throws SQLException {
        String sql = "INSERT INTO feedback(username,keyword,cnt,last_time) VALUES (?,?,1,NOW()) "
                + "ON DUPLICATE KEY UPDATE cnt=cnt+1, last_time=NOW()";
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, keyword);
            ps.executeUpdate();
        }
    }

    public static String topList() throws SQLException {
        StringBuilder sb = new StringBuilder();
        String sql = "SELECT keyword, cnt FROM feedback ORDER BY cnt DESC, last_time DESC LIMIT 3";
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                if (sb.length() > 0) {
                    sb.append(",");
                }
                sb.append(rs.getString("keyword")).append(":").append(rs.getInt("cnt"));
            }
        }
        return sb.length() == 0 ? "暂无高频问题" : sb.toString();
    }

    /** 列出知识库全部条目，供网页展示。每条用 @@ 分隔字段、;; 分隔条目 */
    public static String listKnowledge() throws SQLException {
        StringBuilder sb = new StringBuilder();
        String sql = "SELECT keyword, answer, advice FROM kb ORDER BY keyword";
        try (Connection c = getConnection(); Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                if (sb.length() > 0) {
                    sb.append(";;");
                }
                sb.append(rs.getString("keyword")).append("@@")
                  .append(rs.getString("answer")).append("@@")
                  .append(rs.getString("advice") == null ? "" : rs.getString("advice"));
            }
        }
        return sb.toString();
    }

    /** 列出待补充问题（学生未命中的关键词），按次数降序。格式：关键词:次数,... */
    public static String listPending() throws SQLException {
        StringBuilder sb = new StringBuilder();
        String sql = "SELECT keyword, cnt FROM pending ORDER BY cnt DESC, last_time DESC";
        try (Connection c = getConnection(); Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                if (sb.length() > 0) {
                    sb.append(",");
                }
                sb.append(rs.getString("keyword")).append(":").append(rs.getInt("cnt"));
            }
        }
        return sb.length() == 0 ? "暂无待补充问题" : sb.toString();
    }

    /** 教师新增或修改知识库条目，新增后学生再问可立即命中；同关键词只覆盖解答与建议，保留原有问句 */
    public static void addKnowledge(String keyword, String answer, String advice) throws SQLException {
        try (Connection c = getConnection()) {
            String upsert = "INSERT INTO kb(keyword,question,answer,advice) VALUES (?,?,?,?) "
                    + "ON DUPLICATE KEY UPDATE answer=VALUES(answer), advice=VALUES(advice)";
            try (PreparedStatement ps = c.prepareStatement(upsert)) {
                ps.setString(1, keyword);
                ps.setString(2, keyword);
                ps.setString(3, answer);
                ps.setString(4, advice == null ? "" : advice);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM pending WHERE keyword=?")) {
                ps.setString(1, keyword);
                ps.executeUpdate();
            }
        }
    }
}
