# LabBorrow · 实验设备借用系统

Quanta 冬令营后端实战项目：基于 **Spring Boot + MyBatis + MySQL** 实现的实验室设备借用管理系统，覆盖「设备资产 → 借用申请 → 审批 → 取件 → 归还」的完整生命周期，并自带一套可直接使用的 Web 界面。

---

## ✨ 功能一览

**后端**

- 设备管理：新增、修改、分页查询、按名称/型号搜索、按状态筛选、同名同型号查重
- 借用申请：时间区间冲突校验（防超卖）、单次跨度 ≤ 7 天、开始时间不得早于当前时间
- 审批流转：通过 / 驳回（必须填理由）
- 借还动作：确认取件、归还设备、取消申请；逾期自动计算超期天数
- 认证：账号密码 + 邮箱验证码双因子，JWT 无状态鉴权，拦截器校验 + ThreadLocal 用户上下文
- 统一响应体 `{ code, message, data, traceId }`，异常分级（业务异常 / 数据库不可用 503 / 兜底 500 / 404）

**前端**（`src/main/resources/static/`，原生 HTML/CSS/JS，无构建步骤）

- 登录页：邮箱验证码，60 秒重发倒计时
- 设备库：统计卡、搜索（防抖）、状态筛选、卡片网格、借用弹窗
- 我的借用：状态筛选、超期标记、取消 / 取件 / 归还
- 审批中心：待审批列表、通过 / 驳回

---

## 🛠️ 技术栈

| 层次 | 选型 |
| --- | --- |
| 框架 | Spring Boot 4.2.0（Java 17+） |
| 持久层 | MyBatis 3.5 + mybatis-spring-boot-starter 4.1（注解 SQL / 动态 SQL） |
| 数据库 | MySQL 8.x |
| 认证 | JJWT 0.11.5（HS256）+ HandlerInterceptor |
| 邮件 | spring-boot-starter-mail（QQ 邮箱 SMTP） |
| 前端 | 原生 HTML + CSS + JavaScript，由 Spring Boot 静态资源托管 |

---

## 📁 目录结构

```
labborrow/
├── db/
│   ├── schema.sql                 建库建表（可重复执行）
│   ├── seed.sql                   演示数据（可重复执行）
│   └── create-app-user.sql        创建应用专用数据库账号
├── src/main/java/com/quanta_ljz/labborrow/
│   ├── controller/                接口层（Auth / Equipment / BorrowRequest）
│   ├── mapper/                    MyBatis 注解 SQL
│   ├── entity/ · dto/             数据模型与出入参
│   ├── exception/                 业务异常 + 全局异常处理
│   ├── interceptor/               JWT 拦截器
│   ├── util/                      JWT / 邮件 / 用户上下文
│   └── config/                    拦截器注册
├── src/main/resources/
│   ├── application.properties     配置（不含任何明文密码）
│   └── static/                    前端页面：index.html / app.css / app.js
└── pom.xml
```

---

## 🚀 快速开始（本地）

### 1. 建库

```bash
mysql -u root -p < db/schema.sql
mysql -u root -p < db/seed.sql      # 可选：写入 3 台演示设备
```

### 2. 配置密码（两种方式，二选一）

**方式 A：私有配置文件（推荐本地开发）**

```bash
cp application-secret.properties.example application-secret.properties
# 编辑 application-secret.properties，填入 DB_PASSWORD 和 MAIL_PASSWORD
```

`application-secret.properties` 已被 `.gitignore` 忽略，不会被提交；`application.properties` 通过
`spring.config.import=optional:file:./application-secret.properties` 加载它（文件不存在也不报错）。

**方式 B：环境变量**

| 环境变量 | 默认值 | 说明 |
| --- | --- | --- |
| `DB_URL` | `jdbc:mysql://127.0.0.1:3306/lab_borrow?...` | 数据库连接串 |
| `DB_USERNAME` | `labborrow` | 数据库账号 |
| `DB_PASSWORD` | 空 | **必填** |
| `MAIL_USERNAME` | `liujinze0228@qq.com` | 发件邮箱 |
| `MAIL_PASSWORD` | 空 | **必填**，QQ 邮箱 SMTP 授权码 |

> ⚠️ 仓库是公开的，任何密码都不要写进 `application.properties`。

### 3. 启动

```bash
./mvnw spring-boot:run
# 或：mvnw clean package -DskipTests && java -jar target/lab-borrow-0.0.1-SNAPSHOT.jar
```

### 4. 打开页面

浏览器访问 **http://localhost:8080/**（不是 `/api/...`）

演示账号：`stu_a` / `StuA@12345`，再填邮箱收验证码即可登录。

---

## 🖥️ 服务器部署（systemd）

