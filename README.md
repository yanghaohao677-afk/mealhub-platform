# 苍穹外卖（sky-take-out）

基于黑马程序员《苍穹外卖》课程需求实现的外卖点餐平台**后端服务**（Spring Boot 多模块）。在课程基础上自主完成了缓存一致性、并发控制、审计字段自动填充、配置安全加固等改造。

- 技术栈：Spring Boot 2.7.3 + MyBatis + Druid + Spring Data Redis + PageHelper + knife4j + Apache POI + 阿里云 OSS
- 数据库：MySQL 8.0，Redis 5+
- 仓库只包含**后端**，不含小程序端与 Web 管理端前端代码

---

## 一、环境要求

| 组件 | 版本要求 | 说明 |
| --- | --- | --- |
| JDK | **9 及以上**（实测 JDK 21.0.4 可编译可运行） | `mealhub-server` 的 `maven-compiler-plugin` 配置为 `source/target 9`，字节码 major version 53，**JDK 8 无法运行** |
| Maven | 3.6+ | 实测 3.9.4 |
| MySQL | 8.0 | 字符集 `utf8mb4` |
| Redis | 5+ | 用于缓存、购物车会话外数据、订单超时延迟队列 |

---

## 二、快速开始

### 1. 建库并导入演示数据

```bash
mysql -uroot -p < mealhub-server/src/main/resources/db/schema.sql
mysql -uroot -p < mealhub-server/src/main/resources/db/data.sql
```

- `schema.sql`：创建库 `mealhub` 及 11 张表（`employee`、`category`、`dish`、`dish_flavor`、`setmeal`、`setmeal_dish`、`shopping_cart`、`address_book`、`user`、`orders`、`order_detail`），已为唯一索引（`category.name` / `dish.name` / `setmeal.name` / `employee.username` / `orders.number`）和 `idx_status_order_time` 建好。
- `data.sql`：灌入演示数据 —— 1 个管理员账号、10 个分类、27 个菜品、19 条口味（已剔除引用不存在菜品的孤儿口味）、2 个套餐及 10 条套餐明细。

想建到别的库名下，把两个文件里的 `mealhub` 全局替换即可，或通过环境变量 `MEALHUB_DB_NAME` 覆盖。

### 2. 配置数据库与 Redis 密码

服务的所有敏感配置都走环境变量，`application-dev.yml` 中只有占位符，**仓库内不含任何明文口令**。最少需要设置两个：

```bash
export MEALHUB_DB_PASSWORD=你的MySQL密码
export MEALHUB_REDIS_PASSWORD=你的Redis密码
```

Windows PowerShell：

```powershell
$env:MEALHUB_DB_PASSWORD='你的MySQL密码'
$env:MEALHUB_REDIS_PASSWORD='你的Redis密码'
```

> 不想用环境变量：在本机新建 `application-local.yml`，建议放在仓库外（例如 `../mealhub-local-config/application-local.yml`），照 `application-dev.yml` 的结构写入真实值；启动时通过 `--spring.config.additional-location=file:/绝对路径/application-local.yml` 加载。该文件不会入库，Maven 构建也会排除 `src/main/resources/application-local.yml`。

### 3. 构建与启动

```bash
mvn -B -DskipTests package
java -jar mealhub-server/target/mealhub-server-1.0.0-SNAPSHOT.jar
```

或直接在 IDE 中运行 `com.mealhub.MealHubApplication`（默认 profile 为 `dev`）。

启动成功后：

- 服务地址：`http://localhost:8080`
- 接口文档：`http://localhost:8080/doc.html`（knife4j，分「管理端接口」「用户端接口」两组）

### 4. 登录

| 端 | 账号 | 说明 |
| --- | --- | --- |
| B 端 `POST /admin/employee/login` | `admin` / `123456` | `data.sql` 内置。密码以 MD5 存储，与 `PasswordConstant` 及登录校验逻辑一致 |
| C 端 `POST /user/user/login` | 需设置 `MEALHUB_WECHAT_MOCK_LOGIN=true` | 见「已知限制」 |

---

## 三、配置体系说明

```
application.yml            主配置：端口、profile 激活、Druid/Redis 装配、JWT、OSS、微信、店铺地址
 └── active: dev           引用 ${mealhub.*} 占位符，值由下面的 dev.yml 提供
application-dev.yml        环境配置（入库）：全部为 ${ENV_VAR:默认值} 形式，无任何明文密钥
application-local.yml      本地真实值（建议放仓库外，用 --spring.config.additional-location 加载；不入库）
```

所有占位符都带默认值或空默认值：

