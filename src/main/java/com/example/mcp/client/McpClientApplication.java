package com.example.mcp.client;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.StdioClientTransport;
import io.modelcontextprotocol.spec.McpSchema;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.util.List;
import java.util.Map;

/**
 * MCP Client 示例
 * 
 * 踩坑记录 #2：
 * 最开始用 HTTP SSE 模式连接 Server，结果配置了一堆端口、路径，
 * 还遇到了超时问题。后来改成 STDIO 模式，直接用子进程通信，
 * 代码反而简洁多了。
 */
@Slf4j
@SpringBootApplication
public class McpClientApplication implements CommandLineRunner {

    public static void main(String[] args) {
        SpringApplication.run(McpClientApplication.class, args);
    }

    @Override
    public void run(String... args) {
        log.info("🔌 启动 MCP Client...");
        
        // 配置 STDIO 传输层
        // 这里启动一个子进程运行 MCP Server
        StdioClientTransport transport = new StdioClientTransport(
            List.of(
                "java", 
                "-jar", 
                "target/spring-ai-mcp-demo-0.0.1-SNAPSHOT.jar",
                "--spring.main.web-application-type=none"
            )
        );
        
        // 创建 Client
        McpSyncClient client = McpClient.sync(transport).build();
        
        try {
            // 初始化连接
            client.initialize();
            log.info("✅ 成功连接到 MCP Server");
            
            // 列出可用工具
            log.info("📋 可用工具列表：");
            client.listTools().tools().forEach(tool -> {
                log.info("   - {}: {}", tool.name(), tool.description());
            });
            
            // 调用天气查询工具
            log.info("\n🌤️ 测试天气查询...");
            McpSchema.CallToolResult weatherResult = client.callTool(
                new McpSchema.CallToolRequest(
                    "get_weather",
                    Map.of("city", "上海")
                )
            );
            weatherResult.content().forEach(c -> log.info("   结果: {}", c));
            
            // 调用计算器工具
            log.info("\n🧮 测试计算器...");
            McpSchema.CallToolResult calcResult = client.callTool(
                new McpSchema.CallToolRequest(
                    "calculate",
                    Map.of("expression", "100 * 3 + 50")
                )
            );
            calcResult.content().forEach(c -> log.info("   结果: {}", c));
            
            // 调用文件读取工具
            log.info("\n📄 测试文件读取...");
            McpSchema.CallToolResult fileResult = client.callTool(
                new McpSchema.CallToolRequest(
                    "read_file",
                    Map.of("path", "README.md")
                )
            );
            fileResult.content().forEach(c -> {
                if (c instanceof McpSchema.TextContent text) {
                    String preview = text.text().substring(0, Math.min(100, text.text().length()));
                    log.info("   内容预览: {}...", preview);
                }
            });
            
        } catch (Exception e) {
            log.error("❌ 调用失败: {}", e.getMessage(), e);
        } finally {
            client.close();
            log.info("👋 断开连接");
        }
    }
}
