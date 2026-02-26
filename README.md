# Spring AI MCP Demo - 实验性项目

⚠️ **警告：这是一个实验性项目，用于学习和演示 Spring AI MCP 的集成**

## 项目简介

这个项目是我在尝试集成 Spring AI MCP (Model Context Protocol) 时创建的实验性代码，记录了从零开始踩过的坑和解决方案。

## 功能特性

- ✅ MCP Server：暴露天气查询、计算器、文件读取等工具
- ✅ MCP Client：通过 STDIO 传输模式连接 Server
- ✅ Spring AI 集成：ChatClient 自动调用 MCP Tools
- ✅ 同步 & 异步 API 支持

## 技术栈

- Java 21
- Spring Boot 3.4.2
- Spring AI 1.0.0-M5
- MCP SDK 0.6.0

## 快速开始

### 1. 配置 API Key

```bash
export OPENAI_API_KEY=your_api_key_here
```

### 2. 运行 MCP Server

```bash
./mvnw spring-boot:run -Dspring-boot.run.mainClass=com.example.mcp.McpServerApplication
```

### 3. 运行 MCP Client Demo

```bash
./mvnw spring-boot:run -Dspring-boot.run.mainClass=com.example.mcp.McpClientApplication
```

### 4. 运行完整集成示例

```bash
./mvnw spring-boot:run -Dspring-boot.run.mainClass=com.example.mcp.IntegrationApplication
```

## 项目结构

```
src/main/java/com/example/mcp/
├── server/           # MCP Server 实现
│   ├── McpServerApplication.java
│   └── tools/        # 工具定义
├── client/           # MCP Client 实现
│   └── McpClientApplication.java
└── integration/      # Spring AI 集成
    └── IntegrationApplication.java
```

## 踩坑记录

### 坑1：版本依赖地狱
- **问题**：Spring AI 1.0.0-M5 与 MCP 0.6.0 版本不匹配
- **解决**：使用 spring-ai-bom 统一管理版本

### 坑2：传输模式选择
- **问题**：HTTP SSE 模式配置复杂，容易超时
- **解决**：使用 STDIO 模式进行本地进程通信

### 坑3：工具定义格式
- **问题**：JSON Schema 定义错误导致 LLM 无法识别工具
- **解决**：严格按照 MCP 规范定义参数

### 坑4：异步线程阻塞
- **问题**：Virtual Threads 与 MCP 异步调用产生死锁
- **解决**：使用 `subscribeOn(Schedulers.boundedElastic())`

### 坑5：ChatClient 集成
- **问题**：Tools 没有自动注册到 ChatClient
- **解决**：手动配置 ToolCallbackProvider

## TODO 清单

- [ ] 添加更多实用工具（数据库查询、API 调用等）
- [ ] 实现 HTTP SSE 传输模式
- [ ] 添加 Agent-to-Agent (A2A) 协议支持
- [ ] 编写完整的单元测试
- [ ] 添加性能基准测试
- [ ] 完善错误处理和日志记录

## 已知问题

1. **Windows 平台支持**：STDIO 模式在 Windows PowerShell 下可能有编码问题，建议使用 CMD 或 WSL
2. **内存占用**：长时间运行的 MCP Server 可能会出现内存增长，建议定期重启
3. **并发限制**：当前实现未做并发控制，高并发场景下可能需要限流

## 相关链接

- [Spring AI MCP 官方文档](https://docs.spring.io/spring-ai/reference/api/mcp/mcp-overview.html)
- [MCP 官方规范](https://modelcontextprotocol.io/)
- [MCP Java SDK](https://github.com/modelcontextprotocol/java-sdk)

## 免责声明

本项目代码仅供参考学习，未经充分测试，请勿直接用于生产环境。

## License

MIT License - 随意使用，但请自行承担风险。
