# AGENTS.md

本文件面向在本仓库工作的 AI/自动化协作者，只记录当前代码与仓库约定；不替代 README，也不复述历史阶段验收。

## 1. 项目定位与边界

- MealHub（食享生活）是餐饮点餐与运营管理的**后端服务**，提供管理端（B 端）`/admin/**` 与用户端（C 端）`/user/**` 两套 HTTP API。
- 仓库不包含 Vue 管理端、微信小程序或 Docker 配置；后端已有 JUnit 5/Mockito 单元测试，支付为模拟链路，微信登录支持 mock。
- 项目基于黑马程序员《苍穹外卖》课程的需求、页面原型与示例数据二次实现，**不是从零独立研发**；来源与致谢见 README「项目来源与致谢」。
- 原始项目 `D:\develop\cangqiong-project\sky-take-out` 仅作为历史来源：只读，**不得擅自扫描、修改、提交**，也不得把本仓库改动写回原项目。
- 本仓库是 MealHub 的唯一工作环境；课程衍生内容的公开分发需项目所有者确认授权。

## 2. 模块结构与重要入口

| 模块 | 职责 |
| --- | --- |
| `mealhub-common` | 常量、`BaseContext`、异常体系、`Result`/`PageResult`、JWT/OSS/HTTP/雪花 ID/订单号工具、Jackson 时间序列化、配置属性 |
| `mealhub-pojo` | DTO、entity、VO |
| `mealhub-server` | 启动类、Controller、Service、Mapper 及 XML、配置、拦截器、定时任务、WebSocket |

重要入口：

- 启动类：`com.mealhub.MealHubApplication`（端口 8080，Knife4j 文档 `/doc.html`）。
- 管理端：`controller/admin/` 下的 `EmployeeController`、`CategoryController`、`DishController`、`SetmealController`、`ShopController`、`OrderController`、`WorkSpaceController`、`ReportController`、`CommonController`。
- 用户端：`controller/user/` 下的 `UserController`、`CategoryController`、`DishController`、`SetmealController`、`ShoppingCartController`、`AddressBookController`、`OrderController`、`ShopController`。
- 鉴权：`JwtTokenAdminInterceptor`（请求头 `token`）与 `JwtTokenUserInterceptor`（请求头 `authentication`），在 `WebMvcConfiguration` 注册；仅排除登录等少数路径。
- 订单：`OrderServiceImpl`（下单、mock 支付、接单/拒单/取消/派送/完成）、`OrderTimeoutDelayQueue`、`OrderTask`。
- 实时通知：`WebSocketServer`（`/ws/{sid}`）；导出：`ReportServiceImpl` + POI；统一异常：`GlobalExceptionHandler`。

## 3. 技术栈

- Java 9 编译目标（实测 JDK 21.0.4），Maven 3.9.4，多模块工程。
- Spring Boot 2.7.18（**已结束开源支持**）、Spring MVC 5.3.31、MyBatis 2.2.0、MySQL 8 / Connector-J 8.3.0。
- Redis（Lettuce）、Druid 1.2.1、PageHelper 1.3.0、JJWT 0.9.1（HS256）、Knife4j 3.0.2 / Springfox 3.0.0。
- Apache POI 5.4.0、阿里云 OSS SDK 3.10.2、Spring WebSocket、Lombok。
- 未使用 Spring Security、消息队列、Docker 或前端框架。

## 4. 代码规范

- 包名统一 `com.mealhub`；分层为 Controller → Service 接口/实现 → Mapper；Mapper XML 放在 `mealhub-server/src/main/resources/mapper/`。
- 接口统一返回 `Result<T>` 或 `PageResult`；业务错误抛出 `BaseException` 子类，由 `GlobalExceptionHandler` 转换为统一响应。
- 入参用 DTO、出参用 VO、数据库映射用 entity；Service 内用 `BeanUtils.copyProperties` 做转换，不要随意改变现有 API 路径与 JSON 结构。
- MyBatis 使用 `@Mapper` + XML（或简单注解 SQL）；SQL 参数用 `#{}`，禁止拼接用户输入。
- 多表写入/状态变更在 Service 实现类加 `@Transactional`；订单状态流转必须保留条件更新（CAS）并检查受影响行数，不要改成“先查后写”。
- 使用 Lombok `@Data`/`@Slf4j`；日志用 slf4j，不要新增 `System.out`（旧 WebSocket 代码仍有）。
- 保持现有 Swagger 注解与中文注释风格；新增业务需补充对应的 DTO/VO 与异常语义。
- 新增或修改的类、接口、公开方法，以及并发、缓存、事务等特殊逻辑，必须写简短中文注释：说明用途、参数、边界和失败/降级策略；注释解释“为什么”，不要逐行复述代码。
- 已知问题：`@AutoFill` 切点与实现包不匹配，审计字段自动填充未生效；不要依赖它，修复需单独立项。
- 已引入 `spring-boot-starter-test`（test scope），测试放在 `mealhub-server/src/test/java`；使用 JUnit 5 + Mockito，运行 `mvn test`。不要重新把测试目录加入 `.gitignore`。