```ini
[Unit]
Description=lab-borrow backend
After=network.target mysql.service

[Service]
WorkingDirectory=/opt
Environment="DB_URL=jdbc:mysql://127.0.0.1:3306/lab_borrow?useUnicode=true&characterEncoding=utf-8&serverTimezone=Asia/Shanghai"
Environment=DB_USERNAME=labborrow
Environment=DB_PASSWORD=改成你的数据库密码
Environment=MAIL_USERNAME=your@qq.com
Environment=MAIL_PASSWORD=改成你的邮箱授权码
ExecStart=/usr/bin/java -jar /opt/lab-borrow-0.0.1-SNAPSHOT.jar
Restart=always
RestartSec=5
SuccessExitStatus=143

[Install]
WantedBy=multi-user.target
```

```bash
systemctl daemon-reload && systemctl enable --now labborrow
journalctl -u labborrow -f
```

---

## 🔌 API 一览

所有接口统一返回 `{ code, message, data, traceId }`；除登录、发验证码外都需要请求头
`Authorization: Bearer <token>`。

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/api/auth/send-code?email=` | 发送 6 位邮箱验证码（60 秒冷却） |
| POST | `/api/auth/login` | 登录，返回 `accessToken` |
| POST | `/api/auth/logout` | 退出（无状态，前端删 token 即可） |
| GET | `/api/equipments?keyword=&status=&page=&size=` | 设备分页查询 |
| POST | `/api/equipments` | 新增设备 |
| PATCH | `/api/equipments/{id}` | 修改设备 |
| POST | `/api/equipments/upload` | 上传设备图片（multipart） |
| GET | `/api/borrow-requests?state=&page=&size=` | 全量申请（审批用） |
| GET | `/api/borrow-requests/me?page=&size=` | 我的申请（含超期天数） |
| POST | `/api/borrow-requests` | 提交借用申请 |
| POST | `/api/borrow-requests/{id}/review` | 审批：`{"decision":"APPROVED"}` / `{"decision":"REJECTED","reason":"..."}` |
| POST | `/api/borrow-requests/{id}/pickup` | 确认取件 |
| POST | `/api/borrow-requests/{id}/return` | 归还设备 |
| POST | `/api/borrow-requests/{id}/cancel` | 取消申请 |

---

## 💡 设计要点

### 1. 并发下的防超卖
提交申请时先做时间重叠判定：`A.start < B.end AND A.end > B.start`，再用
`SELECT IFNULL(SUM(quantity), 0)` 统计该时间窗内 `PENDING / APPROVED / BORROWED` 的占用数量，
可用数不足直接抛 `INSUFFICIENT_AVAILABILITY`。

### 2. 状态机
申请单严格遵循 `PENDING → APPROVED → BORROWED → RETURNED`，非法跳转（如未审批直接领取）
返回 `INVALID_STATE_TRANSITION`。

### 3. 鉴权
登录签发 HS256 JWT；`AuthInterceptor` 拦截 `/api/**`，解析后把用户信息放入 `ThreadLocal`，
请求结束清理，避免线程复用导致串号。

### 4. 邮箱验证码
`JavaMailSender` 发送 6 位验证码，存在 `ConcurrentHashMap` 中；发送端做了 60 秒冷却，
避免触发 QQ 邮箱的频率限制（超限会直接拒信）。

### 5. 异常分级
- 业务异常 → 200 + 业务 `code`（前端按 `code` 分支处理）
- 数据库异常（`DataAccessException`）→ **503** + 通用提示，堆栈只进日志
- 其它异常 → 500 + 通用提示，不向前端泄露 SQL / 账号等信息
- 每条响应带 `traceId`，与日志中的 `[trace-xxx]` 一致，便于排查

---

## ❓ 常见问题

| 现象 | 原因与处理 |
| --- | --- |
| `Port 8080 was already in use` | 上一次的运行没退干净。`netstat -ano \| findstr :8080` 找到 PID → `taskkill /PID <pid> /F`；IDEA 里先按红色 Stop 再 Run |
| `Access denied for user 'xxx'@'localhost'` | 数据库账号/密码不对，或账号不存在（Ubuntu 的 MySQL root 常用 `auth_socket`，应用应使用独立账号，见 `db/create-app-user.sql`） |
| 页面显示「数据库暂时不可用」 | 后端返回 503，用页面上的 `traceId` 去日志里搜 `[trace-xxx]` |
| 收不到验证码 | QQ 邮箱授权码失效或发送过于频繁；控制台会打印真实原因（`邮件发送失败 to=...`） |
| 登录后提示「登录已过期」 | JWT 密钥每次重启随机生成，重启后需要重新登录 |

---

## 👨‍💻 作者

刘锦泽 · Quanta 冬令营
