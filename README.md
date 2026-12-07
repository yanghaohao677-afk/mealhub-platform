# MealHub · 食享生活

MealHub（食享生活）是一个基于 Java / Spring Boot 的餐饮点餐与运营管理平台后端，提供管理端（B 端）与用户端（C 端）两套 HTTP API，覆盖员工与菜品管理、套餐维护、购物车、下单、订单流转、店铺状态、运营数据与报表导出等业务。

- 多模块 Maven 工程：`mealhub-common` / `mealhub-pojo` / `mealhub-server`
- 管理端接口：`/admin/**`，使用 JWT（请求头 `token`）
- 用户端接口：`/user/**`，使用 JWT（请求头 `authentication`）
- 仓库只包含**后端服务**，不包含 Web 管理端与微信小程序前端

> 项目来源：本项目基于黑马程序员《苍穹外卖》课程的需求、页面原型与示例数据进行学习与二次实现，并非从零独立研发。当前仓库是在此基础上完成独立仓库迁移、MealHub 命名空间调整、配置安全加固与工程化整理后的版本，详细说明见「项目来源与致谢」。

---

## 一、功能模块

### 管理端（`/admin/**`）

| 模块 | 已实现能力 | 代码入口 |
| --- | --- | --- |
| 员工管理 | 登录、新增、分页、详情、修改、启用/禁用、修改密码（退出接口不吊销 token） | `controller/admin/EmployeeController` |
| 分类管理 | 新增、修改、启用/禁用、删除、分页、按类型查询 | `controller/admin/CategoryController` |
| 菜品管理 | 新增（菜品 + 口味双表事务）、分页、详情、修改、起售/停售、批量删除、按分类查询 | `controller/admin/DishController` |
| 套餐管理 | 新增/修改（含套餐菜品明细）、分页、详情、批量删除、起售/停售 | `controller/admin/SetmealController` |
| 店铺状态 | 设置营业/打烊状态 | `controller/admin/ShopController` |
| 订单管理 | 条件搜索、状态数量统计、详情、接单、拒单、取消、派送、完成 | `controller/admin/OrderController` |
| 工作台 | 今日营业额、有效订单、订单完成率、客单价、新增用户；菜品/套餐总览；订单总览 | `controller/admin/WorkSpaceController` |
| 报表 | 营业额、用户、订单统计，销量 Top10，Excel 运营报表导出（POI 动态生成） | `controller/admin/ReportController` |
| 文件上传 | 图片上传到阿里云 OSS（扩展名白名单 + 大小限制） | `controller/admin/CommonController` |

### 用户端（`/user/**`）

| 模块 | 已实现能力 | 代码入口 |
| --- | --- | --- |
| 用户登录 | 微信 `jscode2session` 登录；支持本地 mock 登录开关 | `controller/user/UserController` |
| 分类/菜品/套餐浏览 | 分类列表、菜品（含口味）、套餐列表、套餐内菜品，读取 Redis 缓存 | `controller/user/CategoryController`、`DishController`、`SetmealController` |
| 购物车 | 加入、列表、清空、减少数量；菜品口味/套餐维度合并 | `controller/user/ShoppingCartController` |
| 地址簿 | 新增、列表、详情、修改、删除、默认地址设置 | `controller/user/AddressBookController` |
| 订单 | 下单、支付（当前为模拟链路）、历史订单、订单详情、取消、再来一单、催单 | `controller/user/OrderController` |
| 店铺状态 | 查询营业/打烊状态 | `controller/user/ShopController` |

### 基础设施

- **JWT 鉴权**：管理端/用户端独立密钥，HS256；启动时校验密钥长度（≥ 32 字节）。
- **订单状态流转**：基于 SQL 条件更新（CAS）完成支付、接单、拒单、取消、派送、完成，避免读后写竞态。
- **超时关单**：Redis ZSet 延迟队列每 5 秒消费到期订单，定时任务每分钟兜底扫描；每天 1 点处理超时派送中订单。
- **缓存**：分类、菜品、套餐及套餐明细使用 Redis 缓存，写操作后主动失效。
- **WebSocket**：管理端来单提醒与催单提醒。
- **异常与响应**：统一 `Result` / `PageResult`，业务异常继承 `BaseException`，全局异常处理。
- **导出**：Apache POI 在内存中生成 Excel，不依赖模板文件。

---

## 二、技术栈

