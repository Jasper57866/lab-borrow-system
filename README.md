# 实验设备借用管理系统 API (Lab Borrow System)

## 📖 项目简介
本项目是 Quanta 冬令营后端实战项目。基于 Spring Boot 3.x + MyBatis + MySQL 开发，实现了设备资产管理、借用申请、状态机流转（审批/领取/归还）等全生命周期功能。项目已成功部署至阿里云服务器。

## 🛠️ 技术栈
- **核心框架**：Spring Boot 3.x
- **持久层**：MyBatis（动态 SQL）
- **数据库**：MySQL 8.0
- **安全认证**：JWT (JSON Web Token) + 拦截器 (Interceptor)
- **工具库**：Lombok, JavaMailSender (邮箱验证码)

## 💡 核心架构与设计亮点（答辩核心考点）
### 1. 并发访问借用设备解决方案（防超卖）
- 在提交借用申请时，系统会执行严格的时间冲突校验。判定公式为：`A.start < B.end AND A.end > B.start`。
- 基于 SQL 的 `SUM(quantity)` 实时计算该时间窗内的已占用数量。若可用数量小于申请数量，抛出 `INSUFFICIENT_AVAILABILITY` 异常，有效防止高并发下的超卖问题。

### 2. 状态机模式 (State Machine)
- 申请单严格遵循 `PENDING -> APPROVED -> BORROWED -> RETURNED` 的单向流转。
- 引入状态守卫机制，任何非法的状态跳转（如未审批直接领取）都会触发 `INVALID_STATE_TRANSITION` 拦截，保证业务数据的严谨性。

### 3. 安全认证与鉴权 (JWT)
- 登录成功后签发 JWT Token。系统配置了全局 `HandlerInterceptor`。
- 拦截所有 `/api/**` 请求，校验 Token 有效性，并使用 `ThreadLocal` 存储当前请求的用户上下文，保证多线程环境下的数据隔离。

### 4. 双因素认证（邮箱验证码）
- 接入 QQ 邮箱 SMTP 服务，通过 `JavaMailSender` 发送 6 位随机验证码。
- 验证码存入本地 `ConcurrentHashMap` 缓存，并设置 5 分钟自动过期清理机制。登录时校验密码与验证码双重通过才签发 Token。

## 🚀 快速启动指南
1. 导入根目录下的 SQL 脚本（或者自行执行 `lab_borrow` 库的建表语句）。
2. 修改 `application.properties` 中的数据库连接和邮箱授权码。
3. 运行 `LabBorrowApplication.java` 或使用 `java -jar` 启动服务。
4. 默认服务器端口：`8080`。

## 👨‍💻 作者
- 刘锦泽 (Quanta 冬令营学员)