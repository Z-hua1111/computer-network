package com.aiban.web;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 应答 ACK · 课程知识库答疑小助手 —— 网页版加分扩展入口。
 *
 * 注意：本模块只是「好看的前端 + HTTP 网关」。
 * 核心的 C/S 架构、TCP 通信、题面 4.3 消息格式仍由原项目 Server.java 实现，
 * 本模块通过 TcpGateway 把网页操作翻译成原文协议发给 127.0.0.1:9213。
 */
@SpringBootApplication
public class AibanWebApplication {

    public static void main(String[] args) {
        SpringApplication.run(AibanWebApplication.class, args);
    }
}
