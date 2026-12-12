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
                    + "advice TEXT"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");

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

            String[][] seed = {
                    {"三次握手", "TCP 建立连接为什么是三次握手？", "SYN、SYN+ACK、ACK 三个步骤；面向连接；可靠传输", "画出三次握手时序图，并对比四次挥手"},
                    {"UDP", "UDP 和 TCP 有什么区别？", "无连接、不保证可靠、开销小、速度快；与 TCP 对比", "用 Socket 分别写一版 TCP 和 UDP 小程序对比"},
                    {"Socket", "Socket 是什么？", "由 IP 地址＋端口号共同标识；ServerSocket 监听、Socket 连接", "复习本次课程 C/S 程序的通信流程"},
                    {"IP地址", "IP 地址和端口分别起什么作用？", "网络层寻址；端口用于区分应用程序；回环地址 127.0.0.1", "用 ipconfig 查看本机地址并 ping 127.0.0.1"},
                    {"CS架构", "C/S 架构和 B/S 架构有什么区别？", "客户端/服务器需专用客户端；B/S 通过浏览器访问", "对比本系统的客户端与常见网页系统的优缺点"},
                    {"OSI", "OSI 七层模型是什么？", "七层名称；与 TCP/IP 四层的对应关系", "画一张七层与四层的对应表"}
            };
            String sql = "INSERT IGNORE INTO kb(keyword,question,answer,advice) VALUES (?,?,?,?)";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                for (String[] row : seed) {
                    ps.setString(1, row[0]);
                    ps.setString(2, row[1]);
                    ps.setString(3, row[2]);
                    ps.setString(4, row[3]);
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
     * 优先级：完全一致 > 知识库关键词包含输入 > 输入包含知识库关键词。
     * 返回 {关键词, 解答, 建议}，未命中返回 null。
     */
    public static String[] match(String input) throws SQLException {
        String q = input.toLowerCase(Locale.ROOT);
        String bestKeyword = null;
        String bestAnswer = null;
        String bestAdvice = null;
        int bestScore = -1;

        String sql = "SELECT keyword, answer, advice FROM kb";
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String keyword = rs.getString("keyword");
                String answer = rs.getString("answer");
                String advice = rs.getString("advice");
                String lowerKeyword = keyword.toLowerCase(Locale.ROOT);
                int score;
                if (lowerKeyword.equals(q)) {
                    score = 100;
                } else if (lowerKeyword.contains(q)) {
                    score = 90;
                } else if (q.contains(lowerKeyword)) {
                    score = 70 + Math.min(lowerKeyword.length(), 20);
                } else {
                    continue;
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

    /** 教师新增或修改知识库条目，新增后学生再问可立即命中 */
    public static void addKnowledge(String keyword, String answer, String advice) throws SQLException {
        try (Connection c = getConnection()) {
            String upsert = "INSERT INTO kb(keyword,question,answer,advice) VALUES (?,?,?,?) "
                    + "ON DUPLICATE KEY UPDATE question=VALUES(question), answer=VALUES(answer), advice=VALUES(advice)";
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
