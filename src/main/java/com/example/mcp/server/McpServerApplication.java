package com.example.mcp.server;

import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpSyncServer;
import io.modelcontextprotocol.server.transport.StdioServerTransport;
import io.modelcontextprotocol.spec.McpSchema;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.util.List;
import java.util.Map;

/**
 * MCP Server 启动类
 * 
 * 踩坑记录 #1：
 * 最初尝试用 Spring Boot 的 @Service 方式注册 Tools，
 * 结果发现 MCP Server 需要在独立进程中运行才能通过 STDIO 通信。
 * 最后改为 CommandLineRunner 方式启动。
 */
@Slf4j
@SpringBootApplication
public class McpServerApplication implements CommandLineRunner {

    public static void main(String[] args) {
        SpringApplication.run(McpServerApplication.class, args);
    }

    @Override
    public void run(String... args) {
        log.info("🚀 启动 MCP Server...");
        
        // 创建 STDIO 传输层
        StdioServerTransport transport = new StdioServerTransport();
        
        // 创建 Server
        McpSyncServer server = McpServer.sync(transport)
            .serverInfo("demo-mcp-server", "1.0.0")
            .tool(new WeatherTool())           // 天气查询工具
            .tool(new CalculatorTool())        // 计算器工具
            .tool(new FileReadTool())          // 文件读取工具
            .build();
        
        log.info("✅ MCP Server 已启动，等待连接...");
        
        // 添加关闭钩子
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            log.info("🛑 正在关闭 MCP Server...");
            server.close();
        }));
        
        // 保持进程运行
        try {
            Thread.currentThread().join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("Server interrupted", e);
        }
    }
    
    /**
     * 天气查询工具
     */
    static class WeatherTool implements McpSchema.Tool {
        
        @Override
        public String name() {
            return "get_weather";
        }
        
        @Override
        public String description() {
            return "获取指定城市的天气信息";
        }
        
        @Override
        public String schema() {
            return """
                {
                    "type": "object",
                    "properties": {
                        "city": {
                            "type": "string",
                            "description": "城市名称，如：北京、上海"
                        }
                    },
                    "required": ["city"]
                }
                """;
        }
        
        @Override
        public McpSchema.CallToolResult execute(McpSchema.CallToolRequest request) {
            String city = (String) request.arguments().get("city");
            log.info("🌤️ 查询天气: {}", city);
            
            // 模拟天气数据
            String weather = String.format("%s今天晴朗，气温25°C，适宜出行", city);
            
            return new McpSchema.CallToolResult(
                List.of(new McpSchema.TextContent(weather)),
                false
            );
        }
    }
    
    /**
     * 计算器工具
     */
    static class CalculatorTool implements McpSchema.Tool {
        
        @Override
        public String name() {
            return "calculate";
        }
        
        @Override
        public String description() {
            return "执行数学计算，支持 + - * / 运算";
        }
        
        @Override
        public String schema() {
            return """
                {
                    "type": "object",
                    "properties": {
                        "expression": {
                            "type": "string",
                            "description": "数学表达式，如：1+2, 10*5"
                        }
                    },
                    "required": ["expression"]
                }
                """;
        }
        
        @Override
        public McpSchema.CallToolResult execute(McpSchema.CallToolRequest request) {
            String expression = (String) request.arguments().get("expression");
            log.info("🧮 计算: {}", expression);
            
            // 简单的计算逻辑（实际项目中建议使用更安全的表达式引擎）
            double result = evaluateExpression(expression);
            
            return new McpSchema.CallToolResult(
                List.of(new McpSchema.TextContent(String.valueOf(result))),
                false
            );
        }
        
        private double evaluateExpression(String expr) {
            expr = expr.replaceAll("\\s+", "");
            try {
                if (expr.contains("+")) {
                    String[] parts = expr.split("\\+");
                    return Double.parseDouble(parts[0]) + Double.parseDouble(parts[1]);
                } else if (expr.contains("-")) {
                    String[] parts = expr.split("-");
                    return Double.parseDouble(parts[0]) - Double.parseDouble(parts[1]);
                } else if (expr.contains("*")) {
                    String[] parts = expr.split("\\*");
                    return Double.parseDouble(parts[0]) * Double.parseDouble(parts[1]);
                } else if (expr.contains("/")) {
                    String[] parts = expr.split("/");
                    return Double.parseDouble(parts[0]) / Double.parseDouble(parts[1]);
                }
                return Double.parseDouble(expr);
            } catch (Exception e) {
                return 0;
            }
        }
    }
    
    /**
     * 文件读取工具
     */
    static class FileReadTool implements McpSchema.Tool {
        
        @Override
        public String name() {
            return "read_file";
        }
        
        @Override
        public String description() {
            return "读取指定文件的内容（仅允许读取项目目录下的文件）";
        }
        
        @Override
        public String schema() {
            return """
                {
                    "type": "object",
                    "properties": {
                        "path": {
                            "type": "string",
                            "description": "文件路径，相对于项目根目录"
                        }
                    },
                    "required": ["path"]
                }
                """;
        }
        
        @Override
        public McpSchema.CallToolResult execute(McpSchema.CallToolRequest request) {
            String path = (String) request.arguments().get("path");
            log.info("📄 读取文件: {}", path);
            
            // 安全检查：只允许读取相对路径
            if (path.startsWith("/") || path.contains("..")) {
                return new McpSchema.CallToolResult(
                    List.of(new McpSchema.TextContent("❌ 非法路径，只允许读取项目目录下的文件")),
                    true
                );
            }
            
            try {
                java.nio.file.Path filePath = java.nio.file.Path.of(path);
                String content = java.nio.file.Files.readString(filePath);
                return new McpSchema.CallToolResult(
                    List.of(new McpSchema.TextContent(content)),
                    false
                );
            } catch (Exception e) {
                return new McpSchema.CallToolResult(
                    List.of(new McpSchema.TextContent("❌ 读取失败: " + e.getMessage())),
                    true
                );
            }
        }
    }
}