| 类别 | 技术 | 版本/说明 |
| --- | --- | --- |
| 语言 | Java | 编译目标 Java 9；实测 JDK 21.0.4（JDK 9/11/17 未分别实测） |
| 框架 | Spring Boot | 2.7.18（过渡升级，非长期支持版本） |
| Web | Spring MVC | 5.3.31（随 Spring Boot 2.7.18） |
| 持久层 | MyBatis Spring Boot Starter | 2.2.0 |
| 数据库 | MySQL | 8.0（Connector/J 8.3.0） |
| 连接池 | Druid | 1.2.1 |
| 分页 | PageHelper | 5.2.0 |
| 缓存 | Spring Data Redis（Lettuce） | 本地实例；服务端版本未记录 |
| 鉴权 | JJWT | 0.9.1，HS256 |
| JSON | Jackson | 2.13.5 |
| YAML | SnakeYAML | 2.0（显式覆盖 Spring Boot 默认版本） |
| 接口文档 | Knife4j / Springfox | 3.0.2 / 3.0.0 |
| 导出 | Apache POI | 5.4.0 |
| 对象存储 | 阿里云 OSS SDK | 3.10.2 |
| 实时通知 | Spring WebSocket | 随 Spring Boot 2.7.18 |
| 容器 / 日志 | Tomcat / Logback | 9.0.95 / 1.2.13 |
| 构建 | Maven | 实测 3.9.4（3.6 未实测） |
| 辅助 | Lombok | 1.18.32 |

> 依赖治理说明：本版本升级了 Spring Boot 2.7.18，并对 fastjson、SnakeYAML、Tomcat、Logback、MySQL Connector、POI 做了有限升级；Jackson 2.13.5、Spring 5.3.31、Spring Boot 2.7.18 与 Tomcat 9.0.95 仍有残余安全公告，未在 Spring Boot 2.7 体系内强行升级。

未使用 Spring Security、消息队列、Docker 或前端框架；仓库内没有可运行的自动化测试。

---

## 三、项目结构

```text
mealhub-platform/
├── pom.xml
├── README.md
├── mealhub-common/
│   └── src/main/java/com/mealhub/
│       ├── constant/     # 常量
│       ├── context/      # BaseContext（ThreadLocal）
│       ├── enumeration/  # 操作类型枚举
│       ├── exception/    # 业务异常体系
│       ├── json/         # Jackson 时间序列化
│       ├── properties/   # JWT / OSS / 微信配置属性
│       ├── result/       # Result / PageResult
│       └── utils/        # JWT、OSS、HTTP、雪花 ID、订单号等
├── mealhub-pojo/
│   └── src/main/java/com/mealhub/
│       ├── dto/
│       ├── entity/
│       └── vo/
└── mealhub-server/
    ├── src/main/java/com/mealhub/
    │   ├── annotation/   # @AutoFill
    │   ├── aspect/       # 公共字段切面
    │   ├── component/    # 订单超时延迟队列
    │   ├── config/       # MVC、Redis、OSS、WebSocket、雪花 ID
    │   ├── controller/   # admin / user
    │   ├── handler/      # 全局异常处理
    │   ├── interceptor/  # JWT 拦截器
    │   ├── mapper/       # MyBatis Mapper 接口
    │   ├── service/      # 业务接口与实现
    │   ├── task/         # 订单定时任务
    │   └── websocket/    # 来单/催单通知
    └── src/main/resources/
        ├── application.yml
        ├── application-dev.yml
        ├── db/schema.sql
        ├── db/data.sql
        └── mapper/*.xml
```

本地 `application-local.yml` 建议放在**仓库外**，不要放入 `src/main/resources`；具体加载方式见下一节。

---

## 四、环境要求

| 组件 | 要求 | 说明 |
| --- | --- | --- |
| JDK | **编译目标 Java 9；实测 21.0.4** | `mealhub-server` 配置 `source/target 9`，JDK 8 无法运行；JDK 9/11/17 未分别实测 |
| Maven | **实测 3.9.4** | 多模块构建；3.6 未实测 |
| MySQL | 8.0（实测 8.0.42） | 字符集 `utf8mb4`，需要创建 `mealhub` 库 |
| Redis | 本地实例（服务端版本未记录） | 缓存、店铺状态、订单超时 ZSet、订单号防重 |
| 操作系统 | Windows / Linux / macOS | 示例命令以 Windows PowerShell 为主 |

---

## 五、快速启动

### 1. 克隆仓库

```bash
git clone https://github.com/yanghaohao677-afk/mealhub-platform.git
cd mealhub-platform
```

### 2. 创建数据库并导入数据

`schema.sql` 会创建 `mealhub` 数据库和 11 张表；`data.sql` 会导入演示种子数据（6 张无隐私表）。

