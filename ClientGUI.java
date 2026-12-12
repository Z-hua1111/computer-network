import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

/**
 * 应答 ACK · 课程知识库答疑小助手 —— 客户端（Swing 图形界面版）
 *
 * 功能与控制台版完全一致，仅界面不同；同样遵守题面 4.1 / 4.3 的通信约定。
 * 连接后先读服务端 ACK 标识行并显示在消息区，登录后按角色显示不同功能按钮。
 * 网络收发放在后台线程，避免阻塞界面（Swing EDT）。
 *
 * 运行：java ClientGUI
 */
public class ClientGUI extends JFrame {

    private static final String DEFAULT_HOST = "127.0.0.1";
    private static final int DEFAULT_PORT = 9213;

    private final JTextField hostField = new JTextField(DEFAULT_HOST, 10);
    private final JTextField portField = new JTextField(String.valueOf(DEFAULT_PORT), 6);
    private final JTextField userField = new JTextField(10);
    private final JPasswordField passField = new JPasswordField(10);
    private final JComboBoxRole roleBox = new JComboBoxRole();

    private final JButton connectBtn = new JButton("连接");
    private final JButton loginBtn = new JButton("登录");
    private final JButton askBtn = new JButton("AI 答疑");
    private final JButton feedbackBtn = new JButton("提交难点");
    private final JButton topBtn = new JButton("高频问题Top3");
    private final JButton addBtn = new JButton("补充知识库");
    private final JButton quitBtn = new JButton("退出");

    private final JTextArea log = new JTextArea();

    private Socket socket;
    private BufferedReader in;
    private PrintWriter out;
    private String role;
    private String username;
    private int loginTries = 0;
    private volatile boolean busy = false;

    public ClientGUI() {
        super("应答 ACK · 课程知识库答疑小助手");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(720, 560);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(8, 8));

        // 顶部：连接 + 登录区
        JPanel top = new JPanel();
        top.setBorder(BorderFactory.createEmptyBorder(8, 8, 0, 8));
        top.setLayout(new GridLayout(2, 1, 4, 4));

        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        row1.add(new JLabel("主机："));
        row1.add(hostField);
        row1.add(new JLabel("端口："));
        row1.add(portField);
        row1.add(connectBtn);

        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        row2.add(new JLabel("角色："));
        row2.add(roleBox);
        row2.add(new JLabel("用户名："));
        row2.add(userField);
        row2.add(new JLabel("密码："));
        row2.add(passField);
        row2.add(loginBtn);

        top.add(row1);
        top.add(row2);
        add(top, BorderLayout.NORTH);

        // 中部：消息显示区
        log.setEditable(false);
        log.setFont(new Font("微软雅黑", Font.PLAIN, 13));
        log.setBackground(new Color(250, 250, 250));
        JScrollPane scroll = new JScrollPane(log);
        scroll.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
        // 【加分项】AI 生成内容显式标识与免责说明（界面常驻）
        JLabel disclaimer = new JLabel(
                "※ 本系统回答由课程知识库关键词匹配生成，仅供学习参考，不作为唯一答案，请以教师讲解为准。");
        disclaimer.setForeground(new Color(120, 120, 120));
        JPanel centerPanel = new JPanel(new BorderLayout());
        centerPanel.add(disclaimer, BorderLayout.NORTH);
        centerPanel.add(scroll, BorderLayout.CENTER);
        add(centerPanel, BorderLayout.CENTER);