## 5. 配置与安全约束

- 配置前缀统一 `mealhub.*`，环境变量统一 `MEALHUB_*`；`application-dev.yml` 是可入库的占位符模板。
- **禁止提交任何真实凭据**：JWT 密钥通过 `MEALHUB_JWT_ADMIN_SECRET_KEY` / `MEALHUB_JWT_USER_SECRET_KEY` 或本地 `config/application-local.yml` 注入，HS256 要求至少 32 字节，`JwtProperties` 在启动时校验。
- 数据库/Redis 密码通过环境变量或本地 `config/application-local.yml` 提供；OSS、微信、百度地图密钥同理。
- 本地 `config/application-local.yml` 放在仓库根目录 `config/` 下，已被 `.gitignore` 排除，不会进入 Git，也不会进入 JAR；不要放入 `src/main/resources`。模板 `config/application-local.example.yml` 只保留占位符。
- 数据库名为 `mealhub`；`db/schema.sql` 建库建表，`db/data.sql` 只导入 6 张无隐私演示表。演示管理员 `admin/123456`（MD5）仅用于本地，部署前必须修改。
- 生产环境保持 `MEALHUB_WECHAT_MOCK_LOGIN=false`；当前支付/退款为模拟实现，不要误认为已接入真实微信支付。
- JWT 有效期 2 小时且暂不支持吊销；不要记录 token、密码或密钥到日志。
- `/ws/{sid}` 不在 JWT 拦截器覆盖范围；不要在未增加认证/限流的情况下直接暴露到不可信网络。
- Jackson 2.13.5、Spring 5.3.31、Tomcat 9.0.95 存在残余安全公告；发现新风险先报告，不要擅自升级依赖或改动安全配置。

## 6. Git 约定

- 当前发布分支为 `release/mealhub-ready`；`main` 目前是初始提交基线，发布分支领先且 `main` 是其祖先，具备 fast-forward 合并条件；实际状态以只读 `git` 命令为准。
- 未经所有者明确同意：不合并 `main`、不公开仓库、不 force-push、不改写历史、不删除分支。
- 提交信息使用 `type: summary` 形式（如 `docs:`、`build:`、`fix:`、`config:`、`refactor:`），一个提交只做一件事。
- 提交前检查 `git status`；不要提交 `target/`、`.idea/`、`*.iml`、`application-local.yml`、日志或任何密钥。
- 不修改原始 `sky-take-out` 仓库；不把本仓库历史或文件复制回原项目。

## 7. API 文档维护（Postman / Apifox，B/C 端分开）

- 每次新增业务接口，必须同步更新 Postman Collection；代码、测试结果、Collection 三者一起交付。
- Collection 统一放在 `D:\develop\cangqiong-project\newApi`，不要复制进本仓库，也不要提交到 Git。
- 每个业务阶段必须分别生成 **B 端（管理端）** 和 **C 端（用户端）** 两个 Collection 文件；文件名必须明确带 `b-end` 或 `c-end`，禁止混在同一个文件。
- 命名规范：`NN-mealhub-b-end-<业务>.postman_collection.json`、`NN-mealhub-c-end-<业务>.postman_collection.json`。当前基线为：
  - `00-mealhub-b-end-existing-apis.postman_collection.json`
  - `00-mealhub-c-end-existing-apis.postman_collection.json`
  - 后续示例：`01-mealhub-b-end-employee-sms-login.postman_collection.json`、`01-mealhub-c-end-user-login.postman_collection.json`
- 每个文件只维护对应端本阶段新增或修改的接口，不重复收录历史接口；修改已有接口的路径、参数或认证方式时，必须同步更新对应文件。
- 某一端本阶段没有新增/变更接口时，该端 Collection 只保留说明，不把另一端的接口混入。
- 必须以最终实际实现的 Controller、DTO、VO、拦截器和业务逻辑为准，禁止按接口名称猜测参数。
- 必须使用 Postman Collection v2.1 JSON，保证可直接导入 Apifox。
- 认证方式沿用项目现状：B 端请求头 `token`，C 端请求头 `authentication`；不要改写成项目未使用的 Bearer Token。
- Collection 中的 Token、账号、密码、用户 id 等使用变量占位，不写入真实隐私数据。

## 8. 协作方式

- 项目所有者是软件工程本科生，负责技术决策、业务理解、代码审查与最终验收；协作者负责代码执行、必要分析与测试。
- 重要技术决策要解释原因与取舍；不要擅自扩大修改范围，不进行与当前任务无关的重构。
- 发现真实 HIGH/CRITICAL 风险时先报告证据，不要自行修复；依赖升级、数据库变更、API 变更需先确认。
- 不重复已通过的完整 Maven 构建和业务回归，除非任务明确要求；优先做针对性检查并说明验证边界。
- 交付报告保持简洁、有证据，明确 READY / NOT READY 与待确认事项。