- 非敏感项给的是可用默认值（`${MEALHUB_DB_HOST:localhost}`、`${MEALHUB_DB_PORT:3306}`）；
- 敏感项给的是**空默认值**（`${MEALHUB_DB_PASSWORD:}`）。这样未配置时占位符仍可解析，服务能正常启动，直到真正访问数据库才报 `Access denied`，而不会抛 `Could not resolve placeholder` 导致启动失败。

### 环境变量清单

| 分组 | 变量 | 默认值 | 是否必填 |
| --- | --- | --- | --- |
| MySQL | `MEALHUB_DB_HOST` / `MEALHUB_DB_PORT` / `MEALHUB_DB_NAME` / `MEALHUB_DB_USER` | `localhost` / `3306` / `mealhub` / `root` | 否 |
| MySQL | `MEALHUB_DB_PASSWORD` | 空 | **是**（否则连不上库） |
| Redis | `MEALHUB_REDIS_HOST` / `MEALHUB_REDIS_PORT` / `MEALHUB_REDIS_DB` | `localhost` / `6379` / `0` | 否 |
| Redis | `MEALHUB_REDIS_PASSWORD` | 空 | 视本地 Redis 配置 |
| JWT | `MEALHUB_JWT_ADMIN_SECRET_KEY` / `MEALHUB_JWT_USER_SECRET_KEY` | 无 | **是**（HS256 要求至少 32 字节，缺失或过短将拒绝启动） |
| 阿里云 OSS | `MEALHUB_OSS_ENDPOINT` / `MEALHUB_OSS_BUCKET` | `oss-cn-beijing.aliyuncs.com` / `sky-take-out-v2-img` | 换自己的桶时覆盖 |
| 阿里云 OSS | `MEALHUB_OSS_AK_ID` / `MEALHUB_OSS_AK_SECRET` | 空 | 仅文件上传接口需要 |
| 微信小程序 | `MEALHUB_WECHAT_APPID` / `MEALHUB_WECHAT_SECRET` | 空 | 仅真实微信登录需要 |
| 微信登录演示 | `MEALHUB_WECHAT_MOCK_LOGIN` | `false` | 无小程序时设为 `true` |
| 微信支付商户 | `MEALHUB_WECHAT_MCHID` / `MEALHUB_WECHAT_MCH_SERIAL_NO` / `MEALHUB_WECHAT_API_V3_KEY` / `MEALHUB_WECHAT_PRIVATE_KEY_PATH` / `MEALHUB_WECHAT_PAY_CERT_PATH` / `MEALHUB_WECHAT_NOTIFY_URL` / `MEALHUB_WECHAT_REFUND_NOTIFY_URL` | 空 | 本仓库支付为 mock，无需配置 |
| 百度地图 | `MEALHUB_BAIDU_AK` | 空 | 用于下单时的配送范围校验；**留空时自动跳过该校验**（见「已知限制」），部署时需配置 |

---

## 四、功能模块

**B 端（`/admin/**`，JWT 拦截器校验 `token`）**

- `EmployeeController`：登录、退出、员工增删改查、启用禁用、密码修改
- `CategoryController`：分类的增删改查、分页、启用禁用
- `DishController`：菜品新增（`dish` + `dish_flavor` 双表事务）、分页、详情、修改、起售停售、批量删除、按分类查菜品
- `SetmealController`：套餐新增/修改（关联菜品明细）、分页、批量删除、起售停售
- `ShopController`：店铺营业状态开关
- `OrderController`：订单条件搜索 `conditionSearch`、状态统计 `statistics`、详情 `details`、接单 `confirm` / 拒单 `rejection`、取消 `cancel`、派送 `delivery`、完成 `complete`
- `WorkSpaceController`：运营数据 `businessData`（营业额/有效订单/完成率/客单价/新增用户）、菜品与套餐销售总览 `overviewDishes`/`overviewSetmeals`、订单总览 `overviewOrders`
- `ReportController`：营业额 `turnoverStatistics`、用户统计 `userStatistics`、订单统计 `ordersStatistics`、销量 Top10 `top10`，以及基于 POI 动态生成 Excel 报表 `export`（内存构造 `XSSFWorkbook`，不依赖模板文件）
- `CommonController`：文件上传到阿里云 OSS

**C 端（`/user/**`，JWT 拦截器校验 `authentication`）**

- `UserController`：微信小程序登录（`jscode2session`）
- `CategoryController` / `DishController` / `SetmealController`：分类、菜品（含口味）、套餐查询，走 Redis 缓存
- `AddressBookController`：收货地址簿增删改查、默认地址
- `ShoppingCartController`：购物车加入、查询、清空、按口味/套餐唯一约束合并数量
- `OrderController`：下单（校验配送范围与营业时间）、支付、取消、再来一单、订单明细、催单
- `ShopController`：店铺营业状态查询

