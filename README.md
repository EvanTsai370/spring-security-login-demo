# Spring Security 登录会话策略演示项目

这是一个基于 Spring Boot 和 Spring Security 的演示项目，展示了各种常见的登录会话策略实现。

## 📋 项目简介

本项目实现了以下登录会话策略：

### 1️⃣ 单端登录（Single Device Login）
- **规则**：一个账号在同一时间只能登录一个设备
- **行为**：当在新设备登录时,原设备会被立即下线
- **应用场景**：对安全性要求高的企业后台系统
- **特点**：简单、严格、安全性高

### 2️⃣ 多端登录（Multi-Device Login）
- **规则**：一个账号可以在多个设备同时在线
- **行为**：每次登录不会顶替已有登录
- **应用场景**：娱乐、资讯类网站和 App
- **特点**：流畅的用户体验，随时随地使用同一账号

### 3️⃣ 同端互斥登录（Device-Type Exclusive Login）
- **规则**：同一类型的设备只能单端在线，不同类型设备可同时在线
- **行为**：手机端只能一台设备在线，但手机和电脑端可以同时在线
- **应用场景**：国民通讯软件（如微信、QQ）
- **特点**：兼顾安全与多端体验

### 4️⃣ 限量登录（Limited Devices Login）
- **规则**：限制账号可同时登录的设备总数量
- **行为**：当设备数超过上限时，新的登录会顶替最早登录的设备
- **应用场景**：视频网站、会员增值服务
- **特点**：防止账号共享，保障收益

### 5️⃣ "记住我"模式（Remember Me）
- **规则**：勾选"下次免登录"后，即使关闭浏览器，登录状态仍会被保留
- **行为**：如果未勾选，下次访问需要重新登录
- **应用场景**：提升用户体验，减少重复登录操作

### 注销策略

#### 单端注销（Single Device Logout）
- 只注销当前设备登录状态，其他设备不受影响

#### 全端注销（Global Logout）
- 无论账号在哪些设备登录，只要发起全端注销，所有设备立即下线
- **应用场景**：账号被盗或出现安全风险时使用

## 🚀 快速开始

### 环境要求
- JDK 17 或更高版本
- Maven 3.6+

### 运行项目

1. 克隆或下载项目到本地

2. 进入项目目录：
```bash
cd spring-security-login-demo
```

3. 使用 Maven 运行：
```bash
mvn spring-boot:run
```

4. 访问应用：
```
http://localhost:8080
```

### 测试账号

项目启动时会自动创建以下测试账号：

| 用户名 | 密码 | 角色 |
|--------|------|------|
| user1  | password | ROLE_USER |
| user2  | password | ROLE_USER |
| admin  | admin | ROLE_USER, ROLE_ADMIN |

## 🎯 功能演示

### 1. 登录页面
- 访问 `http://localhost:8080/login`
- 输入用户名和密码
- 可选择勾选"记住我"功能

### 2. 首页（会话管理）
登录成功后，您可以：
- **查看当前活跃会话**：显示所有登录设备的信息（设备类型、IP地址、登录时间等）
- **选择登录策略**：动态切换不同的登录策略
- **踢出指定会话**：单独踢出某个设备的登录
- **全端注销**：一键踢出所有设备

### 3. 测试不同策略

#### 测试单端登录
1. 在首页选择"单端登录"策略
2. 点击"应用策略"
3. 在浏览器A登录账号
4. 在浏览器B（或无痕模式）用同一账号登录
5. 刷新浏览器A，会发现已被踢下线

#### 测试多端登录
1. 在首页选择"多端登录"策略
2. 点击"应用策略"
3. 在多个浏览器/设备上用同一账号登录
4. 所有设备都可以同时保持登录状态

#### 测试同端互斥登录
1. 在首页选择"同端互斥登录"策略
2. 点击"应用策略"
3. 在PC浏览器A登录
4. 在PC浏览器B登录（同类型设备）
5. 浏览器A会被踢下线
6. 使用手机浏览器登录（不同类型设备）
7. PC和手机可以同时在线

#### 测试限量登录
1. 在首页选择"限量登录"策略
2. 设置最大设备数（例如3）
3. 点击"应用策略"
4. 在第4个设备登录时，最早登录的设备会被踢下线

#### 测试记住我
1. 在登录页面勾选"记住我"
2. 登录成功后，关闭浏览器
3. 重新打开浏览器访问 `http://localhost:8080`
4. 无需登录，自动进入首页

## 🏗️ 技术架构

### 核心技术栈
- **Spring Boot 3.2.0**：应用框架
- **Spring Security 6.x**：安全框架
- **Spring Data JPA**：数据持久化
- **H2 Database**：内存数据库
- **Thymeleaf**：模板引擎
- **Lombok**：简化代码

### 项目结构