```bash
mysql -uroot -p < mealhub-server/src/main/resources/db/schema.sql
mysql -uroot -p < mealhub-server/src/main/resources/db/data.sql
```

种子数据包含：1 个管理员、10 个分类、27 个菜品、19 条口味、2 个套餐、10 条套餐明细。`user`、`address_book`、`orders`、`order_detail`、`shopping_cart` 不在种子数据中，首次运行后由业务产生。

### 3. 创建仓库外的本地配置

不要把真实密码写进 `src/main/resources`。在仓库外新建 `application-local.yml`，例如 `D:/mealhub-local-config/application-local.yml`：

```yaml
mealhub:
  datasource:
    driver-class-name: com.mysql.cj.jdbc.Driver
    host: localhost
    port: 3306
    database: mealhub
    username: root
    password: <your-mysql-password>
  redis:
    host: localhost
    port: 6379
    password: <your-redis-password>
    database: 0
```

该文件只保存在本机，不进入 Git；Maven 构建也会排除 `src/main/resources/application-local.yml`，避免误打包。

### 4. 配置 JWT 密钥

管理端和用户端密钥分别通过环境变量注入，**HS256 要求至少 32 字节**；缺失或过短时应用会拒绝启动。

PowerShell：

```powershell
$env:MEALHUB_JWT_ADMIN_SECRET_KEY = '<at-least-32-bytes-admin-secret>'
$env:MEALHUB_JWT_USER_SECRET_KEY  = '<at-least-32-bytes-user-secret>'
```

Bash：

```bash
export MEALHUB_JWT_ADMIN_SECRET_KEY='<at-least-32-bytes-admin-secret>'
export MEALHUB_JWT_USER_SECRET_KEY='<at-least-32-bytes-user-secret>'
```

不要把真实密钥提交到仓库；本地配置文件和密钥只保留在本机环境。

### 5. 构建与启动

```bash
mvn -B clean package
```

PowerShell（外部配置使用绝对路径）：

```powershell
java -jar mealhub-server/target/mealhub-server-1.0.0-SNAPSHOT.jar `
  --spring.config.additional-location=file:D:/mealhub-local-config/application-local.yml
```

Bash：

```bash
java -jar mealhub-server/target/mealhub-server-1.0.0-SNAPSHOT.jar \
  --spring.config.additional-location=file:/opt/mealhub-local-config/application-local.yml
```

也可以不写外部文件，改用环境变量提供数据库和 Redis 配置：

```powershell
$env:MEALHUB_DB_PASSWORD = '<your-mysql-password>'
$env:MEALHUB_REDIS_PASSWORD = '<your-redis-password>'
```

默认 profile 为 `dev`；外部文件通过 `spring.config.additional-location` 加载，不需要把配置复制到项目资源目录。

### 6. IntelliJ IDEA 配置

运行 `com.mealhub.MealHubApplication` 时：

- **Program arguments**：
  `--spring.config.additional-location=file:D:/mealhub-local-config/application-local.yml`
- 或 **VM options**：
  `-Dspring.config.additional-location=file:D:/mealhub-local-config/application-local.yml`
- **Environment variables**：
  `MEALHUB_JWT_ADMIN_SECRET_KEY=...;MEALHUB_JWT_USER_SECRET_KEY=...`

### 7. 访问接口文档

启动成功后：

- 服务地址：`http://localhost:8080`
- Knife4j 文档：`http://localhost:8080/doc.html`
- 文档分组：「管理端接口」「用户端接口」

管理端演示账号：`admin` / `123456`（由 `data.sql` 内置，密码以 MD5 存储；正式部署前应修改）。用户端在没有真实小程序时，可设置 `MEALHUB_WECHAT_MOCK_LOGIN=true` 使用 mock 登录。

### 8. 配置项概览

所有配置都以 `mealhub.*` 为前缀，环境变量以 `MEALHUB_*` 命名。常用项：

