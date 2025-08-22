# Easy RPC 熔断器架构图表

本目录包含了 Easy RPC 框架熔断器功能的架构图表和状态图。

## 文件列表

### 1. circuit-breaker-architecture.md
- **内容**: 熔断器整体架构图
- **描述**: 展示了熔断器在整个 RPC 框架中的位置和各组件之间的关系
- **包含模块**:
  - 客户端应用层
  - 熔断器层
  - RPC 通信层
  - 远程服务层
  - 监控管理层
  - 配置层

### 2. circuit-breaker-state-diagram.md
- **内容**: 熔断器状态转换图
- **描述**: 展示了熔断器的三种状态及其转换条件
- **状态说明**:
  - CLOSED: 正常状态，允许所有请求
  - OPEN: 熔断状态，拒绝所有请求
  - HALF_OPEN: 探测状态，允许少量测试请求

## 如何查看图表

这些文件使用 Mermaid 图表语法编写，可以通过以下方式查看：

### 1. GitHub/GitLab
直接在 GitHub 或 GitLab 上查看 `.md` 文件，平台会自动渲染 Mermaid 图表。

### 2. IDE 插件
- **VS Code**: 安装 "Mermaid Preview" 插件
- **IntelliJ IDEA**: 安装 "Mermaid" 插件
- **其他编辑器**: 搜索相应的 Mermaid 插件

### 3. 在线工具
- [Mermaid Live Editor](https://mermaid.live/)
- 复制代码块中的 Mermaid 代码到在线编辑器中查看

### 4. 本地工具
- 安装 Mermaid CLI: `npm install -g @mermaid-js/mermaid-cli`
- 生成图片: `mmdc -i input.md -o output.png`

## 图表用途

### 架构图用途
- **系统设计**: 理解熔断器在系统中的位置
- **开发指导**: 指导开发人员理解各组件职责
- **文档说明**: 作为技术文档的一部分
- **培训材料**: 用于团队培训和知识分享

### 状态图用途
- **状态理解**: 理解熔断器的工作原理
- **配置调优**: 根据状态转换条件调整配置参数
- **故障排查**: 分析熔断器状态变化的原因
- **监控告警**: 基于状态变化设置监控规则

## 相关文档

- [熔断器使用指南](../../../../../../../../CIRCUIT_BREAKER_GUIDE.md)
- [熔断器实现总结](../../../../../../../../CIRCUIT_BREAKER_IMPLEMENTATION_SUMMARY.md)
- [演示应用](../../../../../../../../easy-rpc-example/easy-rpc-example-consumer/src/main/resources/static/circuit-breaker-demo.html)

## 更新说明

当熔断器功能有重大更新时，请同步更新这些图表，确保文档与代码保持一致。

---

**作者**: 雷小帅（公众号：爱笑的架构师）  
**创建时间**: 2024/01/01  
**最后更新**: 2024/01/01