```
src/main/java/org/example/
├── SecurityLoginDemoApplication.java    # 主应用类
├── config/
│   ├── LoginStrategy.java               # 登录策略枚举
│   ├── SecurityConfig.java              # Spring Security配置
│   ├── CustomAuthenticationSuccessHandler.java  # 自定义登录成功处理器
│   └── DataInitializer.java             # 数据初始化
├── entity/
│   ├── User.java                        # 用户实体
│   └── LoginSession.java                # 登录会话实体
├── repository/
│   ├── UserRepository.java              # 用户数据访问层
│   └── LoginSessionRepository.java      # 会话数据访问层
├── service/
│   ├── CustomUserDetailsService.java    # 用户详情服务
│   └── SessionManagementService.java    # 会话管理服务
└── controller/
    ├── HomeController.java              # 主控制器
    └── StrategyController.java          # 策略配置控制器

src/main/resources/
├── application.properties               # 应用配置
└── templates/
    ├── login.html                       # 登录页面
    └── home.html                        # 首页
```

## 🔧 核心实现原理

### 1. 会话跟踪
使用 `LoginSession` 实体记录每次登录的详细信息：
- 用户名
- 会话ID
- 设备类型（PC/MOBILE/TABLET）
- 设备信息（User-Agent）
- IP地址
- 登录时间
- 最后访问时间
- 会话状态（活跃/失效）

### 2. 策略实现
在 `CustomAuthenticationSuccessHandler` 中实现不同策略：

**单端登录**：
```java
// 获取用户的所有活跃会话，踢掉除当前会话外的所有会话
List<LoginSession> activeSessions = sessionManagementService.getActiveSessions(username);
for (LoginSession session : activeSessions) {
    if (!session.getSessionId().equals(currentSessionId)) {
        sessionManagementService.invalidateSession(session.getSessionId());
    }
}
```

**同端互斥登录**：
```java
// 只踢掉同类型设备的会话
List<LoginSession> activeSessions = sessionManagementService
    .getActiveSessionsByDeviceType(username, deviceType);
```

**限量登录**：
```java
// 如果超过最大数量，踢掉最早登录的设备
if (activeCount >= maxDevices) {
    activeSessions.sort((s1, s2) -> s1.getLoginTime().compareTo(s2.getLoginTime()));
    // 踢掉最早的会话
}
```

### 3. Spring Security 集成
- 使用 `SessionRegistry` 管理Spring Security的会话
- 配置 `maximumSessions` 控制并发会话数
- 实现 `RememberMeServices` 提供记住我功能

## 📊 数据库

项目使用 H2 内存数据库，可以通过以下方式访问：

- URL: `http://localhost:8080/h2-console`
- JDBC URL: `jdbc:h2:mem:testdb`
- 用户名: `sa`
- 密码: （留空）

### 数据表

**users** - 用户表
- id: 主键
- username: 用户名（唯一）
- password: 密码（BCrypt加密）
- enabled: 是否启用
- roles: 角色（逗号分隔）

**login_sessions** - 登录会话表
- id: 主键
- username: 用户名
- session_id: 会话ID
- device_type: 设备类型
- device_info: 设备信息
- ip_address: IP地址
- login_time: 登录时间
- last_access_time: 最后访问时间
- active: 是否活跃

## 🔌 API 接口

### 策略管理 API

#### 设置登录策略
```
POST /api/strategy/set
参数:
  - strategy: 策略名称（SINGLE_DEVICE, MULTI_DEVICE, DEVICE_TYPE_EXCLUSIVE, LIMITED_DEVICES）
  - maxDevices: 最大设备数（仅限量登录时需要）
```

#### 获取所有策略
```
GET /api/strategy/list
```

### 会话管理

#### 全端注销
```
POST /logout-all
```

#### 踢出指定会话
```
POST /logout-session
参数:
  - sessionId: 会话ID
```

## 🎨 界面特色

- **现代化设计**：采用渐变色背景和圆角卡片设计
- **响应式布局**：适配不同屏幕尺寸
- **直观的会话展示**：表格形式展示所有活跃会话
- **设备类型标识**：不同颜色标识PC、手机、平板
- **实时策略切换**：无需重启应用即可切换策略

## 📝 配置说明

### application.properties 关键配置

```properties
# 会话超时时间（秒）
server.servlet.session.timeout=1800

# Remember-Me Token有效期（秒）
# 在SecurityConfig中配置: tokenValiditySeconds(86400) // 1天

# 最大并发会话数
# 在SecurityConfig中配置: maximumSessions(10)
```

## 🔍 Spring Security 能力总结

| 登录策略 | Spring Security 默认支持 | 需要自定义/扩展 |
|---------|------------------------|---------------|
| 单端登录 | 部分（需session并发控制） | 旧设备踢下线 |
| 多端登录 | ✅ 默认 | 无 |
| 同端互斥 | ❌ | 需要区分设备类型 + 自定义逻辑 |
| 限量登录 | 部分 | 踢掉旧设备或阻止新登录 |
| 记住我 | ✅ 原生支持 | 可扩展token存储 |
| 单端注销 | ✅ 默认 | 无 |
| 全端注销 | ❌ | 遍历会话或token实现 |

## 🤝 贡献

欢迎提交 Issue 和 Pull Request！

## 📄 许可证

MIT License

## 👨‍💻 作者

Spring Security Demo Project

---

**注意**：本项目仅用于学习和演示目的，生产环境使用需要根据实际需求进行调整和优化。