**基础设施**

- `aspect`：AOP 自动填充公共字段（`create_time`/`update_time`/`create_user`/`update_user`）
- `handler`：全局异常处理，业务异常统一继承 `BaseException`
- `websocket`：来单提醒与催单提醒（管理员端 WebSocket）
- `task`：订单超时处理双机制 —— `OrderTimeoutDelayQueue`（Redis ZSet 延迟队列，每 5 秒轮询到期订单）+ `OrderTask` 定时兜底（每分钟处理支付超时、每天 1 点处理派送中订单）
- `config`：消息转换器（`JacksonObjectMapper`，解决 `LocalDateTime` 序列化为数组）、Redis、OSS、雪花 ID、拦截器注册

---

## 五、已知限制（务必阅读）

1. **支付是模拟链路。** 前端调用 `PUT /user/order/payment` 后，后端不发起真实微信支付，而是直接同步调用 `paySuccess` 将订单置为「已支付待接单」。因此微信支付商户号、APIv3 密钥、证书等配置为空**不影响任何功能**，也不需要真实商户号。
2. **C 端微信登录需要真实小程序。** `jscode2session` 要求已认证的小程序 `appid` + `secret`，且 `code` 只能由微信端签发。无上述条件时请设置 `MEALHUB_WECHAT_MOCK_LOGIN=true`：服务会跳过微信调用，按传入的 `code` 派生一个稳定 openid（同一 `code` 复用同一用户），从而可以完整跑通「登录 → 加购物车 → 下单 → B 端接单」链路。生产环境必须保持 `false`。
3. **菜品图片有 24 张是死链。** 演示数据里大部分 `dish.image` 指向课程组的 OSS 桶 `sky-itcast`，该桶已关闭匿名访问（实测 `HTTP 403`），列表页图片会显示空白；另有 4 张指向作者自建桶（实测 `HTTP 200`，可匿名取但不可列桶）。需要完整图片请自行上传到自己的桶并替换 URL。
4. **文件上传接口需要自己的 OSS 凭证。** `POST /admin/common/upload` 在未配置 `MEALHUB_OSS_AK_ID/MEALHUB_OSS_AK_SECRET` 时会失败。上传失败已做了契约校验，不会再误报成功。
5. **仓库不含前端。** 课程配套的管理端（Vue + Element）与小程序端未纳入本仓库，调试请用 `/doc.html` 或 curl/Postman。
6. **单元测试未入库。** 本地 `src/test` 下的测试类直连真实 Redis/OSS/外网，不适合作为 CI 用例，故按 `.gitignore` 规则未纳入版本控制。
7. **JWT 密钥必须显式配置。** 管理端与用户端密钥分别通过 `MEALHUB_JWT_ADMIN_SECRET_KEY` / `MEALHUB_JWT_USER_SECRET_KEY` 注入，长度至少 32 字节；未配置或长度不足时应用会拒绝启动，仓库内不再提供任何默认密钥。
8. **未配置百度地图 AK 时不校验配送范围。** `checkOutOfRange` 依赖百度地理编码与路线规划接口；无 AK 时下单会因地址解析失败而报错，因此当 `MEALHUB_BAIDU_AK` 为空时服务会打印警告并跳过配送范围校验。生产环境必须配置该 AK，否则超出范围的地址也能下单。
9. **分页参数名是 `page` / `pageSize`。** 课程原版部分接口用的是 `limit`，本仓库统一为 `pageSize`。`CategoryPageQueryDTO` 的 `page`/`pageSize` 已给默认值（1 / 10），未显式传参时按默认分页返回，不会再因 `Integer` 拆箱抛 NPE。调试分页接口时建议仍显式带上 `page` 与 `pageSize`。

---

## 六、目录结构

```
sky-take-out/
├── mealhub-common/     通用层：常量、异常体系、Result/PageResult、JSON 与 JWT 工具、OSS/微信属性类
├── mealhub-pojo/       实体层：entity / dto / vo
├── mealhub-server/     启动层：controller(admin|user) / service / mapper / config / aspect / task / websocket
│   └── src/main/resources/
│       ├── application.yml
│       ├── application-dev.yml       占位符模板，可入库
│       ├── db/schema.sql             11 张表 DDL
│       ├── db/data.sql               演示数据（不含任何用户隐私表）
│       └── mapper/*.xml
└── .gitignore
```

## 七、许可与声明

本项目为个人学习成果，业务需求、页面原型与部分示例数据源自黑马程序员《苍穹外卖》课程；代码实现、缓存策略、并发与事务处理、异常体系及安全配置为自主编写与改造。仅供学习参考。
