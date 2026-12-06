-- AI 学伴 · 课程知识库答疑小助手 —— 数据库初始化脚本（A 负责）
-- 程序启动时 DbUtil.init() 会自动执行等价的建表与写入；本文件用于手工建库 / 报告附表说明。
-- 题面要求的 3 张表：user / kb / feedback；pending 是为「待补充问题」增加的扩展表。

CREATE DATABASE IF NOT EXISTS ai_ban DEFAULT CHARACTER SET utf8mb4;
USE ai_ban;

CREATE TABLE IF NOT EXISTS `user` (
    username VARCHAR(50) PRIMARY KEY COMMENT '账号',
    password VARCHAR(50) NOT NULL COMMENT '密码',
    role     VARCHAR(10) NOT NULL COMMENT '角色：teacher / student'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS kb (
    keyword  VARCHAR(100) PRIMARY KEY COMMENT '知识点关键词',
    question VARCHAR(200) NOT NULL COMMENT '标准问法',
    answer   TEXT NOT NULL COMMENT '解答',
    advice   TEXT COMMENT '延伸学习建议'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS feedback (
    username  VARCHAR(50) NOT NULL COMMENT '提交人',
    keyword   VARCHAR(100) NOT NULL COMMENT '难点关键词',
    cnt       INT NOT NULL DEFAULT 1 COMMENT '累计次数',
    last_time DATETIME NOT NULL COMMENT '最近提交时间',
    PRIMARY KEY (username, keyword)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 扩展表：学生未命中时的「待补充问题」记录
CREATE TABLE IF NOT EXISTS pending (
    keyword   VARCHAR(100) PRIMARY KEY COMMENT '未命中的关键词',
    cnt       INT NOT NULL DEFAULT 1 COMMENT '被提问次数',
    last_time DATETIME NOT NULL COMMENT '最近提问时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 初始账号（验收直接使用）
INSERT IGNORE INTO `user`(username, password, role) VALUES
    ('t2026', 'tea123', 'teacher'),
    ('s2026', 'stu123', 'student');

-- 初始知识库 6 条（关键词原样使用）
INSERT IGNORE INTO kb(keyword, question, answer, advice) VALUES
    ('三次握手', 'TCP 建立连接为什么是三次握手？',
     'SYN、SYN+ACK、ACK 三个步骤；面向连接；可靠传输',
     '画出三次握手时序图，并对比四次挥手'),
    ('UDP', 'UDP 和 TCP 有什么区别？',
     '无连接、不保证可靠、开销小、速度快；与 TCP 对比',
     '用 Socket 分别写一版 TCP 和 UDP 小程序对比'),
    ('Socket', 'Socket 是什么？',
     '由 IP 地址＋端口号共同标识；ServerSocket 监听、Socket 连接',
     '复习本次课程 C/S 程序的通信流程'),
    ('IP地址', 'IP 地址和端口分别起什么作用？',
     '网络层寻址；端口用于区分应用程序；回环地址 127.0.0.1',
     '用 ipconfig 查看本机地址并 ping 127.0.0.1'),
    ('CS架构', 'C/S 架构和 B/S 架构有什么区别？',
     '客户端/服务器需专用客户端；B/S 通过浏览器访问',
     '对比本系统的客户端与常见网页系统的优缺点'),
    ('OSI', 'OSI 七层模型是什么？',
     '七层名称；与 TCP/IP 四层的对应关系',
     '画一张七层与四层的对应表');