| 配置 | 环境变量 | 必填 | 说明 |
| --- | --- | --- | --- |
| 数据库 | `MEALHUB_DB_HOST` / `MEALHUB_DB_PORT` / `MEALHUB_DB_NAME` / `MEALHUB_DB_USER` / `MEALHUB_DB_PASSWORD` | 密码必填 | 默认 `localhost:3306/mealhub` |
| Redis | `MEALHUB_REDIS_HOST` / `MEALHUB_REDIS_PORT` / `MEALHUB_REDIS_DB` / `MEALHUB_REDIS_PASSWORD` | 视 Redis 配置 | 默认 `localhost:6379/0` |
| JWT | `MEALHUB_JWT_ADMIN_SECRET_KEY` / `MEALHUB_JWT_USER_SECRET_KEY` | **是** | HS256，至少 32 字节 |
| OSS | `MEALHUB_OSS_ENDPOINT` / `MEALHUB_OSS_BUCKET` / `MEALHUB_OSS_AK_ID` / `MEALHUB_OSS_AK_SECRET` | 仅上传需要 | 图片上传到阿里云 OSS |
| 微信登录 | `MEALHUB_WECHAT_APPID` / `MEALHUB_WECHAT_SECRET` / `MEALHUB_WECHAT_MOCK_LOGIN` | 按需 | 无小程序时使用 mock |
| 微信支付 | `MEALHUB_WECHAT_MCHID` / `MEALHUB_WECHAT_MCH_SERIAL_NO` / `MEALHUB_WECHAT_API_V3_KEY` / `MEALHUB_WECHAT_PRIVATE_KEY_PATH` / `MEALHUB_WECHAT_PAY_CERT_PATH` / `MEALHUB_WECHAT_NOTIFY_URL` / `MEALHUB_WECHAT_REFUND_NOTIFY_URL` | 否 | 当前支付为 mock，不需要真实商户号 |
| 百度地图 | `MEALHUB_BAIDU_AK` | 否 | 用于配送范围校验；留空时跳过 |

完整占位符见 `mealhub-server/src/main/resources/application-dev.yml`。

---

## 六、已知限制

1. **支付是模拟链路。** `PUT /user/order/payment` 不会发起真实微信支付，而是直接调用支付成功逻辑将订单置为「已支付待接单」。商户号、APIv3 密钥、证书等支付配置为空不影响当前功能。
2. **C 端微信登录需要真实小程序。** 没有 `appid` / `secret` / 有效 `code` 时，请设置 `MEALHUB_WECHAT_MOCK_LOGIN=true` 使用 mock 登录；生产环境必须保持 `false`。
3. **下单未校验店铺营业状态/营业时间。** 当前服务端接受下单请求时不读取 `SHOP_STATUS`，营业状态仅由管理端设置、用户端查询。
4. **未配置百度地图 AK 时跳过配送范围校验。** `checkOutOfRange` 依赖百度地理编码与路线规划接口；无 AK 时只打印警告并继续下单。
5. **部分菜品图片是外部死链。** 演示数据里大部分 `dish.image` 指向课程组 OSS 桶 `sky-itcast`，该桶已关闭匿名访问；图片显示为空属于外部资源问题。仓库未替换这些外部 URL。
6. **仓库不含前端。** 课程配套的 Vue 管理端与微信小程序未纳入本仓库，调试请使用 `/doc.html` 或 curl/Postman。
7. **没有自动化测试。** 仓库未纳入可运行的单元测试/集成测试；当前验证以构建、启动和接口冒烟为主。
8. **JWT 暂不支持吊销。** 退出登录为空实现，禁用员工后旧 token 仍可使用至过期；token 过期时间为 2 小时。

---

## 七、项目来源与致谢

本项目基于黑马程序员《苍穹外卖》课程的业务需求、页面原型与示例数据进行学习和二次实现，**不是从零独立研发**。当前仓库为独立迁移后的 MealHub 工程，后续完成了以下工程化调整：

- Maven 坐标、模块目录与 Java 包名迁移（`com.mealhub`）
- 配置前缀与环境变量统一为 `mealhub.*` / `MEALHUB_*`
- JWT 默认密钥移除、HS256 密钥启动校验
- 数据库名迁移到独立的 `mealhub` 库
- 本地配置移出 Maven 资源目录、敏感日志清理
- 接口文档与项目文案整理

感谢黑马程序员《苍穹外卖》课程及相关学习资料、示例数据的提供者。

本仓库暂未添加 MIT、Apache 等开源许可证；如需引用、复用或分发，请遵循原课程资料及相关权利方的要求。

---

## 八、后续计划

以下为尚未完成、计划开展的工作，不代表当前已实现：

- 建立自动化测试体系（单元测试、集成测试、CI）
- 修复 `@AutoFill` 切点与实现包不匹配的问题，恢复审计字段自动填充
- 增加 JWT 吊销机制（token 版本号/黑名单、退出登录失效）
- 多实例部署下的雪花 ID `worker-id` / `datacenter-id` 配置与冲突检测
- 真实微信支付/退款/回调与对账流程
- 缓存一致性、订单并发与报表查询性能的持续优化
- 业务模块的持续重构与代码质量治理
