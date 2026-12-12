package com.aiban.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.Map;

/**
 * 网页 API：把前端操作翻译成题面 4.3 的原文消息，交给 TcpGateway 发送。
 *
 * 前端只通过 HTTP 与本类交互；本类不直接访问数据库，
 * 真正的业务逻辑与协议校验全部在原 Server.java / DbUtil.java 中完成。
 */
@RestController
public class ApiController {

    private final TcpGateway gateway;

    public ApiController(TcpGateway gateway) {
        this.gateway = gateway;
    }

    /** 建立会话并取回 ACK 标识行。 */
    @GetMapping("/api/session")
    public Map<String, Object> session() {
        try {
            return Map.of("ok", true, "banner", gateway.banner());
        } catch (IOException e) {
            return Map.of("ok", false, "banner", "ERR|无法连接服务端：" + e.getMessage());
        }
    }

    @PostMapping("/api/login")
    public String login(@RequestBody Map<String, String> body) {
        return call("LOGIN|" + s(body.get("role")) + "|" + s(body.get("username")) + "|" + s(body.get("password")));
    }

    @PostMapping("/api/ask")
    public String ask(@RequestBody Map<String, String> body) {
        return call("ASK|" + s(body.get("keyword")));
    }

    @PostMapping("/api/feedback")
    public String feedback(@RequestBody Map<String, String> body) {
        return call("FEEDBACK|" + s(body.get("keyword")));
    }

    @GetMapping("/api/toplist")
    @PostMapping("/api/toplist")
    public String topList() {
        return call("TOPLIST|");
    }

    @PostMapping("/api/add")
    public String add(@RequestBody Map<String, String> body) {
        return call("ADD|" + s(body.get("keyword")) + "|" + s(body.get("answer")) + "|" + s(body.get("advice")));
    }

    /** 知识库全部条目：OK|关键词@@解答@@建议;;... */
    @GetMapping("/api/kb")
    public String kbList() {
        return call("KBLIST|");
    }

    /** 待补充问题（仅教师）：OK|关键词:次数,... */
    @GetMapping("/api/pending")
    public String pendingList() {
        return call("PENDINGLIST|");
    }

    @PostMapping("/api/quit")
    public String quit() {
        String response = call("QUIT|");
        gateway.close();
        return response;
    }

    private String call(String msg) {
        try {
            return gateway.request(msg);
        } catch (IOException e) {
            return "ERR|网络异常：" + e.getMessage();
        }
    }

    /** 字段净化：只允许在拼消息前对每个字段做，不能对整条消息做。 */
    private static String s(String value) {
        return value == null ? "" : value.replace("|", "｜").replace("\r", " ").replace("\n", " ").trim();
    }
}
