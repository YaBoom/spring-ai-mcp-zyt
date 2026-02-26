package com.example.mcp.client;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpAsyncClient;
import io.modelcontextprotocol.client.transport.StdioClientTransport;
import io.modelcontextprotocol.spec.McpSchema;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * MCP Async Client 示例
 * 
 * 踩坑记录 #4：
 * 使用 Virtual Threads 时，如果直接在 WebFlux 的 EventLoop 线程上
 * 调用 MCP 的阻塞方法，会导致整个线程池卡死。
 * 解决方案：使用 Async Client + subscribeOn(Schedulers.boundedElastic())
 */
@Slf4j
@SpringBootApplication
public class McpAsyncClientApplication implements CommandLineRunner {

    public static void main(String[] args) {
        SpringApplication.run(McpAsyncClientApplication.class, args);
    }

    @Override
    public void run(String... args) {
        log.info("🔌 启动 MCP Async Client...");
        
        // 配置 STDIO 传输层
        StdioClientTransport transport = new StdioClientTransport(
            List.of(
                "java",
                "-jar",
                "target/spring-ai-mcp-demo-0.0.1-SNAPSHOT.jar",
                "--spring.main.web-application-type=none"
            )
        );
        
        // 创建异步 Client
        McpAsyncClient client = McpClient.async(transport).build();
        
        // 使用 Reactive Streams 进行异步调用
        client.initialize()
            .subscribeOn(Schedulers.boundedElastic())  // ⚠️ 关键：切换到弹性线程池
            .doOnNext(initResult -> log.info("✅ 连接成功: {}", initResult))
            .flatMapMany(initResult -> client.listTools())
            .doOnNext(tools -> {
                log.info("📋 发现 {} 个工具:", tools.tools().size());
                tools.tools().forEach(tool -> 
                    log.info("   • {} - {}", tool.name(), tool.description())
                );
            })
            .flatMap(tools -> {
                // 并发调用多个工具
                Mono<McpSchema.CallToolResult> weatherMono = client.callTool(
                    new McpSchema.CallToolRequest("get_weather", Map.of("city", "北京"))
                ).subscribeOn(Schedulers.boundedElastic());
                
                Mono<McpSchema.CallToolResult> calcMono = client.callTool(
                    new McpSchema.CallToolRequest("calculate", Map.of("expression", "1024*768"))
                ).subscribeOn(Schedulers.boundedElastic());
                
                return Mono.zip(weatherMono, calcMono);
            })
            .doOnNext(tuple -> {
                log.info("\n🌤️ 北京天气: {}", 
                    tuple.getT1().content().get(0));
                log.info("🧮 计算结果: {}", 
                    tuple.getT2().content().get(0));
            })
            .doOnError(error -> log.error("❌ 错误: {}", error.getMessage()))
            .doFinally(sig -> {
                client.close();
                log.info("👋 Client 已关闭");
            })
            .block(Duration.ofSeconds(30)); // 最多等待30秒
    }
}
