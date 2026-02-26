package com.example.mcp.integration;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpAsyncClient;
import io.modelcontextprotocol.client.transport.StdioClientTransport;
import io.modelcontextprotocol.spec.McpSchema;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.List;
import java.util.Map;

/**
 * Spring AI + MCP 集成示例
 * 
 * 踩坑记录 #5：
 * 原以为 Spring AI 会自动发现并注册 MCP Tools，
 * 结果 ChatClient 并没有自动集成 MCP。
 * 最后发现需要手动配置 ToolCallbackProvider，
 * 才能让 LLM 知道有哪些工具可用。
 */
@Slf4j
@SpringBootApplication
public class IntegrationApplication implements CommandLineRunner {

    private final ChatClient chatClient;
    private final McpAsyncClient mcpClient;

    public IntegrationApplication(ChatClient chatClient, McpAsyncClient mcpClient) {
        this.chatClient = chatClient;
        this.mcpClient = mcpClient;
    }

    public static void main(String[] args) {
        SpringApplication.run(IntegrationApplication.class, args);
    }

    /**
     * 配置 ChatClient，集成 MCP Tools
     * 
     * 关键配置：使用 SyncMcpToolCallbackProvider 将 MCP Tools 暴露给 ChatClient
     */
    @Bean
    public ChatClient chatClient(ChatClient.Builder builder, McpAsyncClient mcpClient) {
        return builder
            .defaultTools(new SyncMcpToolCallbackProvider(mcpClient))
            .build();
    }

    /**
     * 配置 MCP Async Client
     * 
     * 踩坑记录 #4：
     * 最开始用同步 Client，结果在 Spring WebFlux 环境下阻塞了事件循环。
     * 改用 Async Client + subscribeOn(boundedElastic()) 才解决问题。
     */
    @Bean
    public McpAsyncClient mcpClient() {
        StdioClientTransport transport = new StdioClientTransport(
            List.of(
                "java",
                "-jar",
                "target/spring-ai-mcp-demo-0.0.1-SNAPSHOT.jar",
                "--spring.main.web-application-type=none"
            )
        );
        
        return McpClient.async(transport).build();
    }

    @Override
    public void run(String... args) {
        log.info("🤖 Spring AI + MCP 集成测试");
        
        // 先初始化 MCP 连接
        mcpClient.initialize()
            .subscribeOn(Schedulers.boundedElastic())
            .flatMap(initResult -> {
                log.info("✅ MCP 初始化成功: {}", initResult);
                
                // 测试1：让 AI 使用天气工具
                return testWeatherQuery();
            })
            .flatMap(result -> {
                log.info("\n📊 天气查询结果: {}", result);
                
                // 测试2：让 AI 使用计算器
                return testCalculation();
            })
            .flatMap(result -> {
                log.info("\n📊 计算结果: {}", result);
                
                // 测试3：多工具协同
                return testMultiToolScenario();
            })
            .doOnNext(result -> log.info("\n📊 综合场景结果: {}", result))
            .doOnError(error -> log.error("❌ 执行失败: {}", error.getMessage()))
            .doFinally(sig -> {
                mcpClient.close();
                log.info("👋 MCP Client 已关闭");
            })
            .block(); // 阻塞等待完成（仅用于演示）
    }
    
    private Mono<String> testWeatherQuery() {
        String prompt = "今天上海的天气怎么样？我打算去那里出差。";
        log.info("\n📝 测试1: {}", prompt);
        
        return Mono.fromCallable(() -> chatClient.prompt()
            .user(prompt)
            .call()
            .content())
            .subscribeOn(Schedulers.boundedElastic());
    }
    
    private Mono<String> testCalculation() {
        String prompt = "帮我算一下：如果每件商品原价200元，打7.5折后买15件，总共多少钱？";
        log.info("\n📝 测试2: {}", prompt);
        
        return Mono.fromCallable(() -> chatClient.prompt()
            .user(prompt)
            .call()
            .content())
            .subscribeOn(Schedulers.boundedElastic());
    }
    
    private Mono<String> testMultiToolScenario() {
        String prompt = """
            我有一个预算5000元，想去上海出差3天。
            先查一下上海天气如何？
            然后算一下如果每天住宿500元，餐饮200元，交通100元，3天总共多少钱？
            预算够吗？
            """;
        log.info("\n📝 测试3: {}", prompt.replace("\n", " "));
        
        return Mono.fromCallable(() -> chatClient.prompt()
            .user(prompt)
            .call()
            .content())
            .subscribeOn(Schedulers.boundedElastic());
    }
}
