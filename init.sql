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
    advice   TEXT COMMENT '延伸学习建议',
    aliases  VARCHAR(500) NOT NULL DEFAULT '' COMMENT '扩展：别名，逗号分隔，提升命中率'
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

-- 初始知识库 6 条（题面关键词原样使用；answer 含全部要点并写成真正的解答；aliases 为扩展别名）
INSERT INTO kb(keyword, question, answer, advice, aliases) VALUES
    ('三次握手', 'TCP 建立连接为什么是三次握手？',
     'TCP 面向连接、提供可靠传输，建立连接必须经过三次交互：第一次客户端发 SYN 报文请求连接；第二次服务端回 SYN+ACK，既确认收到又提出自己的连接请求；第三次客户端再发 ACK 确认。三步之后双方都确认收发正常，才开始传数据，这样可避免已失效的连接请求突然到达服务端而错误建立连接。',
     '画出三次握手时序图，并对比四次挥手为什么是四次。',
     'TCP,握手,建立连接,syn,三次握手过程'),
    ('UDP', 'UDP 和 TCP 有什么区别？',
     'UDP 是无连接的传输层协议，发送数据前不需要建立连接，也不保证可靠（可能丢失、不保证有序、没有确认重传），但头部开销小、没有拥塞控制，所以速度快、时延低，适合实时音视频、DNS 查询等场景。与 TCP 对比：TCP 面向连接、可靠、开销大、速度相对慢；UDP 无连接、不可靠、开销小、速度快。',
     '用 Socket 分别写一版 TCP 和 UDP 小程序，对比收发流程与可靠性差异。',
     '用户数据报,udp协议,不可靠传输'),
    ('Socket', 'Socket 是什么？',
     'Socket（套接字）是网络通信的端点，由 IP 地址＋端口号共同标识：IP 定位主机，端口定位主机上的应用程序。编程时服务端用 ServerSocket 监听端口、接受连接，客户端用 Socket 主动连接，双方建立连接后通过输入输出流收发数据。本系统客户端与服务端正是这样通信的。',
     '复习本次课程 C/S 程序的通信流程，指出客户端 Socket 与服务端 ServerSocket 的对应关系。',
     '套接字,ServerSocket,端口,网络编程'),
    ('IP地址', 'IP 地址和端口分别起什么作用？',
     'IP 地址工作在网络层，用于在网络中寻址、标识一台主机；端口工作在传输层，用于区分同一台主机上的不同应用程序，两者合起来才能定位一个通信进程。回环地址 127.0.0.1 指向本机，常用于本机进程间通信和本地测试，数据不经过外部网络。',
     '用 ipconfig 查看本机地址，并 ping 127.0.0.1 观察回环测试是否成功。',
     'ip,子网掩码,127.0.0.1,端口,localhost,网络层'),
    ('CS架构', 'C/S 架构和 B/S 架构有什么区别？',
     'C/S（客户端/服务器）架构需要为每台机器安装专用客户端程序，客户端承担部分业务逻辑，服务器负责数据，响应快、交互强但维护升级麻烦。B/S（浏览器/服务器）架构只需浏览器访问，业务集中在服务端，免安装、易维护但对网络依赖大。本系统的桌面客户端是 C/S，网页版是 B/S。',
     '对比本系统的桌面客户端与网页版在部署、维护、交互上的优缺点。',
     'bs架构,b/s,浏览器,客户端服务器,两层架构'),
    ('OSI', 'OSI 七层模型是什么？',
     'OSI 参考模型自下而上七层依次是：物理层、数据链路层、网络层、传输层、会话层、表示层、应用层。TCP/IP 四层模型是它的简化：网络接口层对应物理层和数据链路层，网际层对应网络层，传输层对应传输层，应用层对应会话层、表示层和应用层三层。记忆口诀：物链网传会表应。',
     '画一张 OSI 七层与 TCP/IP 四层的对应表。',
     '七层模型,osi模型,tcp/ip,网络分层,七层')
ON DUPLICATE KEY UPDATE question=VALUES(question), answer=VALUES(answer), advice=VALUES(advice), aliases=VALUES(aliases);
