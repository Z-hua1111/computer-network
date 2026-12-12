package com.aiban.web;

import jakarta.annotation.PreDestroy;
import org.springframework.context.annotation.Scope;
import org.springframework.context.annotation.ScopedProxyMode;
import org.springframework.stereotype.Component;
import org.springframework.web.context.WebApplicationContext;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * 会话级 TCP 网关。
 *
 * 每个浏览器会话独占一条到原 Java 服务端（127.0.0.1:9213）的 TCP 连接，
 * 连接建立后先读取服务端下发的 ACK 标识行，之后所有请求都沿用这条连接。
 * 这样服务端维护的「登录失败次数」等会话状态才不会丢失。
 *
 * 【健壮性说明】若底层连接已被对端关闭（例如服务端重启），
 * request() 会自动重连并重试一次，避免页面出现「点了没反应」的假死状态。
 */
@Component
@Scope(value = WebApplicationContext.SCOPE_SESSION, proxyMode = ScopedProxyMode.TARGET_CLASS)
public class TcpGateway {

    private static final String SERVER_HOST = "127.0.0.1";
    private static final int SERVER_PORT = 9213;
    /** 建连超时，避免服务端未启动时页面长时间转圈 */
    private static final int CONNECT_TIMEOUT_MS = 3000;
    /** 读应答超时，避免对端不回应导致 HTTP 请求挂死 */
    private static final int READ_TIMEOUT_MS = 8000;

    private Socket socket;
    private BufferedReader in;
    private PrintWriter out;
    private String banner;

    /** 连接建立后第一行的 ACK 标识，供网页展示。 */
    public synchronized String banner() throws IOException {
        try {
            connect();
        } catch (IOException first) {
            close();
            connect();
        }
        return banner;
    }

    /** 发送一条 4.3 原文消息，并读取一行应答；连接失效时自动重连重试一次。 */
    public synchronized String request(String msg) throws IOException {
        try {
            return sendOnce(msg);
        } catch (IOException first) {
            // 连接可能已被对端关闭，丢弃后重连再试一次
            close();
            return sendOnce(msg);
        }
    }

    private String sendOnce(String msg) throws IOException {
        connect();
        out.println(msg);
        String line = in.readLine();
        if (line == null) {
            throw new IOException("服务端已断开连接");
        }
        return line;
    }

    private void connect() throws IOException {
        if (socket != null && !socket.isClosed()) {
            return;
        }
        socket = new Socket();
        socket.connect(new InetSocketAddress(SERVER_HOST, SERVER_PORT), CONNECT_TIMEOUT_MS);
        socket.setSoTimeout(READ_TIMEOUT_MS);
        in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
        banner = in.readLine();
        // 兼容两种服务端标识行：新版发 ACK|，旧版发 AIBAN|
        if (banner == null || !(banner.startsWith("ACK|") || banner.startsWith("AIBAN|"))) {
            throw new IOException("未收到合法的 ACK 标识行：" + banner);
        }
    }

    @PreDestroy
    public void close() {
        if (socket != null && !socket.isClosed()) {
            try {
                socket.close();
            } catch (IOException ignored) {
                // 会话结束时关闭失败无需处理
            }
        }
        socket = null;
    }
}