/**
 * 应答 ACK · 课程知识库答疑小助手 —— 客户端（Swing 图形界面版 / 轻量化 AI 问答风格）
 *
 * 网络协议、收发逻辑、登录锁定等一律保留；仅重构界面。
 * 登录页：顶部固定「连接服务端」栏 + 居中登录卡片。
 * 登录后按角色进入两套不同界面：
 *   - 学生端：对话流 + 提交学习难点 + 知识库词条（筛选/展开解答/一键提问）
 *   - 教师端：数据看板（概览 / 高频 Top3 / 待补充 / 知识库管理 / 补充知识库）
 *
 * 说明：本文件曾因清理脚本误删，现由已编译的 class 反编译恢复并重新整理，
 * 功能与界面与原实现一致，个别局部变量名由反编译工具生成。
 *
 * 运行：java ClientGUI
 */
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.border.Border;
import java.awt.BasicStroke;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.UIManager;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

public class ClientGUI
extends JFrame {
    private static final String DEFAULT_HOST = "127.0.0.1";
    private static final int DEFAULT_PORT = 9213;
    private static final Color C_STUDENT = new Color(15, 110, 86);
    private static final Color C_STUDENT_LIGHT = new Color(222, 244, 236);
    private static final Color C_TEACHER = new Color(24, 95, 165);
    private static final Color C_TEACHER_LIGHT = new Color(225, 239, 252);
    private static final Color C_ORANGE = new Color(186, 117, 23);
    private static final Color C_GREEN = new Color(29, 158, 117);
    private static final Color C_BG = new Color(233, 239, 247);
    private static final Color C_CARD = Color.WHITE;
    private static final Color C_BORDER = new Color(203, 216, 232);
    private static final Color C_FIELD_BORDER = new Color(190, 206, 224);
    private static final Color C_FIELD_DISABLED = new Color(236, 241, 248);
    private static final Color C_TEXT = new Color(27, 38, 54);
    private static final Color C_TEXT_SEC = new Color(88, 101, 120);
    private static final Color C_TEXT_HINT = new Color(124, 138, 158);
    private static final Font F_TITLE = new Font("微软雅黑", 1, 17);
    private static final Font F_SUB = new Font("微软雅黑", 0, 12);
    private static final Font F_BODY = new Font("微软雅黑", 0, 13);
    private static final Font F_SMALL = new Font("微软雅黑", 0, 11);
    private Socket socket;
    private BufferedReader in;
    private PrintWriter out;
    private String role;
    private String username;
    private int loginTries = 0;
    private volatile boolean busy = false;
    private JTextField hostField = new RoundTextField("127.0.0.1", 10);
    private JTextField portField = new RoundTextField(String.valueOf(9213), 6);
    private JTextField userField = new RoundTextField(10);
    private JPasswordField passField = new RoundPasswordField(10);
    private JComboBoxRole roleBox = new JComboBoxRole();
    private JButton connectBtn = new JButton("连接");
    private JButton loginBtn = new JButton("登录");
    private JLabel loginStatus = new JLabel("请先在上方连接服务端", 0);
    private CardLayout studentCards;
    private JPanel studentCardPanel;
    private final List<JButton> studentNavBtns = new ArrayList<JButton>();
    private JPanel chatArea;
    private JScrollPane chatScroll;
    private JTextField askInput = new JTextField();
    private JButton askBtn = new JButton("发送");
    private JTextField fbInput = new RoundTextField();
    private JLabel fbStatus = new JLabel(" ");
    private JPanel kbListPanel;
    private JLabel kbCountLabel = new JLabel(" ");
    private JTextField kbSearch = new RoundTextField();
    private final List<String[]> studentKbEntries = new ArrayList<String[]>();
    private final java.util.Set<String> kbOpenKeys = new java.util.HashSet<String>();
    private JLabel statTop = new JLabel("0");
    private JLabel statPending = new JLabel("0");
    private JLabel statKb = new JLabel("0");
    private JPanel topTarget;
    private JPanel pendingTarget;
    private JTextField addKw = new RoundTextField();
    private JTextArea addAns = new JTextArea();
    private JTextArea addAdv = new JTextArea();
    private JLabel addStatus = new JLabel(" ");
    private JLabel addTitle;
    private JLabel addHint;
    private JButton addBtn;
    private String editingKeyword;
    private JPanel teacherKbTarget;
    private JLabel teacherKbCount;
    private JLabel teacherStatus = new JLabel("");
    private CardLayout teacherCards;
    private JPanel teacherCardPanel;
    private final List<JButton> teacherNavBtns = new ArrayList<JButton>();
    private final Object ioLock = new Object();

    public ClientGUI() {
        super("应答 ACK · 课程知识库答疑小助手");
        UIManager.put("ScrollBar.width", 10);
        UIManager.put("ScrollBarUI", SlimScrollBarUI.class.getName());
        this.setDefaultCloseOperation(3);
        this.setSize(880, 640);
        this.setMinimumSize(new Dimension(840, 600));
        this.setLocationRelativeTo(null);
        this.setLayout(new BorderLayout());
        this.getContentPane().setBackground(C_BG);
        this.add((Component)this.buildLoginPanel(), "Center");
        this.connectBtn.addActionListener(this::onConnect);
        this.loginBtn.addActionListener(this::onLogin);
        this.askBtn.addActionListener(actionEvent -> this.onAsk());
        this.askInput.addKeyListener(new KeyAdapter(){

            @Override
            public void keyPressed(KeyEvent keyEvent) {
                if (keyEvent.getKeyCode() == 10) {
                    ClientGUI.this.onAsk();
                }
            }
        });
        this.setLoginInputsEnabled(false);
    }

    private JPanel buildLoginPanel() {
        JPanel jPanel = new JPanel(new BorderLayout());
        jPanel.setBackground(C_BG);
        JPanel jPanel2 = new JPanel(new BorderLayout());
        jPanel2.setBackground(C_CARD);
        jPanel2.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, C_BORDER), BorderFactory.createEmptyBorder(10, 18, 10, 18)));
        JPanel jPanel3 = new JPanel(new FlowLayout(0, 10, 0));
        jPanel3.setOpaque(false);
        jPanel3.add(this.badge("ACK", C_STUDENT, Color.WHITE, 32));
        JPanel jPanel4 = new JPanel();
        jPanel4.setOpaque(false);
        jPanel4.setLayout(new BoxLayout(jPanel4, 1));
        JLabel jLabel = new JLabel("应答 ACK");
        jLabel.setFont(new Font("微软雅黑", 1, 14));
        jLabel.setForeground(C_TEXT);
        JLabel jLabel2 = new JLabel("课程知识库智能答疑");
        jLabel2.setFont(F_SMALL);
        jLabel2.setForeground(C_TEXT_HINT);
        jPanel4.add(jLabel);
        jPanel4.add(jLabel2);
        jPanel3.add(jPanel4);
        jPanel2.add((Component)jPanel3, "West");
        JPanel jPanel5 = new JPanel(new FlowLayout(2, 8, 0));
        jPanel5.setOpaque(false);
        jPanel5.add(this.label("主机"));
        this.styleField(this.hostField, 118);
        jPanel5.add(this.hostField);
        jPanel5.add(this.label("端口"));
        this.styleField(this.portField, 62);
        jPanel5.add(this.portField);
        this.connectBtn = this.roundBtn("连接", C_STUDENT, Color.WHITE);
        this.connectBtn.setPreferredSize(new Dimension(72, 30));
        jPanel5.add(this.connectBtn);
        jPanel2.add((Component)jPanel5, "East");
        jPanel.add((Component)jPanel2, "North");
        JPanel jPanel6 = new JPanel(new GridBagLayout());
        jPanel6.setBackground(C_BG);
        RoundedPanel roundedPanel = new RoundedPanel(20, C_CARD, C_BORDER);
        roundedPanel.setLayout(new BoxLayout(roundedPanel, 1));
        roundedPanel.setBorder(BorderFactory.createEmptyBorder(28, 34, 24, 34));
        roundedPanel.setPreferredSize(new Dimension(404, 364));
        JLabel jLabel3 = new JLabel("欢迎登录");
        jLabel3.setFont(F_TITLE);
        jLabel3.setForeground(C_TEXT);
        jLabel3.setAlignmentX(0.0f);
        jLabel3.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        roundedPanel.add(jLabel3);
        roundedPanel.add(Box.createVerticalStrut(4));
        JLabel jLabel4 = new JLabel("连接服务端后，输入账号密码登录对应工作台");
        jLabel4.setFont(F_SMALL);
        jLabel4.setForeground(C_TEXT_HINT);
        jLabel4.setAlignmentX(0.0f);
        jLabel4.setMaximumSize(new Dimension(Integer.MAX_VALUE, 18));
        roundedPanel.add(jLabel4);
        roundedPanel.add(Box.createVerticalStrut(20));
        JPanel jPanel7 = new JPanel(new GridBagLayout());
        jPanel7.setOpaque(false);
        jPanel7.setAlignmentX(0.0f);
        GridBagConstraints gridBagConstraints = new GridBagConstraints();
        gridBagConstraints.fill = 2;
        gridBagConstraints.anchor = 17;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.gridx = 0;
        gridBagConstraints.weightx = 0.0;
        gridBagConstraints.insets = new Insets(0, 0, 10, 10);
        jPanel7.add((Component)this.label("角色"), gridBagConstraints);
        gridBagConstraints.gridx = 1;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.insets = new Insets(0, 0, 10, 0);
        this.roleBox.setFont(F_BODY);
        jPanel7.add((Component)this.roleBox, gridBagConstraints);
        gridBagConstraints.gridy = 1;
        gridBagConstraints.gridx = 0;
        gridBagConstraints.weightx = 0.0;
        gridBagConstraints.insets = new Insets(0, 0, 10, 10);
        jPanel7.add((Component)this.label("用户名"), gridBagConstraints);
        gridBagConstraints.gridx = 1;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.insets = new Insets(0, 0, 10, 0);
        this.styleField(this.userField, 0);
        this.userField.setPreferredSize(new Dimension(0, 36));
        jPanel7.add((Component)this.userField, gridBagConstraints);
        gridBagConstraints.gridy = 2;
        gridBagConstraints.gridx = 0;
        gridBagConstraints.weightx = 0.0;
        gridBagConstraints.insets = new Insets(0, 0, 14, 10);
        jPanel7.add((Component)this.label("密码"), gridBagConstraints);
        gridBagConstraints.gridx = 1;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.insets = new Insets(0, 0, 14, 0);
        this.styleField(this.passField, 0);
        this.passField.setPreferredSize(new Dimension(0, 36));
        jPanel7.add((Component)this.passField, gridBagConstraints);
        gridBagConstraints.gridy = 3;
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridwidth = 2;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.insets = new Insets(0, 0, 0, 0);
        this.loginBtn = this.roundBtn("登录", C_STUDENT, Color.WHITE);
        this.loginBtn.setPreferredSize(new Dimension(0, 36));
        jPanel7.add((Component)this.loginBtn, gridBagConstraints);
        jPanel7.setMaximumSize(new Dimension(Integer.MAX_VALUE, 200));
        roundedPanel.add(jPanel7);
        roundedPanel.add(Box.createVerticalStrut(12));
        this.loginStatus.setFont(F_SMALL);
        this.loginStatus.setForeground(C_TEXT_SEC);
        this.loginStatus.setHorizontalAlignment(0);
        this.loginStatus.setAlignmentX(0.0f);
        this.loginStatus.setMaximumSize(new Dimension(Integer.MAX_VALUE, 20));
        roundedPanel.add(this.loginStatus);
        jPanel6.add(roundedPanel);
        jPanel.add((Component)jPanel6, "Center");
        return jPanel;
    }

    private JPanel buildStudentPanel() {
        this.studentNavBtns.clear();
        JPanel jPanel = new JPanel(new BorderLayout());
        jPanel.setBackground(C_BG);
        jPanel.add((Component)this.pageHeader("应答 ACK", "课程知识库智能答疑", "学生 " + this.username, C_STUDENT, C_STUDENT_LIGHT), "North");
        JPanel jPanel2 = new JPanel();
        jPanel2.setBackground(C_CARD);
        jPanel2.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, C_BORDER), BorderFactory.createEmptyBorder(14, 10, 14, 10)));
        jPanel2.setLayout(new BoxLayout(jPanel2, 1));
        jPanel2.setPreferredSize(new Dimension(164, 0));
        JLabel jLabel = new JLabel("功能导航");
        jLabel.setFont(new Font("微软雅黑", 1, 11));
        jLabel.setForeground(C_TEXT_HINT);
        jLabel.setAlignmentX(0.0f);
        jLabel.setBorder(BorderFactory.createEmptyBorder(2, 10, 8, 0));
        jPanel2.add(jLabel);
        JButton jButton = this.sideButton("AI 答疑", C_STUDENT, C_STUDENT_LIGHT);
        JButton jButton2 = this.sideButton("提交学习难点", C_STUDENT, C_STUDENT_LIGHT);
        JButton jButton3 = this.sideButton("知识库词条", C_STUDENT, C_STUDENT_LIGHT);
        this.studentNavBtns.add(jButton);
        this.studentNavBtns.add(jButton2);
        this.studentNavBtns.add(jButton3);
        jButton.addActionListener(actionEvent -> this.selectStudentTab("chat", jButton));
        jButton2.addActionListener(actionEvent -> {
            this.selectStudentTab("feedback", jButton2);
            SwingUtilities.invokeLater(this.fbInput::requestFocusInWindow);
        });
        jButton3.addActionListener(actionEvent -> {
            this.selectStudentTab("kb", jButton3);
            this.loadKbList();
        });
        jPanel2.add(jButton);
        jPanel2.add(Box.createVerticalStrut(2));
        jPanel2.add(jButton2);
        jPanel2.add(Box.createVerticalStrut(2));
        jPanel2.add(jButton3);
        jPanel2.add(Box.createVerticalStrut(14));
        jPanel2.add(Box.createVerticalGlue());
        RoundedPanel roundedPanel = new RoundedPanel(14, C_STUDENT_LIGHT, null);
        roundedPanel.setLayout(new BoxLayout(roundedPanel, 1));
        roundedPanel.setBorder(BorderFactory.createEmptyBorder(11, 11, 11, 11));
        roundedPanel.setAlignmentX(0.0f);
        roundedPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 170));
        JLabel jLabel3 = new JLabel("小提示");
        jLabel3.setFont(new Font("微软雅黑", 1, 11));
        jLabel3.setForeground(C_STUDENT);
        jLabel3.setAlignmentX(0.0f);
        roundedPanel.add(jLabel3);
        roundedPanel.add(Box.createVerticalStrut(4));
        WrapText wrapText = this.wrapText("提问未收录的知识点，可到「提交学习难点」反馈给老师，补充入库后即可命中。", new Color(27, 107, 85), F_SMALL, 108);
        wrapText.setAlignmentX(0.0f);
        roundedPanel.add(wrapText);
        jPanel2.add(roundedPanel);
        jPanel2.add(Box.createVerticalStrut(10));
        JButton jButton5 = this.sideButton("退出登录", C_STUDENT, C_STUDENT_LIGHT);
        jButton5.addActionListener(actionEvent -> this.onQuit());
        jPanel2.add(jButton5);
        jPanel.add((Component)jPanel2, "West");
        this.studentCards = new CardLayout();
        this.studentCardPanel = new JPanel(this.studentCards);
        this.studentCardPanel.setBackground(C_BG);
        this.studentCardPanel.add((Component)this.buildChatPage(), "chat");
        this.studentCardPanel.add((Component)this.buildFeedbackPage(), "feedback");
        this.studentCardPanel.add((Component)this.buildKbPage(), "kb");
        jPanel.add((Component)this.studentCardPanel, "Center");
        this.selectStudentTab("chat", jButton);
        return jPanel;
    }

    private void selectStudentTab(String string, JButton jButton) {
        this.studentCards.show(this.studentCardPanel, string);
        for (JButton jButton2 : this.studentNavBtns) {
            boolean bl = jButton2 == jButton;
            jButton2.putClientProperty("active", bl);
            jButton2.setForeground(bl ? C_STUDENT : C_TEXT_SEC);
            jButton2.repaint();
        }
    }

    private JPanel buildChatPage() {
        JPanel jPanel = new JPanel(new BorderLayout());
        jPanel.setBackground(C_BG);
        this.chatArea = new ScrollPanel();
        this.chatArea.setLayout(new BoxLayout(this.chatArea, 1));
        this.chatArea.setBackground(C_BG);
        this.chatScroll = new JScrollPane(this.chatArea);
        this.chatScroll.setBorder(BorderFactory.createEmptyBorder());
        this.chatScroll.setHorizontalScrollBarPolicy(31);
        this.chatScroll.getViewport().setBackground(C_BG);
        this.chatScroll.getVerticalScrollBar().setUnitIncrement(16);
        JPanel jPanel2 = new JPanel(new BorderLayout());
        jPanel2.setBackground(C_BG);
        jPanel2.add((Component)this.chatScroll, "Center");
        jPanel2.add((Component)this.buildAskBar(), "South");
        jPanel.add((Component)jPanel2, "Center");
        this.addWelcome();
        return jPanel;
    }

    private JPanel buildAskBar() {
        JPanel jPanel = new JPanel(new BorderLayout());
        jPanel.setBackground(C_BG);
        jPanel.setBorder(BorderFactory.createEmptyBorder(8, 24, 16, 24));
        RoundedPanel roundedPanel = new RoundedPanel(24, C_CARD, C_BORDER);
        roundedPanel.setLayout(new BorderLayout(6, 0));
        roundedPanel.setBorder(BorderFactory.createEmptyBorder(6, 16, 6, 6));
        roundedPanel.setPreferredSize(new Dimension(0, 46));
        this.askInput.setFont(F_BODY);
        this.askInput.setOpaque(false);
        this.askInput.setForeground(C_TEXT);
        this.askInput.setBorder(BorderFactory.createEmptyBorder(0, 2, 0, 0));
        roundedPanel.add((Component)this.askInput, "Center");
        this.askBtn = this.roundBtn("发送", C_STUDENT, Color.WHITE);
        this.askBtn.setPreferredSize(new Dimension(72, 32));
        roundedPanel.add((Component)this.askBtn, "East");
        jPanel.add((Component)roundedPanel, "Center");
        return jPanel;
    }

    private JPanel buildFeedbackPage() {
        JPanel jPanel = new JPanel(new GridBagLayout());
        jPanel.setBackground(C_BG);
        RoundedPanel roundedPanel = new RoundedPanel(18, C_CARD, C_BORDER);
        roundedPanel.setLayout(new BoxLayout(roundedPanel, 1));
        roundedPanel.setBorder(BorderFactory.createEmptyBorder(26, 32, 26, 32));
        roundedPanel.setPreferredSize(new Dimension(480, 270));
        JLabel jLabel = new JLabel("提交学习难点");
        jLabel.setFont(new Font("微软雅黑", 1, 16));
        jLabel.setForeground(C_TEXT);
        jLabel.setAlignmentX(0.0f);
        roundedPanel.add(jLabel);
        roundedPanel.add(Box.createVerticalStrut(6));
        JLabel jLabel2 = new JLabel("<html>提问时提示「暂未收录」的知识点，可以在这里反馈给老师。<br>老师补充入库后，再次提问即可立即命中。</html>");
        jLabel2.setFont(F_SMALL);
        jLabel2.setForeground(C_TEXT_HINT);
        jLabel2.setAlignmentX(0.0f);
        roundedPanel.add(jLabel2);
        roundedPanel.add(Box.createVerticalStrut(18));
        JPanel jPanel2 = new JPanel(new BorderLayout(10, 0));
        jPanel2.setOpaque(false);
        jPanel2.setAlignmentX(0.0f);
        jPanel2.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        JLabel jLabel3 = new JLabel("学习难点");
        jLabel3.setFont(F_SMALL);
        jLabel3.setForeground(C_TEXT_SEC);
        jLabel3.setPreferredSize(new Dimension(64, 32));
        this.styleField(this.fbInput, 0);
        this.fbInput.setPreferredSize(new Dimension(0, 34));
        jPanel2.add((Component)jLabel3, "West");
        jPanel2.add((Component)this.fbInput, "Center");
        roundedPanel.add(jPanel2);
        roundedPanel.add(Box.createVerticalStrut(14));
        JButton jButton = this.roundBtn("提交难点", C_STUDENT, Color.WHITE);
        jButton.setAlignmentX(0.0f);
        jButton.setPreferredSize(new Dimension(120, 34));
        jButton.setMaximumSize(new Dimension(120, 34));
        jButton.addActionListener(actionEvent -> this.onFeedbackSubmit());
        this.fbInput.addKeyListener(new KeyAdapter(){

            @Override
            public void keyPressed(KeyEvent keyEvent) {
                if (keyEvent.getKeyCode() == 10) {
                    ClientGUI.this.onFeedbackSubmit();
                }
            }
        });
        roundedPanel.add(jButton);
        roundedPanel.add(Box.createVerticalStrut(12));
        this.fbStatus.setFont(F_SMALL);
        this.fbStatus.setForeground(C_TEXT_HINT);
        this.fbStatus.setAlignmentX(0.0f);
        this.fbStatus.setMaximumSize(new Dimension(Integer.MAX_VALUE, 18));
        roundedPanel.add(this.fbStatus);
        jPanel.add(roundedPanel);
        return jPanel;
    }

    private void setFbStatus(String string, boolean bl) {
        this.fbStatus.setText(string == null ? " " : string);
        this.fbStatus.setForeground(bl ? new Color(192, 57, 43) : C_STUDENT);
    }

    /* ---------- 学生端页 3：知识库词条（筛选 + 展开解答） ---------- */
    private JPanel buildKbPage() {
        JPanel page = new JPanel(new BorderLayout());
        page.setBackground(C_BG);
        page.setBorder(BorderFactory.createEmptyBorder(18, 26, 14, 26));

        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        JPanel hLeft = new JPanel();
        hLeft.setOpaque(false);
        hLeft.setLayout(new BoxLayout(hLeft, BoxLayout.Y_AXIS));
        JLabel t = new JLabel("知识库词条");
        t.setFont(new Font("微软雅黑", Font.BOLD, 16));
        t.setForeground(C_TEXT);
        t.setAlignmentX(0f);
        kbCountLabel.setFont(F_SMALL);
        kbCountLabel.setForeground(C_TEXT_HINT);
        kbCountLabel.setAlignmentX(0f);
        kbCountLabel.setText("已收录的词条，可展开查看完整解答，或直接向 AI 提问");
        hLeft.add(t);
        hLeft.add(Box.createVerticalStrut(4));
        hLeft.add(kbCountLabel);
        head.add(hLeft, BorderLayout.WEST);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        JLabel searchCap = new JLabel("筛选");
        searchCap.setFont(F_SMALL);
        searchCap.setForeground(C_TEXT_SEC);
        right.add(searchCap);
        styleField(kbSearch, 0);
        kbSearch.setPreferredSize(new Dimension(170, 30));
        kbSearch.setToolTipText("按关键词或解答内容筛选词条");
        kbSearch.addKeyListener(new KeyAdapter() {
            @Override
            public void keyReleased(KeyEvent e) {
                renderKbListFromCache();
            }
        });
        right.add(kbSearch);
        JButton refresh = roundBtn("刷新", C_STUDENT, Color.WHITE);
        refresh.setPreferredSize(new Dimension(64, 30));
        refresh.addActionListener(e -> loadKbList());
        right.add(refresh);
        head.add(right, BorderLayout.EAST);
        page.add(head, BorderLayout.NORTH);

        kbListPanel = new JPanel();
        kbListPanel.setLayout(new BoxLayout(kbListPanel, BoxLayout.Y_AXIS));
        kbListPanel.setBackground(C_BG);
        JScrollPane sp = new JScrollPane(kbListPanel);
        sp.setBorder(BorderFactory.createEmptyBorder(14, 0, 0, 0));
        sp.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.getViewport().setBackground(C_BG);
        sp.getVerticalScrollBar().setUnitIncrement(16);
        page.add(sp, BorderLayout.CENTER);
        return page;
    }

    private void loadKbList() {
        if (kbListPanel == null) {
            return;
        }
        kbListPanel.removeAll();
        kbListPanel.add(emptyHint("加载中…"));
        kbListPanel.revalidate();
        kbListPanel.repaint();
        asyncRequest("KBLIST|", resp -> SwingUtilities.invokeLater(() -> renderKbList(resp)));
    }

    private void renderKbList(String resp) {
        if (kbListPanel == null) {
            return;
        }
        if (!(resp != null && resp.startsWith("OK|"))) {
            kbListPanel.removeAll();
            kbListPanel.add(emptyHint("服务端：" + (resp == null ? "无响应" : resp)));
            kbListPanel.revalidate();
            kbListPanel.repaint();
            return;
        }
        studentKbEntries.clear();
        String v = resp.substring(3).trim();
        if (!(v.isEmpty() || v.startsWith("暂无"))) {
            for (String item : v.split(";;")) {
                String[] p = item.split("@@", -1);
                String kw = p[0].trim();
                if (kw.isEmpty()) {
                    continue;
                }
                studentKbEntries.add(new String[]{
                        kw,
                        p.length > 1 ? p[1].trim() : "",
                        p.length > 2 ? p[2].trim() : ""});
            }
        }
        kbCountLabel.setText("已收录 " + studentKbEntries.size()
                + " 个知识点 · 可展开查看完整解答，或直接向 AI 提问");
        renderKbListFromCache();
    }

    private void renderKbListFromCache() {
        if (kbListPanel == null) {
            return;
        }
        kbListPanel.removeAll();
        String q = kbSearch.getText().trim().toLowerCase();
        int shown = 0;
        for (String[] e : studentKbEntries) {
            if (!q.isEmpty()
                    && !e[0].toLowerCase().contains(q)
                    && !e[1].toLowerCase().contains(q)
                    && !e[2].toLowerCase().contains(q)) {
                continue;
            }
            shown++;
            kbListPanel.add(kbItem(shown, e[0], e[1], e[2]));
            kbListPanel.add(Box.createVerticalStrut(10));
        }
        if (studentKbEntries.isEmpty()) {
            kbListPanel.add(emptyHint("知识库暂无词条"));
        } else if (shown == 0) {
            kbListPanel.add(emptyHint("没有找到与「" + kbSearch.getText().trim() + "」相关的词条"));
        }
        kbListPanel.revalidate();
        kbListPanel.repaint();
    }

    private JPanel kbItem(int no, String keyword, String answer, String advice) {
        boolean open = kbOpenKeys.contains(keyword);
        RoundedPanel card = new RoundedPanel(16, C_CARD, C_BORDER);
        card.setLayout(new BorderLayout());
        card.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        card.setAlignmentX(0f);

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        left.setOpaque(false);
        left.add(badge(String.format("%02d", no), C_STUDENT_LIGHT, C_STUDENT, 24));
        JLabel kw = new JLabel(keyword);
        kw.setFont(new Font("微软雅黑", Font.BOLD, 14));
        kw.setForeground(C_TEXT);
        left.add(kw);
        top.add(left, BorderLayout.WEST);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        JButton toggle = roundBtn(open ? "收起解答" : "查看解答", C_STUDENT_LIGHT, C_STUDENT);
        toggle.setPreferredSize(new Dimension(88, 28));
        toggle.addActionListener(e -> {
            if (!kbOpenKeys.remove(keyword)) {
                kbOpenKeys.add(keyword);
            }
            renderKbListFromCache();
        });
        right.add(toggle);
        JButton ask = roundBtn("向 AI 提问", C_STUDENT, Color.WHITE);
        ask.setPreferredSize(new Dimension(94, 28));
        ask.addActionListener(e -> askKeyword(keyword));
        right.add(ask);
        top.add(right, BorderLayout.EAST);
        card.add(top, BorderLayout.NORTH);

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBorder(BorderFactory.createEmptyBorder(10, 34, 2, 4));

        if (open) {
            JPanel segAns = segment("解答", answer, C_GREEN, C_STUDENT, 470);
            segAns.setAlignmentX(0f);
            body.add(segAns);
            if (advice != null && !advice.isEmpty()) {
                body.add(Box.createVerticalStrut(10));
                JPanel segAdv = segment("延伸建议", advice, C_ORANGE, new Color(0x85, 0x4F, 0x0B), 470);
                segAdv.setAlignmentX(0f);
                body.add(segAdv);
            }
        } else {
            String brief = answer == null ? "" : answer;
            if (brief.length() > 50) {
                brief = brief.substring(0, 50) + "…";
            }
            WrapText preview = wrapText(brief, C_TEXT_SEC, F_SMALL, 470);
            preview.setAlignmentX(0f);
            body.add(preview);
        }
        card.add(body, BorderLayout.CENTER);

        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, card.getPreferredSize().height));
        return card;
    }

    private void askKeyword(String keyword) {
        if (!studentNavBtns.isEmpty()) {
            selectStudentTab("chat", studentNavBtns.get(0));
        }
        askInput.setText(keyword);
        onAsk();
    }

    private JPanel buildTeacherPanel() {
        this.teacherNavBtns.clear();
        JPanel jPanel = new JPanel(new BorderLayout());
        jPanel.setBackground(C_BG);
        jPanel.add((Component)this.pageHeader("应答 ACK · 教师工作台", "知识库运营与学情分析", "教师 " + this.username, C_TEACHER, C_TEACHER_LIGHT), "North");
        JPanel jPanel2 = new JPanel();
        jPanel2.setBackground(C_CARD);
        jPanel2.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, C_BORDER), BorderFactory.createEmptyBorder(14, 10, 14, 10)));
        jPanel2.setLayout(new BoxLayout(jPanel2, 1));
        jPanel2.setPreferredSize(new Dimension(176, 0));
        JButton jButton = this.sideButton("数据概览", C_TEACHER, C_TEACHER_LIGHT);
        JButton jButton2 = this.sideButton("高频问题 Top3", C_TEACHER, C_TEACHER_LIGHT);
        JButton jButton3 = this.sideButton("待补充问题", C_TEACHER, C_TEACHER_LIGHT);
        JButton jButton4 = this.sideButton("知识库管理", C_TEACHER, C_TEACHER_LIGHT);
        JButton jButton4b = this.sideButton("补充知识库", C_TEACHER, C_TEACHER_LIGHT);
        this.teacherNavBtns.add(jButton);
        this.teacherNavBtns.add(jButton2);
        this.teacherNavBtns.add(jButton3);
        this.teacherNavBtns.add(jButton4);
        this.teacherNavBtns.add(jButton4b);
        jButton.addActionListener(actionEvent -> this.selectTeacherTab("overview", jButton));
        jButton2.addActionListener(actionEvent -> this.selectTeacherTab("top", jButton2));
        jButton3.addActionListener(actionEvent -> this.selectTeacherTab("pending", jButton3));
        jButton4.addActionListener(actionEvent -> {
            this.selectTeacherTab("kb", jButton4);
            this.loadKbManage();
        });
        jButton4b.addActionListener(actionEvent -> {
            this.resetAddForm();
            this.selectTeacherTab("add", jButton4b);
        });
        jPanel2.add(jButton);
        jPanel2.add(Box.createVerticalStrut(2));
        jPanel2.add(jButton2);
        jPanel2.add(Box.createVerticalStrut(2));
        jPanel2.add(jButton3);
        jPanel2.add(Box.createVerticalStrut(2));
        jPanel2.add(jButton4);
        jPanel2.add(Box.createVerticalStrut(2));
        jPanel2.add(jButton4b);
        jPanel2.add(Box.createVerticalGlue());
        JButton jButton5 = this.sideButton("退出登录", C_TEACHER, C_TEACHER_LIGHT);
        jButton5.addActionListener(actionEvent -> this.onQuit());
        jPanel2.add(jButton5);
        jPanel.add((Component)jPanel2, "West");
        this.teacherCards = new CardLayout();
        this.teacherCardPanel = new JPanel(this.teacherCards);
        this.teacherCardPanel.setBackground(C_BG);
        this.teacherCardPanel.add((Component)this.buildOverviewPage(), "overview");
        this.teacherCardPanel.add((Component)this.buildTopPage(), "top");
        this.teacherCardPanel.add((Component)this.buildPendingPage(), "pending");
        this.teacherCardPanel.add((Component)this.buildKbManagePage(), "kb");
        this.teacherCardPanel.add((Component)this.buildAddPage(), "add");
        jPanel.add((Component)this.teacherCardPanel, "Center");
        this.selectTeacherTab("overview", jButton);
        return jPanel;
    }

    private void selectTeacherTab(String string, JButton jButton) {
        this.teacherCards.show(this.teacherCardPanel, string);
        for (JButton jButton2 : this.teacherNavBtns) {
            boolean bl = jButton2 == jButton;
            jButton2.putClientProperty("active", bl);
            jButton2.setForeground(bl ? C_TEACHER : C_TEXT_SEC);
            jButton2.repaint();
        }
    }

    private JPanel buildOverviewPage() {
        JPanel jPanel = new JPanel(new BorderLayout());
        jPanel.setBackground(C_BG);
        jPanel.setBorder(BorderFactory.createEmptyBorder(16, 18, 18, 18));
        JPanel jPanel2 = new JPanel(new GridLayout(1, 3, 12, 0));
        jPanel2.setOpaque(false);
        jPanel2.setPreferredSize(new Dimension(0, 106));
        jPanel2.add(this.statCard("高频问题", this.statTop, C_TEACHER));
        jPanel2.add(this.statCard("待补充问题", this.statPending, C_ORANGE));
        jPanel2.add(this.statCard("知识库词条", this.statKb, C_GREEN));
        jPanel.add((Component)jPanel2, "North");
        RoundedPanel roundedPanel = new RoundedPanel(16, C_CARD, C_BORDER);
        roundedPanel.setLayout(new BoxLayout(roundedPanel, 1));
        roundedPanel.setBorder(BorderFactory.createEmptyBorder(22, 24, 22, 24));
        JLabel jLabel = new JLabel("欢迎，教师 " + this.username);
        jLabel.setFont(new Font("微软雅黑", 1, 14));
        jLabel.setForeground(C_TEXT);
        jLabel.setAlignmentX(0.0f);
        roundedPanel.add(jLabel);
        roundedPanel.add(Box.createVerticalStrut(8));
        JLabel jLabel2 = new JLabel("<html>点击左侧菜单可查看「高频问题 Top3」「待补充问题」，在「知识库管理」查看并编辑已有解答，或到「补充知识库」录入新词条。<br>学生提问未命中时会自动记入待补充清单；补充入库后，学生再次提问即可立即命中。</html>");
        jLabel2.setFont(F_SMALL);
        jLabel2.setForeground(C_TEXT_SEC);
        jLabel2.setAlignmentX(0.0f);
        roundedPanel.add(jLabel2);
        jPanel.add((Component)roundedPanel, "Center");
        return jPanel;
    }

    private JPanel buildTopPage() {
        return this.buildListPage("高频问题 Top3", C_TEACHER, false);
    }

    private JPanel buildPendingPage() {
        return this.buildListPage("待补充问题", C_ORANGE, true);
    }

    private JPanel buildListPage(String string, Color color, boolean bl) {
        JPanel jPanel = new JPanel(new BorderLayout());
        jPanel.setBackground(C_BG);
        jPanel.setBorder(BorderFactory.createEmptyBorder(16, 18, 18, 18));
        RoundedPanel roundedPanel = new RoundedPanel(16, C_CARD, C_BORDER);
        roundedPanel.setLayout(new BorderLayout());
        JLabel jLabel = new JLabel("  " + string);
        jLabel.setFont(new Font("微软雅黑", 1, 13));
        jLabel.setForeground(color);
        jLabel.setBorder(BorderFactory.createEmptyBorder(14, 10, 10, 16));
        roundedPanel.add((Component)jLabel, "North");
        JPanel jPanel2 = new JPanel();
        jPanel2.setOpaque(false);
        if (bl) {
            this.pendingTarget = jPanel2;
        } else {
            this.topTarget = jPanel2;
        }
        JScrollPane jScrollPane = new JScrollPane(jPanel2);
        jScrollPane.setBorder(null);
        jScrollPane.setOpaque(false);
        jScrollPane.getViewport().setOpaque(false);
        jScrollPane.getVerticalScrollBar().setUnitIncrement(16);
        roundedPanel.add((Component)jScrollPane, "Center");
        jPanel.add((Component)roundedPanel, "Center");
        return jPanel;
    }

    /* ---------- 教师端页：知识库管理（查看全部词条与解答，支持编辑） ---------- */
    private JPanel buildKbManagePage() {
        JPanel page = new JPanel(new BorderLayout());
        page.setBackground(C_BG);
        page.setBorder(BorderFactory.createEmptyBorder(16, 18, 18, 18));

        RoundedPanel card = new RoundedPanel(16, C_CARD, C_BORDER);
        card.setLayout(new BorderLayout());

        JPanel head = new JPanel();
        head.setOpaque(false);
        head.setLayout(new BoxLayout(head, BoxLayout.Y_AXIS));
        head.setBorder(BorderFactory.createEmptyBorder(16, 22, 8, 22));

        JLabel title = new JLabel("知识库管理");
        title.setFont(new Font("微软雅黑", Font.BOLD, 14));
        title.setForeground(C_TEACHER);
        title.setAlignmentX(0f);
        head.add(title);
        head.add(Box.createVerticalStrut(4));

        teacherKbCount = new JLabel("查看全部已收录词条与完整解答；需要更换解答时点击「编辑」。");
        teacherKbCount.setFont(F_SMALL);
        teacherKbCount.setForeground(C_TEXT_HINT);
        teacherKbCount.setAlignmentX(0f);
        head.add(teacherKbCount);
        card.add(head, BorderLayout.NORTH);

        teacherKbTarget = new JPanel();
        teacherKbTarget.setLayout(new BoxLayout(teacherKbTarget, BoxLayout.Y_AXIS));
        teacherKbTarget.setOpaque(false);
        JScrollPane sp = new JScrollPane(teacherKbTarget);
        sp.setBorder(BorderFactory.createEmptyBorder(8, 22, 16, 22));
        sp.getViewport().setOpaque(false);
        sp.setOpaque(false);
        sp.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.getVerticalScrollBar().setUnitIncrement(16);
        card.add(sp, BorderLayout.CENTER);

        page.add(card, BorderLayout.CENTER);
        return page;
    }

    private void loadKbManage() {
        if (teacherKbTarget == null) {
            return;
        }
        teacherKbTarget.removeAll();
        teacherKbTarget.add(emptyHint("加载中…"));
        teacherKbTarget.revalidate();
        teacherKbTarget.repaint();
        asyncRequest("KBLIST|", resp -> fillKbManage(resp));
    }

    private void fillKbManage(String resp) {
        if (teacherKbTarget == null) {
            return;
        }
        SwingUtilities.invokeLater(() -> {
            teacherKbTarget.removeAll();
            if (resp != null && resp.startsWith("OK|")) {
                String v = resp.substring(3).trim();
                if (v.isEmpty() || v.startsWith("暂无")) {
                    teacherKbTarget.add(emptyHint("知识库暂无词条，请到「补充知识库」添加"));
                    if (teacherKbCount != null) {
                        teacherKbCount.setText("共 0 条词条");
                    }
                } else {
                    int idx = 0;
                    for (String item : v.split(";;")) {
                        String[] p = item.split("@@", -1);
                        String kw = p[0].trim();
                        if (kw.isEmpty()) {
                            continue;
                        }
                        idx++;
                        teacherKbTarget.add(kbEditRow(idx, kw,
                                p.length > 1 ? p[1].trim() : "",
                                p.length > 2 ? p[2].trim() : ""));
                        teacherKbTarget.add(Box.createVerticalStrut(10));
                    }
                    if (teacherKbCount != null) {
                        teacherKbCount.setText("共 " + idx + " 条词条 · 点击「编辑」可查看并更换该词条的解答与延伸建议");
                    }
                }
            } else {
                teacherKbTarget.add(emptyHint("服务端：" + (resp == null ? "无响应" : resp)));
            }
            teacherKbTarget.revalidate();
            teacherKbTarget.repaint();
        });
    }

    private JPanel kbEditRow(int no, String keyword, String answer, String advice) {
        RoundedPanel row = new RoundedPanel(14, Color.WHITE, C_BORDER);
        row.setLayout(new BorderLayout());
        row.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        row.setAlignmentX(0f);

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        left.setOpaque(false);
        left.add(badge(String.format("%02d", no), C_TEACHER_LIGHT, C_TEACHER, 24));
        JLabel kw = new JLabel(keyword);
        kw.setFont(new Font("微软雅黑", Font.BOLD, 13));
        kw.setForeground(C_TEXT);
        left.add(kw);
        top.add(left, BorderLayout.WEST);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        right.setOpaque(false);
        JButton edit = roundBtn("编辑", C_TEACHER_LIGHT, C_TEACHER);
        edit.setPreferredSize(new Dimension(64, 26));
        edit.addActionListener(e -> editKbEntry(keyword, answer, advice));
        right.add(edit);
        top.add(right, BorderLayout.EAST);
        row.add(top, BorderLayout.NORTH);

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBorder(BorderFactory.createEmptyBorder(8, 32, 0, 2));
        JPanel segAns = segment("解答", answer, C_GREEN, C_STUDENT, 480);
        segAns.setAlignmentX(0f);
        body.add(segAns);
        if (advice != null && !advice.isEmpty()) {
            body.add(Box.createVerticalStrut(8));
            JPanel segAdv = segment("延伸建议", advice, C_ORANGE, new Color(0x85, 0x4F, 0x0B), 480);
            segAdv.setAlignmentX(0f);
            body.add(segAdv);
        }
        row.add(body, BorderLayout.CENTER);

        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height));
        return row;
    }

    private void editKbEntry(String keyword, String answer, String advice) {
        resetAddForm();
        editingKeyword = keyword;
        if (addTitle != null) {
            addTitle.setText("编辑知识库词条");
        }
        if (addHint != null) {
            addHint.setText("正在编辑「" + keyword + "」，修改后点击「保存修改」将覆盖原解答；关键词不可更改。");
        }
        addKw.setText(keyword);
        addKw.setEditable(false);
        this.setFieldFill(addKw, C_FIELD_DISABLED);
        addKw.setForeground(C_TEXT_SEC);
        addAns.setText(answer == null ? "" : answer);
        addAns.setCaretPosition(0);
        addAdv.setText(advice == null ? "" : advice);
        addAdv.setCaretPosition(0);
        if (addBtn != null) {
            addBtn.setText("保存修改");
        }
        if (!teacherNavBtns.isEmpty()) {
            selectTeacherTab("add", teacherNavBtns.get(teacherNavBtns.size() - 1));
        }
    }

    private void resetAddForm() {
        editingKeyword = null;
        if (addTitle != null) {
            addTitle.setText("补充知识库");
        }
        if (addHint != null) {
            addHint.setText("入库后学生再次提问即可立即命中；同关键词会自动更新。");
        }
        addKw.setEditable(true);
        addKw.setBackground(Color.WHITE);
        addKw.setText("");
        addAns.setText("");
        addAdv.setText("");
        if (addBtn != null) {
            addBtn.setText("入库");
        }
        addStatus.setText(" ");
    }

    private JPanel buildAddPage() {
        JPanel page = new JPanel(new BorderLayout());
        page.setBackground(C_BG);
        page.setBorder(BorderFactory.createEmptyBorder(16, 18, 18, 18));

        RoundedPanel card = new RoundedPanel(16, C_CARD, C_BORDER);
        card.setLayout(new BorderLayout());

        JPanel head = new JPanel();
        head.setOpaque(false);
        head.setLayout(new BoxLayout(head, BoxLayout.Y_AXIS));
        head.setBorder(BorderFactory.createEmptyBorder(16, 24, 6, 24));

        addTitle = new JLabel("补充知识库");
        addTitle.setFont(new Font("微软雅黑", Font.BOLD, 14));
        addTitle.setForeground(C_TEACHER);
        addTitle.setAlignmentX(0f);
        head.add(addTitle);
        head.add(Box.createVerticalStrut(4));

        addHint = new JLabel("入库后学生再次提问即可立即命中；同关键词会自动更新。");
        addHint.setFont(F_SMALL);
        addHint.setForeground(C_TEXT_HINT);
        addHint.setAlignmentX(0f);
        head.add(addHint);
        card.add(head, BorderLayout.NORTH);

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBorder(BorderFactory.createEmptyBorder(14, 24, 20, 24));

        body.add(formField("关键词", addKw));
        body.add(Box.createVerticalStrut(12));
        body.add(formAreaField("解答", addAns, 120));
        body.add(Box.createVerticalStrut(12));
        body.add(formAreaField("延伸建议", addAdv, 68));
        body.add(Box.createVerticalStrut(20));

        JPanel actions = new JPanel();
        actions.setOpaque(false);
        actions.setLayout(new BoxLayout(actions, BoxLayout.X_AXIS));
        actions.setAlignmentX(0f);
        actions.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));

        addBtn = roundBtn("入库", C_TEACHER, Color.WHITE);
        addBtn.setPreferredSize(new Dimension(140, 36));
        addBtn.setMaximumSize(new Dimension(140, 36));
        addBtn.setAlignmentY(0.5f);
        addBtn.addActionListener(e -> onAdd());
        actions.add(Box.createHorizontalGlue());
        actions.add(addBtn);
        actions.add(Box.createHorizontalGlue());

        body.add(actions);
        body.add(Box.createVerticalStrut(10));

        addStatus.setFont(F_SMALL);
        addStatus.setForeground(C_TEXT_HINT);
        addStatus.setHorizontalAlignment(SwingConstants.CENTER);
        addStatus.setAlignmentX(0f);
        addStatus.setMaximumSize(new Dimension(Integer.MAX_VALUE, 18));
        body.add(addStatus);

        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.add(body, BorderLayout.CENTER);
        card.add(wrap, BorderLayout.CENTER);

        page.add(card, BorderLayout.CENTER);
        return page;
    }

    private JPanel pageHeader(String string, String string2, String string3, Color color, Color color2) {
        JPanel jPanel = new JPanel(new BorderLayout());
        jPanel.setBackground(C_CARD);
        jPanel.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, C_BORDER), BorderFactory.createEmptyBorder(10, 18, 10, 18)));
        JPanel jPanel2 = new JPanel(new FlowLayout(0, 10, 0));
        jPanel2.setOpaque(false);
        jPanel2.add(this.badge("ACK", color, Color.WHITE, 32));
        JPanel jPanel3 = new JPanel();
        jPanel3.setOpaque(false);
        jPanel3.setLayout(new BoxLayout(jPanel3, 1));
        JLabel jLabel = new JLabel(string);
        jLabel.setFont(new Font("微软雅黑", 1, 14));
        jLabel.setForeground(C_TEXT);
        JLabel jLabel2 = new JLabel(string2);
        jLabel2.setFont(F_SMALL);
        jLabel2.setForeground(C_TEXT_HINT);
        jPanel3.add(jLabel);
        jPanel3.add(jLabel2);
        jPanel2.add(jPanel3);
        jPanel.add((Component)jPanel2, "West");
        JPanel jPanel4 = new JPanel(new FlowLayout(2, 10, 0));
        jPanel4.setOpaque(false);
        if (C_TEACHER.equals(color)) {
            this.teacherStatus.setFont(F_SMALL);
            this.teacherStatus.setForeground(C_TEXT_SEC);
            jPanel4.add(this.teacherStatus);
            JButton jButton = this.roundBtn("刷新数据", C_TEACHER, Color.WHITE);
            jButton.setPreferredSize(new Dimension(84, 30));
            jButton.addActionListener(actionEvent -> this.loadTeacherData());
            jPanel4.add(jButton);
        } else {
            JLabel jLabel3 = new JLabel("●");
            jLabel3.setFont(F_BODY);
            jLabel3.setForeground(C_GREEN);
            jPanel4.add(jLabel3);
            JLabel jLabel4 = new JLabel("已连接 · 9213");
            jLabel4.setFont(F_SMALL);
            jLabel4.setForeground(C_TEXT_SEC);
            jPanel4.add(jLabel4);
        }
        jPanel4.add(this.roleBadge(string3, color2, color));
        jPanel.add((Component)jPanel4, "East");
        return jPanel;
    }

    private void onConnect(ActionEvent actionEvent) {
        int n;
        String string = this.hostField.getText().trim();
        try {
            n = Integer.parseInt(this.portField.getText().trim());
        }
        catch (NumberFormatException numberFormatException) {
            this.appendError("端口必须是数字");
            return;
        }
        int n2 = n;
        this.setLoginInputsEnabled(false);
        this.connectBtn.setEnabled(false);
        this.append("正在连接 " + string + ":" + n2 + " …");
        this.runBackground(() -> {
            try {
                String string2;
                this.socket = new Socket(string, n2);
                this.in = new BufferedReader(new InputStreamReader(this.socket.getInputStream(), StandardCharsets.UTF_8));
                this.out = new PrintWriter(new OutputStreamWriter(this.socket.getOutputStream(), StandardCharsets.UTF_8), true);
                String string3 = string2 = this.in.readLine();
                SwingUtilities.invokeLater(() -> {
                    if (string3 != null && (string3.startsWith("AIBAN|") || string3.startsWith("ACK|"))) {
                        this.append("连接成功，请登录。");
                    } else {
                        this.append("警告：服务端标识行异常，请确认服务端程序。");
                    }
                    this.connectBtn.setEnabled(false);
                    this.setLoginInputsEnabled(true);
                });
            }
            catch (IOException iOException) {
                String string4 = iOException.getMessage();
                SwingUtilities.invokeLater(() -> {
                    this.append("连接失败：" + string4);
                    this.connectBtn.setEnabled(true);
                    this.setLoginInputsEnabled(true);
                });
            }
        });
    }

    private void onLogin(ActionEvent actionEvent) {
        String string = this.roleBox.getRole();
        String string2 = this.userField.getText().trim();
        String string4 = new String(this.passField.getPassword());
        if (string2.isEmpty() || string4.isEmpty()) {
            this.appendError("用户名和密码不能为空");
            return;
        }
        String string5 = "LOGIN|" + string + "|" + ClientGUI.safe(string2) + "|" + ClientGUI.safe(string4);
        this.asyncRequest(string5, string3 -> {
            if (string3 != null && string3.startsWith("OK|")) {
                this.role = string;
                this.username = string2;
                SwingUtilities.invokeLater(this::enterMainView);
            } else {
                ++this.loginTries;
                if (string3 != null && string3.startsWith("ERR|登录失败次数") || this.loginTries >= 3) {
                    this.append("登录失败已达上限，请重新连接。");
                    this.setLoginInputsEnabled(true);
                    this.connectBtn.setEnabled(true);
                } else {
                    this.append("登录失败：" + (string3 == null ? "无响应" : string3));
                }
            }
        });
    }

    private void enterMainView() {
        this.getContentPane().removeAll();
        if ("teacher".equals(this.role)) {
            this.getContentPane().add((Component)this.buildTeacherPanel(), "Center");
            this.getContentPane().revalidate();
            this.getContentPane().repaint();
            this.loadTeacherData();
        } else {
            this.getContentPane().add((Component)this.buildStudentPanel(), "Center");
            this.getContentPane().revalidate();
            this.getContentPane().repaint();
        }
    }

    private void onAsk() {
        String string = this.askInput.getText().trim();
        if (string.isEmpty()) {
            return;
        }
        this.askInput.setText("");
        this.addUserBubble(string);
        this.asyncRequest("ASK|" + ClientGUI.safe(string), string2 -> SwingUtilities.invokeLater(() -> {
            if (string2 != null && string2.startsWith("OK|")) {
                String[] stringArray = string2.split("\\|", -1);
                this.addAiCard(stringArray.length > 1 ? stringArray[1] : "", stringArray.length > 2 ? stringArray[2] : "", stringArray.length > 3 ? stringArray[3] : "");
            } else if (string2 != null && string2.startsWith("MISS|")) {
                this.addSystemBubble("「" + string + "」暂未收录，已记录，等待教师补充。");
            } else {
                this.addSystemBubble("服务端：" + (string2 == null ? "无响应" : string2));
            }
        }));
    }

    private void onFeedbackSubmit() {
        String string = this.fbInput.getText().trim();
        if (string.isEmpty()) {
            this.setFbStatus("请输入学习难点关键词", true);
            return;
        }
        this.setFbStatus("提交中…", false);
        this.asyncRequest("FEEDBACK|" + ClientGUI.safe(string), string2 -> SwingUtilities.invokeLater(() -> {
            if (string2 != null && string2.startsWith("OK|")) {
                this.fbInput.setText("");
                this.setFbStatus("已提交「" + string + "」，等待教师补充进知识库", false);
            } else {
                this.setFbStatus("提交失败：" + (string2 == null ? "无响应" : string2), true);
            }
        }));
    }

    private void loadTeacherData() {
        if (this.teacherStatus != null) {
            this.teacherStatus.setText("加载中…");
        }
        this.asyncRequest("TOPLIST|", respTop -> {
            this.fillStat(this.statTop, respTop);
            this.fillRank(this.topTarget, respTop, C_TEACHER);
            this.asyncRequest("PENDINGLIST|", respPending -> {
                this.fillStat(this.statPending, respPending);
                this.fillPending(this.pendingTarget, respPending, C_ORANGE);
                this.asyncRequest("KBLIST|", respKb -> {
                    this.fillKbManage(respKb);
                    SwingUtilities.invokeLater(() -> {
                        this.statKb.setText(String.valueOf(this.countKb(respKb)));
                        if (this.teacherStatus != null) {
                            this.teacherStatus.setText("数据已更新");
                        }
                    });
                });
            });
        });
    }

    private void onAdd() {
        final boolean wasEdit = this.editingKeyword != null;
        final String kw = this.addKw.getText().trim();
        String ans = this.addAns.getText().trim();
        String adv = this.addAdv.getText().trim();
        if (kw.isEmpty() || ans.isEmpty()) {
            this.addStatus.setText("关键词和解答不能为空");
            this.addStatus.setForeground(new Color(192, 57, 43));
            return;
        }
        this.addStatus.setText(wasEdit ? "保存中…" : "提交中…");
        this.addStatus.setForeground(C_TEXT_HINT);
        this.asyncRequest("ADD|" + ClientGUI.safe(kw) + "|" + ClientGUI.safe(ans) + "|" + ClientGUI.safe(adv), resp -> SwingUtilities.invokeLater(() -> {
            if (resp != null && resp.startsWith("OK|")) {
                this.resetAddForm();
                this.addStatus.setText(wasEdit
                        ? "已更新「" + kw + "」的解答，学生再次提问将返回新内容"
                        : "已入库：「" + kw + "」，学生提问即可命中");
                this.addStatus.setForeground(C_TEACHER);
            } else {
                this.addStatus.setText((wasEdit ? "保存失败：" : "入库失败：") + (resp == null ? "无响应" : resp));
                this.addStatus.setForeground(new Color(192, 57, 43));
            }
            this.loadTeacherData();
        }));
    }

    private void onQuit() {
        if (this.out != null) {
            this.out.println("QUIT|");
        }
        this.closeAll();
        this.dispose();
    }

    private void asyncRequest(final String msg, final Consumer<String> handler) {
        if (this.out == null || this.in == null) {
            return;
        }
        this.runBackground(() -> {
            String resp = null;
            try {
                synchronized (this.ioLock) {
                    this.out.println(msg);
                    resp = this.in.readLine();
                }
            } catch (IOException ex) {
                resp = "ERR|网络异常：" + ex.getMessage();
            }
            final String r = resp;
            SwingUtilities.invokeLater(() -> handler.accept(r));
        });
    }

    private void runBackground(Runnable runnable) {
        Thread thread = new Thread(runnable);
        thread.setDaemon(true);
        thread.start();
    }

    private void addWelcome() {
        JPanel jPanel = new JPanel();
        jPanel.setLayout(new BoxLayout(jPanel, 1));
        jPanel.setOpaque(false);
        jPanel.setAlignmentX(0.5f);
        jPanel.setBorder(BorderFactory.createEmptyBorder(56, 0, 24, 0));
        JPanel jPanel2 = new JPanel(new FlowLayout(1, 0, 0));
        jPanel2.setOpaque(false);
        jPanel2.setAlignmentX(0.5f);
        jPanel2.add(this.badge("ACK", C_STUDENT, Color.WHITE, 54));
        JLabel jLabel = new JLabel("今天想了解哪个知识点？");
        jLabel.setFont(new Font("微软雅黑", 1, 18));
        jLabel.setForeground(C_TEXT);
        jLabel.setAlignmentX(0.5f);
        JLabel jLabel2 = new JLabel("输入关键词，我会从课程知识库为你解答");
        jLabel2.setFont(F_SMALL);
        jLabel2.setForeground(C_TEXT_HINT);
        jLabel2.setAlignmentX(0.5f);
        JPanel jPanel3 = new JPanel(new FlowLayout(1, 10, 0));
        jPanel3.setOpaque(false);
        jPanel3.setAlignmentX(0.5f);
        for (String string : new String[]{"三次握手", "UDP", "OSI"}) {
            JButton jButton = this.quickCard(string);
            jButton.addActionListener(actionEvent -> {
                this.askInput.setText(string);
                this.onAsk();
            });
            jPanel3.add(jButton);
        }
        jPanel.add(jPanel2);
        jPanel.add(Box.createVerticalStrut(14));
        jPanel.add(jLabel);
        jPanel.add(Box.createVerticalStrut(6));
        jPanel.add(jLabel2);
        jPanel.add(Box.createVerticalStrut(20));
        jPanel.add(jPanel3);
        this.chatArea.add(jPanel);
    }

    private JButton quickCard(String string) {
        JButton jButton = new JButton(string) {
            @Override
            protected void paintComponent(Graphics graphics) {
                boolean hover = Boolean.TRUE.equals(getClientProperty("hover"));
                Graphics2D graphics2D = (Graphics2D) graphics.create();
                graphics2D.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                graphics2D.setColor(hover ? C_STUDENT_LIGHT : C_CARD);
                graphics2D.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
                graphics2D.setColor(hover ? C_STUDENT : C_BORDER);
                graphics2D.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
                graphics2D.dispose();
                super.paintComponent(graphics);
            }
        };
        jButton.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                jButton.putClientProperty("hover", Boolean.TRUE);
                jButton.repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                jButton.putClientProperty("hover", Boolean.FALSE);
                jButton.repaint();
            }
        });
        jButton.setFont(F_BODY);
        jButton.setForeground(C_STUDENT);
        jButton.setContentAreaFilled(false);
        jButton.setFocusPainted(false);
        jButton.setBorderPainted(false);
        jButton.setOpaque(false);
        jButton.setCursor(new Cursor(12));
        jButton.setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
        jButton.setPreferredSize(new Dimension(118, 36));
        return jButton;
    }

    private void addUserBubble(String string) {
        RowPanel rowPanel = new RowPanel(new FlowLayout(2, 0, 0));
        RoundedPanel roundedPanel = new RoundedPanel(18, C_STUDENT, null);
        roundedPanel.setLayout(new BorderLayout());
        roundedPanel.setBorder(BorderFactory.createEmptyBorder(9, 14, 9, 14));
        roundedPanel.add((Component)this.wrapText(string, Color.WHITE, F_BODY, 400), "Center");
        rowPanel.add(roundedPanel);
        this.chatArea.add(rowPanel);
        this.chatArea.add(Box.createVerticalStrut(12));
        this.scrollChatBottom();
    }

    private void addSystemBubble(String string) {
        RowPanel rowPanel = new RowPanel(new FlowLayout(0, 0, 0));
        RoundedPanel roundedPanel = new RoundedPanel(14, new Color(255, 247, 230), new Color(240, 221, 176));
        roundedPanel.setLayout(new BorderLayout());
        roundedPanel.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        roundedPanel.add((Component)this.wrapText(string, new Color(133, 79, 11), F_SMALL, 400), "Center");
        rowPanel.add(roundedPanel);
        this.chatArea.add(rowPanel);
        this.chatArea.add(Box.createVerticalStrut(12));
        this.scrollChatBottom();
    }

    private void addAiCard(String string, String string2, String string3) {
        RowPanel rowPanel = new RowPanel(new BorderLayout(9, 0));
        JPanel jPanel = new JPanel(new FlowLayout(0, 0, 0));
        jPanel.setOpaque(false);
        jPanel.add(this.badge("AI", C_STUDENT_LIGHT, C_STUDENT, 26));
        rowPanel.add((Component)jPanel, "West");
        JPanel jPanel2 = new JPanel();
        jPanel2.setLayout(new BoxLayout(jPanel2, 1));
        jPanel2.setOpaque(false);
        JLabel jLabel = new JLabel("应答 ACK");
        jLabel.setFont(F_SMALL);
        jLabel.setForeground(C_TEXT_SEC);
        jLabel.setAlignmentX(0.0f);
        jPanel2.add(jLabel);
        jPanel2.add(Box.createVerticalStrut(5));
        RoundedPanel roundedPanel = new RoundedPanel(16, C_CARD, C_BORDER);
        roundedPanel.setLayout(new BoxLayout(roundedPanel, 1));
        roundedPanel.setBorder(BorderFactory.createEmptyBorder(13, 15, 13, 15));
        roundedPanel.setAlignmentX(0.0f);
        roundedPanel.add(this.segment("问题 / 知识点", string, new Color(55, 138, 221), new Color(24, 95, 165)));
        roundedPanel.add(Box.createVerticalStrut(8));
        roundedPanel.add(this.segment("解答", string2, C_GREEN, C_STUDENT));
        roundedPanel.add(Box.createVerticalStrut(8));
        roundedPanel.add(this.segment("延伸建议", string3, C_ORANGE, new Color(133, 79, 11)));
        Dimension dimension = roundedPanel.getPreferredSize();
        roundedPanel.setMaximumSize(new Dimension(dimension.width, dimension.height));
        jPanel2.add(roundedPanel);
        JLabel jLabel2 = new JLabel("※ 由课程知识库自动匹配生成，仅供学习参考");
        jLabel2.setFont(new Font("微软雅黑", 0, 10));
        jLabel2.setForeground(C_TEXT_HINT);
        jLabel2.setAlignmentX(0.0f);
        jPanel2.add(Box.createVerticalStrut(6));
        jPanel2.add(jLabel2);
        rowPanel.add((Component)jPanel2, "Center");
        this.chatArea.add(rowPanel);
        this.chatArea.add(Box.createVerticalStrut(16));
        this.scrollChatBottom();
    }

    private JPanel segment(String label, String text, Color bar, Color labelColor) {
        return segment(label, text, bar, labelColor, 440);
    }

    private JPanel segment(String label, String text, Color bar, Color labelColor, int maxPx) {
        JPanel seg = new JPanel(new BorderLayout(8, 0));
        seg.setOpaque(false);
        seg.setAlignmentX(0f);
        JPanel line = new JPanel();
        line.setBackground(bar);
        line.setPreferredSize(new Dimension(2, 0));
        seg.add(line, BorderLayout.WEST);

        JPanel body = new JPanel();
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setOpaque(false);
        JLabel lb = new JLabel(label);
        lb.setFont(new Font("微软雅黑", Font.BOLD, 11));
        lb.setForeground(labelColor);
        lb.setAlignmentX(0f);
        body.add(lb);
        body.add(Box.createVerticalStrut(3));
        body.add(wrapText(text, C_TEXT_SEC, F_BODY, maxPx));
        seg.add(body, BorderLayout.CENTER);
        return seg;
    }

    private void scrollChatBottom() {
        this.chatArea.revalidate();
        this.chatArea.repaint();
        SwingUtilities.invokeLater(() -> this.chatScroll.getVerticalScrollBar().setValue(this.chatScroll.getVerticalScrollBar().getMaximum()));
    }

    private void fillStat(JLabel jLabel, String string) {
        SwingUtilities.invokeLater(() -> {
            if (string != null && string.startsWith("OK|")) {
                String string2 = string.substring(3).trim();
                boolean bl = string2.isEmpty() || string2.startsWith("暂无");
                jLabel.setText(bl ? "0" : String.valueOf(string2.split(",").length));
            } else {
                jLabel.setText("0");
            }
        });
    }

    private void fillRank(JPanel jPanel, String string, Color color) {
        if (jPanel == null) {
            return;
        }
        SwingUtilities.invokeLater(() -> {
            jPanel.removeAll();
            jPanel.setLayout(new BoxLayout(jPanel, 1));
            jPanel.setBorder(BorderFactory.createEmptyBorder(4, 16, 16, 16));
            if (string != null && string.startsWith("OK|")) {
                String string2 = string.substring(3).trim();
                if (string2.isEmpty() || string2.startsWith("暂无")) {
                    jPanel.add(this.emptyHint(string2.isEmpty() ? "暂无数据" : string2));
                } else {
                    int n;
                    String[] stringArray = string2.split(",");
                    int[] nArray = new int[stringArray.length];
                    int n2 = 1;
                    for (n = 0; n < stringArray.length; ++n) {
                        nArray[n] = this.parseCount(stringArray[n]);
                        n2 = Math.max(n2, nArray[n]);
                    }
                    for (n = 0; n < stringArray.length; ++n) {
                        String string3 = stringArray[n].contains(":") ? stringArray[n].substring(0, stringArray[n].lastIndexOf(58)) : stringArray[n];
                        jPanel.add(this.rankRow(n + 1, string3, nArray[n], n2, color));
                        jPanel.add(Box.createVerticalStrut(14));
                    }
                }
            } else {
                jPanel.add(this.emptyHint("服务端：" + (string == null ? "无响应" : string)));
            }
            jPanel.revalidate();
            jPanel.repaint();
        });
    }

    private JPanel rankRow(int n, String string, int n2, int n3, Color color) {
        JPanel jPanel = new JPanel();
        jPanel.setLayout(new BoxLayout(jPanel, 1));
        jPanel.setOpaque(false);
        jPanel.setAlignmentX(0.0f);
        jPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 50));
        JPanel jPanel2 = new JPanel(new BorderLayout());
        jPanel2.setOpaque(false);
        jPanel2.setAlignmentX(0.0f);
        jPanel2.setMaximumSize(new Dimension(Integer.MAX_VALUE, 20));
        JLabel jLabel = new JLabel(n + ".  " + string);
        jLabel.setFont(F_BODY);
        jLabel.setForeground(C_TEXT);
        JLabel jLabel2 = new JLabel(n2 + " 次");
        jLabel2.setFont(F_SMALL);
        jLabel2.setForeground(C_TEXT_SEC);
        jPanel2.add((Component)jLabel, "West");
        jPanel2.add((Component)jLabel2, "East");
        jPanel.add(jPanel2);
        jPanel.add(Box.createVerticalStrut(6));
        BarPanel barPanel = new BarPanel((double)Math.max(1, n2) / (double)n3, color);
        barPanel.setAlignmentX(0.0f);
        barPanel.setPreferredSize(new Dimension(10, 8));
        barPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 8));
        jPanel.add(barPanel);
        return jPanel;
    }

    /** 待补充问题列表：每行带「去补充」按钮，点击后跳到补充页并带入关键词 */
    private void fillPending(JPanel target, String resp, Color color) {
        if (target == null) {
            return;
        }
        SwingUtilities.invokeLater(() -> {
            target.removeAll();
            target.setLayout(new BoxLayout(target, BoxLayout.Y_AXIS));
            target.setBorder(BorderFactory.createEmptyBorder(4, 16, 16, 16));
            if (resp != null && resp.startsWith("OK|")) {
                String v = resp.substring(3).trim();
                if (v.isEmpty() || v.startsWith("暂无")) {
                    target.add(emptyHint("暂无待补充问题"));
                } else {
                    String[] items = v.split(",");
                    int[] cnt = new int[items.length];
                    int max = 1;
                    for (int i = 0; i < items.length; i++) {
                        cnt[i] = parseCount(items[i]);
                        max = Math.max(max, cnt[i]);
                    }
                    for (int i = 0; i < items.length; i++) {
                        String kw = items[i].contains(":")
                                ? items[i].substring(0, items[i].lastIndexOf(':'))
                                : items[i];
                        target.add(pendingRow(i + 1, kw.trim(), cnt[i], max, color));
                        target.add(Box.createVerticalStrut(14));
                    }
                }
            } else {
                target.add(emptyHint("服务端：" + (resp == null ? "无响应" : resp)));
            }
            target.revalidate();
            target.repaint();
        });
    }

    private JPanel pendingRow(int no, String kw, int cnt, int max, Color color) {
        JPanel row = new JPanel();
        row.setLayout(new BoxLayout(row, BoxLayout.Y_AXIS));
        row.setOpaque(false);
        row.setAlignmentX(0f);

        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.setAlignmentX(0f);
        head.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        JLabel name = new JLabel(no + ".  " + kw);
        name.setFont(F_BODY);
        name.setForeground(C_TEXT);
        head.add(name, BorderLayout.WEST);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        right.setOpaque(false);
        JLabel times = new JLabel(cnt + " 次");
        times.setFont(F_SMALL);
        times.setForeground(C_TEXT_SEC);
        right.add(times);
        JButton go = roundBtn("去补充", C_TEACHER, Color.WHITE);
        go.setPreferredSize(new Dimension(72, 24));
        go.addActionListener(e -> startAddFromPending(kw));
        right.add(go);
        head.add(right, BorderLayout.EAST);
        row.add(head);
        row.add(Box.createVerticalStrut(4));

        BarPanel bar = new BarPanel(Math.max(1, cnt) / (double) max, color);
        bar.setAlignmentX(0f);
        bar.setPreferredSize(new Dimension(10, 8));
        bar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 8));
        row.add(bar);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        return row;
    }

    private void startAddFromPending(String keyword) {
        resetAddForm();
        addKw.setText(keyword == null ? "" : keyword);
        addStatus.setText("已带入关键词「" + (keyword == null ? "" : keyword) + "」，请填写解答与延伸建议。");
        addStatus.setForeground(C_TEXT_HINT);
        if (!teacherNavBtns.isEmpty()) {
            selectTeacherTab("add", teacherNavBtns.get(teacherNavBtns.size() - 1));
        }
        SwingUtilities.invokeLater(addAns::requestFocusInWindow);
    }

    private JLabel emptyHint(String string) {
        JLabel jLabel = new JLabel(string, 0);
        jLabel.setFont(F_SMALL);
        jLabel.setForeground(C_TEXT_HINT);
        jLabel.setAlignmentX(0.5f);
        jLabel.setBorder(BorderFactory.createEmptyBorder(30, 0, 0, 0));
        return jLabel;
    }

    private int parseCount(String string) {
        try {
            int n = string.lastIndexOf(58);
            return n >= 0 ? Integer.parseInt(string.substring(n + 1).trim()) : 0;
        }
        catch (Exception exception) {
            return 0;
        }
    }

    private int countKb(String string) {
        if (string == null || !string.startsWith("OK|")) {
            return 0;
        }
        String string2 = string.substring(3).trim();
        return string2.isEmpty() ? 0 : string2.split(";;").length;
    }

    private void setLoginInputsEnabled(boolean bl) {
        this.userField.setEnabled(bl);
        this.passField.setEnabled(bl);
        this.roleBox.setEnabled(bl);
        this.loginBtn.setEnabled(bl);
    }

    private void append(String string) {
        SwingUtilities.invokeLater(() -> {
            this.loginStatus.setForeground(C_TEXT_SEC);
            this.loginStatus.setText(string);
        });
    }

    private void appendError(String string) {
        SwingUtilities.invokeLater(() -> {
            this.loginStatus.setForeground(new Color(192, 57, 43));
            this.loginStatus.setText(string);
        });
    }

    private JLabel label(String string) {
        JLabel jLabel = new JLabel(string);
        jLabel.setFont(F_SMALL);
        jLabel.setForeground(C_TEXT_SEC);
        return jLabel;
    }

    private void styleField(JTextField jTextField, int n) {
        jTextField.setFont(F_BODY);
        jTextField.setOpaque(false);
        jTextField.setForeground(C_TEXT);
        jTextField.setCaretColor(C_TEXT);
        jTextField.setSelectionColor(new Color(202, 224, 247));
        jTextField.setSelectedTextColor(C_TEXT);
        this.setFieldFill(jTextField, Color.WHITE);
        if (n > 0) {
            jTextField.setPreferredSize(new Dimension(n, 30));
        }
    }

    private void setFieldFill(JTextField jTextField, Color color) {
        jTextField.putClientProperty("fieldFill", color);
        jTextField.setBorder(new RoundBorder(10, null, C_FIELD_BORDER));
        jTextField.repaint();
    }

    /** 圆角输入框底色：在文本绘制之前绘制，避免边框填充遮住文字 */
    private static void paintFieldFill(JTextField field, Graphics graphics) {
        Graphics2D g2 = (Graphics2D) graphics.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Color fill = (Color) field.getClientProperty("fieldFill");
        if (fill == null) {
            fill = Color.WHITE;
        }
        if (!field.isEnabled() && Color.WHITE.equals(fill)) {
            fill = C_FIELD_DISABLED;
        }
        g2.setColor(fill);
        g2.fillRoundRect(0, 0, field.getWidth(), field.getHeight(), 10, 10);
        g2.dispose();
    }

    static class RoundTextField
    extends JTextField {
        RoundTextField() {
            super();
        }

        RoundTextField(String text, int columns) {
            super(text, columns);
        }

        RoundTextField(int columns) {
            super(columns);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            ClientGUI.paintFieldFill(this, graphics);
            super.paintComponent(graphics);
        }
    }

    static class RoundPasswordField
    extends JPasswordField {
        RoundPasswordField(int columns) {
            super(columns);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            ClientGUI.paintFieldFill(this, graphics);
            super.paintComponent(graphics);
        }
    }

    private JPanel formField(String name, JTextField field) {
        JPanel p = new JPanel(new BorderLayout(12, 0));
        p.setOpaque(false);
        p.setAlignmentX(0f);
        p.setMaximumSize(new Dimension(72 + 12 + 440, 34));
        JLabel l = new JLabel(name);
        l.setFont(F_SMALL);
        l.setForeground(C_TEXT_SEC);
        l.setPreferredSize(new Dimension(72, 34));
        styleField(field, 0);
        field.setPreferredSize(new Dimension(440, 34));
        p.add(l, BorderLayout.WEST);
        p.add(field, BorderLayout.CENTER);
        return p;
    }

    /** 多行长文本表单项（解答、延伸建议），圆角外框，自动换行并带滚动条 */
    private JPanel formAreaField(String name, JTextArea area, int h) {
        JPanel p = new JPanel(new BorderLayout(12, 0));
        p.setOpaque(false);
        p.setAlignmentX(0f);
        p.setMaximumSize(new Dimension(72 + 12 + 440, h));
        JLabel l = new JLabel(name);
        l.setFont(F_SMALL);
        l.setForeground(C_TEXT_SEC);
        l.setPreferredSize(new Dimension(72, h));
        l.setVerticalAlignment(SwingConstants.TOP);
        l.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));
        area.setFont(F_BODY);
        area.setOpaque(false);
        area.setForeground(C_TEXT);
        area.setCaretColor(C_TEXT);
        area.setSelectionColor(new Color(202, 224, 247));
        area.setSelectedTextColor(C_TEXT);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 8));

        RoundedPanel box = new RoundedPanel(12, Color.WHITE, C_FIELD_BORDER);
        box.setLayout(new BorderLayout());
        box.setBorder(BorderFactory.createEmptyBorder(3, 3, 3, 3));
        JScrollPane sp = new JScrollPane(area);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        sp.setBorder(null);
        sp.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.getVerticalScrollBar().setUnitIncrement(12);
        sp.getVerticalScrollBar().setOpaque(false);
        box.add(sp, BorderLayout.CENTER);
        box.setPreferredSize(new Dimension(440, h));
        p.add(l, BorderLayout.WEST);
        p.add(box, BorderLayout.CENTER);
        return p;
    }

    private JPanel statCard(String string, JLabel jLabel, Color color) {
        RoundedPanel roundedPanel = new RoundedPanel(16, C_CARD, C_BORDER);
        roundedPanel.setLayout(new BoxLayout(roundedPanel, 1));
        roundedPanel.setBorder(BorderFactory.createEmptyBorder(12, 18, 12, 18));
        JLabel jLabel2 = new JLabel(string);
        jLabel2.setFont(F_SMALL);
        jLabel2.setForeground(C_TEXT_SEC);
        jLabel2.setAlignmentX(0.0f);
        jLabel.setFont(new Font("微软雅黑", 1, 24));
        jLabel.setForeground(color);
        jLabel.setAlignmentX(0.0f);
        roundedPanel.add(jLabel2);
        roundedPanel.add(Box.createVerticalStrut(4));
        roundedPanel.add(jLabel);
        return roundedPanel;
    }

    private JLabel roleBadge(String string, Color color, Color color2) {
        JLabel jLabel = new JLabel(string, 0);
        jLabel.setFont(F_SMALL);
        jLabel.setForeground(color2);
        jLabel.setOpaque(true);
        jLabel.setBackground(color);
        jLabel.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
        return jLabel;
    }

    private JLabel badge(String string, final Color color, Color color2, int n) {
        JLabel jLabel = new JLabel(string, 0){

            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D graphics2D = (Graphics2D)graphics.create();
                graphics2D.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                graphics2D.setColor(color);
                graphics2D.fillRoundRect(0, 0, this.getWidth(), this.getHeight(), 9, 9);
                graphics2D.dispose();
                super.paintComponent(graphics);
            }
        };
        jLabel.setOpaque(false);
        jLabel.setForeground(color2);
        jLabel.setFont(new Font("微软雅黑", 1, n >= 48 ? 20 : (n >= 30 ? 12 : 10)));
        jLabel.setPreferredSize(new Dimension(n, n));
        jLabel.setMaximumSize(new Dimension(n, n));
        jLabel.setMinimumSize(new Dimension(n, n));
        return jLabel;
    }

    private JButton roundBtn(String string, final Color color, Color color2) {
        JButton jButton = new JButton(string){

            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D graphics2D = (Graphics2D)graphics.create();
                graphics2D.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                graphics2D.setColor(this.isEnabled() ? color : new Color(190, 200, 214));
                graphics2D.fillRoundRect(0, 0, this.getWidth(), this.getHeight(), 12, 12);
                graphics2D.setColor(new Color(255, 255, 255, 40));
                graphics2D.drawRoundRect(1, 1, this.getWidth() - 3, this.getHeight() - 3, 12, 12);
                graphics2D.dispose();
                super.paintComponent(graphics);
            }
        };
        jButton.setContentAreaFilled(false);
        jButton.setFocusPainted(false);
        jButton.setBorderPainted(false);
        jButton.setOpaque(false);
        jButton.setForeground(color2);
        jButton.setFont(F_SMALL);
        jButton.setCursor(new Cursor(12));
        return jButton;
    }

    private JButton sideButton(String string, final Color color, final Color color2) {
        JButton jButton = new JButton(string) {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D graphics2D = (Graphics2D) graphics.create();
                graphics2D.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                if (Boolean.TRUE.equals(getClientProperty("active"))) {
                    graphics2D.setColor(color2);
                    graphics2D.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                    graphics2D.setColor(color);
                    graphics2D.fillRoundRect(3, 9, 3, getHeight() - 18, 3, 3);
                } else if (Boolean.TRUE.equals(getClientProperty("hover"))) {
                    graphics2D.setColor(new Color(231, 238, 248));
                    graphics2D.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                }
                graphics2D.dispose();
                super.paintComponent(graphics);
            }
        };
        jButton.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                jButton.putClientProperty("hover", Boolean.TRUE);
                jButton.repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                jButton.putClientProperty("hover", Boolean.FALSE);
                jButton.repaint();
            }
        });
        jButton.putClientProperty("active", false);
        jButton.setHorizontalAlignment(2);
        jButton.setFont(new Font("微软雅黑", 0, 12));
        jButton.setForeground(C_TEXT_SEC);
        jButton.setContentAreaFilled(false);
        jButton.setFocusPainted(false);
        jButton.setBorderPainted(false);
        jButton.setOpaque(false);
        jButton.setCursor(new Cursor(12));
        jButton.setBorder(BorderFactory.createEmptyBorder(9, 12, 9, 12));
        jButton.setAlignmentX(0.0f);
        jButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        return jButton;
    }

    private JTextArea textArea(String string, Color color, Color color2, Font font) {
        JTextArea jTextArea = new JTextArea(string == null ? "" : string);
        jTextArea.setEditable(false);
        jTextArea.setLineWrap(true);
        jTextArea.setWrapStyleWord(true);
        jTextArea.setBackground(color);
        jTextArea.setForeground(color2);
        jTextArea.setFont(font);
        jTextArea.setBorder(null);
        return jTextArea;
    }

    private JTextArea textArea(String string, Color color, Font font) {
        JTextArea jTextArea = new JTextArea(string == null ? "" : string);
        jTextArea.setEditable(false);
        jTextArea.setLineWrap(true);
        jTextArea.setWrapStyleWord(true);
        jTextArea.setOpaque(false);
        jTextArea.setForeground(color);
        jTextArea.setFont(font);
        jTextArea.setBorder(null);
        return jTextArea;
    }

    private WrapText wrapText(String string, Color color, Font font, int n) {
        return new WrapText(string, color, font, n);
    }

    private void closeAll() {
        try {
            if (this.socket != null && !this.socket.isClosed()) {
                this.socket.close();
            }
        }
        catch (IOException iOException) {
            // empty catch block
        }
    }

    private static String safe(String string) {
        return string == null ? "" : string.replace('|', '\uff5c').replace('\r', ' ').replace('\n', ' ').trim();
    }

    public static void main(String[] stringArray) {
        SwingUtilities.invokeLater(() -> new ClientGUI().setVisible(true));
    }

    /** 细圆角滚动条，替换默认的方形灰色滚动条 */
    public static class SlimScrollBarUI
    extends BasicScrollBarUI {
        private JButton emptyButton() {
            JButton button = new JButton();
            Dimension zero = new Dimension(0, 0);
            button.setPreferredSize(zero);
            button.setMinimumSize(zero);
            button.setMaximumSize(zero);
            button.setFocusable(false);
            return button;
        }

        @Override
        protected JButton createDecreaseButton(int orientation) {
            return this.emptyButton();
        }

        @Override
        protected JButton createIncreaseButton(int orientation) {
            return this.emptyButton();
        }

        @Override
        protected void paintTrack(Graphics graphics, JComponent component, Rectangle bounds) {
            // 轨道保持透明，不画灰底
        }

        @Override
        protected void paintThumb(Graphics graphics, JComponent component, Rectangle bounds) {
            if (bounds.isEmpty() || this.scrollbar == null) {
                return;
            }
            Graphics2D g2 = (Graphics2D) graphics.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(this.isThumbRollover() ? new Color(148, 168, 196) : new Color(183, 197, 216));
            if (this.scrollbar.getOrientation() == JScrollBar.VERTICAL) {
                int w = 6;
                int x = bounds.x + Math.max(0, (bounds.width - w) / 2);
                int y = bounds.y + 3;
                int h = Math.max(20, bounds.height - 6);
                g2.fillRoundRect(x, y, w, h, w, w);
            } else {
                int h = 6;
                int y = bounds.y + Math.max(0, (bounds.height - h) / 2);
                int x = bounds.x + 3;
                int w = Math.max(20, bounds.width - 6);
                g2.fillRoundRect(x, y, w, h, h, h);
            }
            g2.dispose();
        }

        @Override
        public Dimension getPreferredSize(JComponent component) {
            return new Dimension(10, 10);
        }
    }

    private static class JComboBoxRole
    extends JComboBox<String> {
        JComboBoxRole() {
            super(new String[]{"student（学生）", "teacher（教师）"});
            this.setUI(new BasicComboBoxUI() {
                @Override
                protected JButton createArrowButton() {
                    JButton arrow = new JButton() {
                        @Override
                        protected void paintComponent(Graphics graphics) {
                            Graphics2D g2 = (Graphics2D) graphics.create();
                            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                            g2.setColor(C_TEXT_SEC);
                            g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                            int cx = this.getWidth() / 2;
                            int cy = this.getHeight() / 2;
                            g2.drawLine(cx - 4, cy - 2, cx, cy + 2);
                            g2.drawLine(cx, cy + 2, cx + 4, cy - 2);
                            g2.dispose();
                        }
                    };
                    arrow.setBorder(null);
                    arrow.setContentAreaFilled(false);
                    arrow.setFocusable(false);
                    arrow.setOpaque(false);
                    return arrow;
                }
            });
            this.setOpaque(false);
            this.setForeground(C_TEXT);
            this.setFont(F_BODY);
            this.setBorder(BorderFactory.createEmptyBorder(4, 12, 4, 8));
            this.setPreferredSize(new Dimension(0, 36));
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D graphics2D = (Graphics2D) graphics.create();
            graphics2D.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = this.getWidth();
            int h = this.getHeight();
            graphics2D.setColor(Color.WHITE);
            graphics2D.fillRoundRect(0, 0, w, h, 10, 10);
            graphics2D.setColor(C_FIELD_BORDER);
            graphics2D.drawRoundRect(0, 0, w - 1, h - 1, 10, 10);
            graphics2D.dispose();
            super.paintComponent(graphics);
        }

        String getRole() {
            return this.getSelectedIndex() == 1 ? "teacher" : "student";
        }
    }

    static class RoundedPanel
    extends JPanel {
        private final int radius;
        private final Color bg;
        private final Color border;

        RoundedPanel(int n, Color color, Color color2) {
            this.radius = n;
            this.bg = color;
            this.border = color2;
            this.setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D graphics2D = (Graphics2D)graphics.create();
            graphics2D.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = this.getWidth();
            int h = this.getHeight();
            int r = Math.min(this.radius, Math.min(w, h));
            int shadow = this.border != null && h > 8 ? 3 : 0;
            if (shadow > 0) {
                graphics2D.setColor(new Color(31, 50, 81, 16));
                graphics2D.fillRoundRect(2, 3, w - 4, h - 4, r, r);
                graphics2D.setColor(new Color(31, 50, 81, 8));
                graphics2D.fillRoundRect(1, 1, w - 2, h - 2, r, r);
            }
            graphics2D.setColor(this.bg);
            graphics2D.fillRoundRect(0, 0, w, h - shadow, r, r);
            if (this.border != null) {
                graphics2D.setColor(this.border);
                graphics2D.drawRoundRect(0, 0, w - 1, h - 1 - shadow, r, r);
            }
            graphics2D.dispose();
            super.paintComponent(graphics);
        }
    }

    /** 圆角输入框边框：同时负责圆角底色与描边，避免方形输入框 */
    static class RoundBorder
    implements Border {
        private final int radius;
        private final Color fill;
        private final Color line;

        RoundBorder(int radius, Color fill, Color line) {
            this.radius = radius;
            this.fill = fill;
            this.line = line;
        }

        @Override
        public Insets getBorderInsets(Component component) {
            return new Insets(5, 11, 5, 11);
        }

        @Override
        public boolean isBorderOpaque() {
            return false;
        }

        @Override
        public void paintBorder(Component component, Graphics graphics, int x, int y, int w, int h) {
            Graphics2D graphics2D = (Graphics2D)graphics.create();
            graphics2D.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int r = Math.min(this.radius, Math.min(w, h));
            if (this.fill != null) {
                graphics2D.setColor(this.fill);
                graphics2D.fillRoundRect(x, y, w, h, r, r);
            }
            if (this.line != null) {
                graphics2D.setColor(this.line);
                graphics2D.drawRoundRect(x, y, w - 1, h - 1, r, r);
            }
            graphics2D.dispose();
        }
    }

    static class WrapText
    extends JComponent {
        private static final String NO_LINE_START = "，。、；：！？）》】」』”’,.;:!?)";
        private final String text;
        private final int maxWidth;
        private List<String> lines;
        private int lineHeight;

        WrapText(String string, Color color, Font font, int n) {
            this.text = string == null ? "" : string;
            this.maxWidth = Math.max(40, n);
            this.setFont(font);
            this.setForeground(color);
            this.setOpaque(false);
            this.setAlignmentX(0.0f);
        }

        private void wrap() {
            if (this.lines != null) {
                return;
            }
            FontMetrics fontMetrics = this.getFontMetrics(this.getFont());
            this.lineHeight = fontMetrics.getHeight();
            this.lines = new ArrayList<String>();
            for (String string : this.text.split("\n", -1)) {
                if (string.isEmpty()) {
                    this.lines.add("");
                    continue;
                }
                StringBuilder stringBuilder = new StringBuilder();
                for (int i = 0; i < string.length(); ++i) {
                    char c = string.charAt(i);
                    if (stringBuilder.length() > 0 && fontMetrics.stringWidth(stringBuilder.toString() + c) > this.maxWidth && NO_LINE_START.indexOf(c) < 0) {
                        this.lines.add(stringBuilder.toString());
                        stringBuilder.setLength(0);
                    }
                    stringBuilder.append(c);
                }
                this.lines.add(stringBuilder.toString());
            }
        }

        @Override
        public Dimension getPreferredSize() {
            this.wrap();
            FontMetrics fontMetrics = this.getFontMetrics(this.getFont());
            int n = 0;
            for (String string : this.lines) {
                n = Math.max(n, fontMetrics.stringWidth(string));
            }
            return new Dimension(n + 2, this.lines.size() * this.lineHeight + 1);
        }

        @Override
        public Dimension getMinimumSize() {
            return this.getPreferredSize();
        }

        @Override
        public Dimension getMaximumSize() {
            return this.getPreferredSize();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            this.wrap();
            Graphics2D graphics2D = (Graphics2D)graphics.create();
            graphics2D.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            graphics2D.setFont(this.getFont());
            graphics2D.setColor(this.getForeground());
            FontMetrics fontMetrics = graphics2D.getFontMetrics();
            int n = fontMetrics.getAscent();
            for (String string : this.lines) {
                if (!string.isEmpty()) {
                    graphics2D.drawString(string, 0, n);
                }
                n += this.lineHeight;
            }
            graphics2D.dispose();
        }
    }

    static class ScrollPanel
    extends JPanel
    implements Scrollable {
        ScrollPanel() {
        }

        @Override
        public void doLayout() {
            int n = Math.max(0, this.getWidth() - 32);
            int n2 = 0;
            for (Component component : this.getComponents()) {
                if (!component.isVisible()) continue;
                Dimension dimension = component.getPreferredSize();
                component.setBounds(16, n2, n, dimension.height);
                n2 += dimension.height;
            }
        }

        @Override
        public Dimension getPreferredSize() {
            int n = 0;
            int n2 = 0;
            for (Component component : this.getComponents()) {
                if (!component.isVisible()) continue;
                Dimension dimension = component.getPreferredSize();
                n += dimension.height;
                n2 = Math.max(n2, dimension.width);
            }
            return new Dimension(n2 + 32, n);
        }

        @Override
        public Dimension getMinimumSize() {
            return this.getPreferredSize();
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return this.getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle rectangle, int n, int n2) {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle rectangle, int n, int n2) {
            return 16;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    static class RowPanel
    extends JPanel {
        RowPanel(LayoutManager layoutManager) {
            super(layoutManager);
            this.setOpaque(false);
            this.setAlignmentX(0.0f);
        }

        @Override
        public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE, this.getPreferredSize().height);
        }
    }

    static class BarPanel
    extends JPanel {
        private final double ratio;
        private final Color color;

        BarPanel(double d, Color color) {
            this.ratio = Math.min(1.0, Math.max(0.0, d));
            this.color = color;
            this.setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D graphics2D = (Graphics2D)graphics.create();
            graphics2D.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics2D.setColor(new Color(235, 238, 242));
            graphics2D.fillRoundRect(0, 0, this.getWidth(), this.getHeight(), 8, 8);
            int n = (int)Math.round((double)this.getWidth() * this.ratio);
            if (n < 6) {
                n = 6;
            }
            graphics2D.setColor(this.color);
            graphics2D.fillRoundRect(0, 0, n, this.getHeight(), 8, 8);
            graphics2D.dispose();
        }
    }
}