        // 底部：功能按钮区（登录后按角色显示）
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.CENTER));
        bottom.setBorder(BorderFactory.createEmptyBorder(0, 8, 8, 8));
        bottom.add(askBtn);
        bottom.add(feedbackBtn);
        bottom.add(topBtn);
        bottom.add(addBtn);
        bottom.add(quitBtn);
        add(bottom, BorderLayout.SOUTH);

        // 初始状态：未连接时除连接/退出外全部禁用
        setButtonsEnabled(false);
        quitBtn.setEnabled(true);

        connectBtn.addActionListener(this::onConnect);
        loginBtn.addActionListener(this::onLogin);
        askBtn.addActionListener(e -> onAsk());
        feedbackBtn.addActionListener(e -> onFeedback());
        topBtn.addActionListener(e -> onTopList());
        addBtn.addActionListener(e -> onAdd());
        quitBtn.addActionListener(e -> onQuit());

        append("欢迎使用 应答 ACK · 课程知识库答疑小助手。");
        append("请先填写主机和端口，点击【连接】。");
    }

    /** 连接服务端，并读取首行 ACK 标识 */
    private void onConnect(ActionEvent e) {
        String host = hostField.getText().trim();
        int port;
        try {
            port = Integer.parseInt(portField.getText().trim());
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "端口必须是数字", "输入错误", JOptionPane.ERROR_MESSAGE);
            return;
        }
        final int p = port;
        setControlsEnabled(false);
        runBackground(() -> {
            try {
                socket = new Socket(host, p);
                in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
                String banner = in.readLine();
                final String b = banner;
                SwingUtilities.invokeLater(() -> {
                    append(b == null ? "(未收到标识行)" : b);
                    connectBtn.setEnabled(false);
                    // 【修复】连接成功后要重新放开登录输入框，原代码漏了这三行，导致点完连接后账号密码框被禁用、敲不进字
                    userField.setEnabled(true);
                    passField.setEnabled(true);
                    roleBox.setEnabled(true);
                    loginBtn.setEnabled(true);
                    if (b != null && (b.startsWith("AIBAN|") || b.startsWith("ACK|"))) {
                        append("连接成功，请登录。");
                    } else {
                        append("警告：服务端标识行异常，请确认服务端程序。");
                    }
                });
            } catch (IOException ex) {
                final String msg = ex.getMessage();
                SwingUtilities.invokeLater(() -> {
                    append("连接失败：" + msg);
                    setControlsEnabled(true);
                });
            }
        });
    }

    /** 登录，失败最多 3 次 */
    private void onLogin(ActionEvent e) {
        String r = roleBox.getRole();
        String u = userField.getText().trim();
        String pw = new String(passField.getPassword());
        if (u.isEmpty() || pw.isEmpty()) {
            JOptionPane.showMessageDialog(this, "用户名和密码不能为空", "输入错误", JOptionPane.ERROR_MESSAGE);
            return;
        }
        final String msg = "LOGIN|" + r + "|" + safe(u) + "|" + safe(pw);
        asyncRequest(msg, resp -> {
            append("服务端：" + resp);
            if (resp != null && resp.startsWith("OK|")) {
                role = r;
                username = u;
                loginBtn.setEnabled(false);
                showRoleButtons();
                append("登录成功！当前角色：" + ("teacher".equals(role) ? "教师" : "学生"));
            } else {
                loginTries++;
                if (resp != null && resp.startsWith("ERR|登录失败次数")) {
                    append("登录失败已达上限，请重新连接。");
                    setControlsEnabled(true);
                    connectBtn.setEnabled(true);
                } else if (loginTries >= 3) {
                    append("三次登录失败，请重新连接。");
                    setControlsEnabled(true);
                    connectBtn.setEnabled(true);
                }
            }
        });
    }

    private void onAsk() {
        String kw = JOptionPane.showInputDialog(this, "请输入问题关键词（如：三次握手）：", "AI 答疑", JOptionPane.QUESTION_MESSAGE);
        if (kw == null || kw.trim().isEmpty()) {
            return;
        }
        asyncRequest("ASK|" + safe(kw.trim()), resp -> {
            append(">>> ASK|" + kw.trim());
            if (resp != null && resp.startsWith("OK|")) {
                String[] p = resp.split("\\|", -1);
                append("【知识点】" + (p.length > 1 ? p[1] : ""));
                append("【解  答】" + (p.length > 2 ? p[2] : ""));
                append("【学习建议】" + (p.length > 3 ? p[3] : ""));
                // 【加分项】每条 AI 答疑结果后追加生成来源与免责提示
                append("※ 以上内容由课程知识库自动匹配生成，仅供参考，不作为最终结论。");
            } else {
                append("服务端：" + resp);
            }
        });
    }

    private void onFeedback() {
        String kw = JOptionPane.showInputDialog(this, "请输入学习难点关键词：", "提交难点", JOptionPane.QUESTION_MESSAGE);
        if (kw == null || kw.trim().isEmpty()) {
            return;
        }
        asyncRequest("FEEDBACK|" + safe(kw.trim()), resp -> append("服务端：" + resp));
    }

    private void onTopList() {
        asyncRequest("TOPLIST|", resp -> append("服务端：" + resp));
    }

    private void onAdd() {
        String kw = JOptionPane.showInputDialog(this, "关键词：", "补充知识库", JOptionPane.QUESTION_MESSAGE);
        if (kw == null || kw.trim().isEmpty()) {
            return;
        }
        String ans = JOptionPane.showInputDialog(this, "解答：", "补充知识库", JOptionPane.QUESTION_MESSAGE);
        if (ans == null || ans.trim().isEmpty()) {
            return;
        }
        String adv = JOptionPane.showInputDialog(this, "延伸学习建议：", "补充知识库", JOptionPane.QUESTION_MESSAGE);
        if (adv == null) {
            adv = "";
        }
        asyncRequest("ADD|" + safe(kw.trim()) + "|" + safe(ans.trim()) + "|" + safe(adv.trim()),
                resp -> append("服务端：" + resp));
    }

    private void onQuit() {
        if (out != null) {
            out.println("QUIT|");
            append("服务端：BYE|  已退出。");
        }
        closeAll();
        dispose();
    }

    /** 后台发送请求并回调处理应答，期间的按钮禁用防止并发 */
    private void asyncRequest(String msg, java.util.function.Consumer<String> handler) {
        if (out == null || in == null || busy) {
            return;
        }
        busy = true;
        setButtonsEnabled(false);
        runBackground(() -> {
            String resp = null;
            try {
                out.println(msg);
                resp = in.readLine();
            } catch (IOException ex) {
                resp = "ERR|网络异常：" + ex.getMessage();
            }
            final String r = resp;
            SwingUtilities.invokeLater(() -> {
                busy = false;
                if (role == null) {
                    // 登录阶段
                    loginBtn.setEnabled(true);
                } else {
                    showRoleButtons();
                }
                handler.accept(r);
            });
        });
    }

    private void runBackground(Runnable task) {
        Thread t = new Thread(task);
        t.setDaemon(true);
        t.start();
    }

    private void showRoleButtons() {
        setButtonsEnabled(false);
        if ("teacher".equals(role)) {
            topBtn.setEnabled(true);
            addBtn.setEnabled(true);
        } else {
            askBtn.setEnabled(true);
            feedbackBtn.setEnabled(true);
        }
        quitBtn.setEnabled(true);
    }

    private void setButtonsEnabled(boolean enabled) {
        askBtn.setEnabled(enabled);
        feedbackBtn.setEnabled(enabled);
        topBtn.setEnabled(enabled);
        addBtn.setEnabled(enabled);
    }

    private void setControlsEnabled(boolean enabled) {
        hostField.setEnabled(enabled);
        portField.setEnabled(enabled);
        connectBtn.setEnabled(enabled);
        roleBox.setEnabled(enabled);
        userField.setEnabled(enabled);
        passField.setEnabled(enabled);
        loginBtn.setEnabled(enabled);
    }

    private void append(String line) {
        log.append(line + "\n");
        log.setCaretPosition(log.getDocument().getLength());
    }

    private void closeAll() {
        try {
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
        } catch (IOException ignored) {
        }
    }

    private static String safe(String s) {
        return s == null ? "" : s.replace('|', '｜').replace('\r', ' ').replace('\n', ' ').trim();
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new ClientGUI().setVisible(true));
    }

    /** 极简角色下拉框（避免依赖额外类，直接用字符串数组） */
    private static class JComboBoxRole extends javax.swing.JComboBox<String> {
        JComboBoxRole() {
            super(new String[]{"student（学生）", "teacher（教师）"});
        }

        String getRole() {
            return getSelectedIndex() == 1 ? "teacher" : "student";
        }
    }
}
