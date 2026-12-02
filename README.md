# 图书管理系统 Library System

基于 **Spring Boot 3.5 + MyBatis-Plus + MySQL 8** 的图书借阅管理系统后端，提供图书维护、读者管理、借书还书等 RESTful 接口。

## 技术栈

| 分类 | 选型 |
|---|---|
| 运行环境 | JDK 21 |
| 框架 | Spring Boot 3.5.16（Spring Framework 6） |
| ORM | MyBatis-Plus 3.5.12（含分页插件、逻辑删除） |
| 数据库 | MySQL 8.0 |
| 校验 | Jakarta Validation（`@Valid` + 全局异常处理） |
| 接口文档 | springdoc-openapi 2.10.1（Swagger UI） |
| 认证 | JWT（jjwt 0.12.6，HS256）+ BCrypt（spring-security-crypto） |
| 测试 | JUnit 5 + Mockito |
| 构建 | Maven（使用 `mvnw` 包装器，无需本地安装） |

> 为什么不用 Spring Boot 4.x：4.x 基于 Spring Framework 7，MyBatis-Plus、Knife4j 等生态尚未完全跟进，3.5.x 是企业当前主流版本。
> 为什么 MyBatis-Plus 用 3.5.12 而非最新版：3.5.19 将 `IService` 移到了新的包路径，与主流文档/教程不一致；3.5.12 的 `com.baomidou.mybatisplus.extension.service.IService` 是通用写法。

## 功能

- **图书管理**：分页 + 条件查询（书名模糊 / 分类精确）、详情、新增、修改、删除（逻辑删除）
- **读者管理**：分页 + 关键字（姓名/证号）查询、详情、新增、修改、删除；证号查重穿透逻辑删除，有未还图书不允许删除
- **借书**：校验读者状态、库存、重复借阅，扣减库存并生成借阅记录
- **还书**：更新记录状态、回补库存
- **续借**：借阅中且未逾期的记录，应还时间在原到期日基础上顺延 30 天；每笔最多 1 次，已逾期须先归还
- **借阅记录**：按读者、状态分页查询，每条记录带书名、读者名、逾期标记与剩余天数
- **逾期计算**：未还记录按当前时间、已还记录按实际归还时间判定；不足一天按一天计；提供逾期列表与逾期数量统计
- **统一响应**：`Result<T>`（code / message / data）
- **全局异常**：业务异常、参数校验异常、兜底异常统一处理
- **参数校验**：`@Valid` + 注解约束，拒绝非法入参
- **登录鉴权**：JWT（HS256）+ 拦截器；密码 BCrypt 加密存储，登录失败不区分「账号不存在」和「密码错误」
- **角色权限**：管理员管书管人看全部；读者只能看自己的借阅、借书、还书、续借，越权返回 403
- **密码管理**：读者可自助改密码（需验旧密码），管理员可把读者密码重置回初始值
- **前端页面**：单文件 HTML（无构建、无依赖），图书 / 读者 / 借阅三个模块，含登录页、搜索、分页、新增编辑弹窗、逾期高亮、还书续借

## 数据库设计

数据库名：`library`，字符集 `utf8mb4`。建表脚本见 [`sql/schema.sql`](sql/schema.sql)。

### book 图书表

| 字段 | 类型 | 说明 |
|---|---|---|
| id | bigint | 主键，自增 |
| isbn | varchar(20) | ISBN，唯一索引 |
| title | varchar(100) | 书名 |
| author | varchar(50) | 作者 |
| publisher | varchar(100) | 出版社 |
| category | varchar(50) | 分类 |
| total_stock | int | 馆藏总量 |
| available_stock | int | 可借数量 |
| create_time / update_time | datetime | 创建 / 更新时间 |
| deleted | tinyint | 逻辑删除标记，0 正常 1 删除 |

### reader 读者表

| 字段 | 类型 | 说明 |
|---|---|---|
| id | bigint | 主键 |
| reader_no | varchar(20) | 读者证号，唯一索引 |
| name | varchar(50) | 姓名 |
| phone / email | varchar | 联系方式 |
| status | tinyint | 1 正常 0 禁用 |
| deleted | tinyint | 逻辑删除 |

### borrow_record 借阅记录表

| 字段 | 类型 | 说明 |
|---|---|---|
| id | bigint | 主键 |
| book_id | bigint | 图书 ID |
| reader_id | bigint | 读者 ID |
| borrow_time | datetime | 借出时间 |
| due_time | datetime | 应还时间（默认 30 天） |
| return_time | datetime | 实际归还时间 |
| status | tinyint | 0 借阅中 1 已归还 |

## 接口列表

统一响应格式：

```json
{ "code": 200, "message": "success", "data": {} }
```

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/auth/login` | 登录，body `{"username":"admin","password":"123456"}`，返回 JWT |
| GET | `/api/auth/me` | 当前登录用户（校验 token 是否有效） |
| GET | `/api/books` | 分页查询，参数 `pageNum` `pageSize` `title` `category` |
| GET | `/api/books/{id}` | 图书详情 |
| POST | `/api/books` | 新增图书 |
| PUT | `/api/books/{id}` | 修改图书 |
| DELETE | `/api/books/{id}` | 删除图书（逻辑删除） |
| GET | `/api/readers` | 读者分页查询，参数 `pageNum` `pageSize` `keyword` `status` |
| GET | `/api/readers/{id}` | 读者详情 |
| POST | `/api/readers` | 新增读者，`readerNo` `name` 必填，`phone` 校验手机号格式 |
| PUT | `/api/readers/{id}` | 修改读者 |
| DELETE | `/api/readers/{id}` | 删除读者（有未还图书时拒绝） |
| POST | `/api/borrows` | 借书，body `{"bookId":1,"readerId":1}` |
| PUT | `/api/borrows/{id}/return` | 还书 |
| PUT | `/api/borrows/{id}/renew` | 续借，应还时间顺延 30 天 |
| GET | `/api/borrows` | 借阅记录分页，参数 `readerId` `status` `overdueOnly`；返回含书名、读者名、`overdue` `overdueDays` `remainingDays` |
| GET | `/api/borrows/overdue/count` | 当前逾期未归还数量 |

完整请求示例见 [`http/api-test.http`](http/api-test.http)，IDEA 中可直接点击运行。

### 逾期规则

| 场景 | 判定 | 说明 |
|---|---|---|
| 未到期 | 不逾期 | 返回 `remainingDays` 剩余天数 |
| 正好到期那一刻 | 不逾期 | 只有严格晚于 `due_time` 才算逾期 |
| 逾期不足 1 天 | 记 1 天 | 图书馆通行计费规则，`ceil` 向上取整 |
| 已归还且按时 | 不逾期 | — |
| 已归还但超期 | 逾期，按**归还时间**算 | 不按当前时间算，否则逾期天数会随查询时间上涨 |

计算逻辑抽在 `common/OverdueCalculator`，纯函数、显式传入当前时间，因此可以脱离数据库构造任意时刻做边界单测（`OverdueCalculatorTest` 8 个用例）。

### 登录与权限

**账号（初始密码统一 `123456`）**

| 账号 | 角色 | 能做什么 |
|---|---|---|
| `admin` | 管理员 | 图书增删改、读者管理、查看全部借阅、代读者借书 |
| `R2024001` | 读者 | 借书、还书、续借，只能看自己的记录 |

**权限矩阵**

| 接口 | 管理员 | 读者 |
|---|---|---|
| `POST /api/auth/login` | 免登录 | 免登录 |
| `GET /api/books` | ✅ | ✅ |
| `POST/PUT/DELETE /api/books` | ✅ | ❌ 403 |
| `/api/readers/**` | ✅ | ❌ 403 |
| `GET /api/borrows` | 全部记录 | 只有自己的 |
| `POST /api/borrows` | 可指定任意读者 | 只能记在自己名下（`readerId` 取自 token） |
| `PUT /api/borrows/{id}/return`、`/renew` | 任意记录 | 只有自己的记录，否则 403 |
| `PUT /api/auth/password` | ✅ 改自己的 | ✅ 改自己的 |
| `PUT /api/readers/{id}/password/reset` | ✅ | ❌ 403 |

**密码管理**

| 场景 | 接口 | 说明 |
|---|---|---|
| 自己改密码 | `PUT /api/auth/password` | 必须提供当前密码；新密码 6~20 位，不能与旧密码相同 |
| 忘了密码 | 管理员点「重置密码」 | `PUT /api/readers/{id}/password/reset`，重置为 `123456` 并同时解锁账号 |

**关于「改完密码旧 token 还能不能用」**——这是 JWT 方案必被追问的点，如实说：

JWT 是无状态的，服务端不保存会话，所以**改密码不会让已签发的 token 立刻失效**，本系统里它在 7 天过期前依然可用。真要解决需要引入 token 版本号（`sys_user` 加 `token_version`，payload 带上，拦截器比对）或 Redis 黑名单，代价是每次请求多一次状态查询。课程设计阶段的取舍是：前端改完密码就强制退出重新登录，至少当前这台设备立刻重新验证；生产系统应补 token 版本号。

**读者账号联动**

读者和登录账号是一体的，管理员在页面上改读者资料，账号会跟着变：

| 操作 | 账号侧的行为 |
|---|---|
| 新增读者 | 自动开账号：账号 = 读者证号，初始密码 `123456`（BCrypt 存库） |
| 改读者证号 | 登录账号跟着改，旧证号立即失效 |
| 改读者姓名 | 显示名同步，登录后看到的就是新名字 |
| 禁用读者 | 账号一并禁用，登录提示「该账号已被禁用」 |
| 删除读者 | 账号一并逻辑删除，无法再登录 |
| 删了读者又加同证号 | 复活那条历史账号，不会撞 `uk_username` 唯一索引 |

读者和账号的写入放在同一个 `@Transactional` 里，只要一边失败就整体回滚，不会出现「读者建好了但没人能登录」。

**实现要点**

- `JwtUtil` 签发 HS256 token，payload 只放 `uid / username / name / role / readerId`，**不放密码**
- `AuthInterceptor` 拦 `/api/**`，登录接口放行；解析 `Authorization: Bearer <token>`，写入 `UserContext`（ThreadLocal），`afterCompletion` 必须 `clear()`，否则线程复用会串号
- 角色校验用 `@RequireRole(Role.ADMIN)` 注解，拦截器读注解统一判断，不在每个方法里写 if
- 读者借书时**忽略请求体里的 `readerId`**，一律用 token 里的身份——这是防越权的关键
- 登录失败统一返回「账号或密码错误」，避免通过错误信息枚举出哪些账号存在

### 续借规则

| 条件 | 结果 |
|---|---|
| 借阅中 · 未逾期 · 尚未续借过 | 允许，应还时间 = 原到期日 + 30 天 |
| 已逾期 | 拒绝，提示"已逾期 N 天，请先归还" |
| 已归还 | 拒绝，提示"无需续借" |
| 已续借过 1 次 | 拒绝，提示"最多续借 1 次" |
| 并发两次点击 | 只有一次成功，另一次"记录状态已变化，请刷新重试" |

**为什么从原到期日顺延，而不是从今天起算**：如果从今天起算，越早续借反而到期越早，对读者不公平；顺延保持借阅周期的连续性。

**并发怎么防**：`UPDATE ... WHERE id = ? AND renew_count = ?`，把续借次数当乐观锁版本号。两次请求同时到达时只有一次能匹配上原值，另一次影响行数为 0 被拒绝，不会出现"次数 +2、期限 +60 天"。

### 前端页面

`src/main/resources/static/index.html` 是单文件页面，由 Spring Boot 静态资源目录直接托管，**不需要 npm、不需要打包**，改完刷新浏览器即可。

- 纯原生 JS + `fetch`，没有框架依赖，断网也能跑
- 三个标签页：图书管理、读者管理、借阅管理
- 顶部统计卡片（馆藏 / 读者 / 当前逾期）点击可跳转对应模块
- 逾期记录红色徽章标出天数，还书时提示逾期情况
- 所有用户输入渲染前做 HTML 转义，避免 XSS

## 快速开始

### 1. 准备数据库

```bash
mysql -u root -p < sql/schema.sql
```

脚本会创建 `library` 库、三张表和 6 本示例图书、3 个示例读者。

### 2. 修改数据源

编辑 `src/main/resources/application.yml`：

```yaml
spring:
  datasource:
    url: jdbc:mysql://127.0.0.1:3306/library?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true
    username: root
    password: 你的密码
```

### 3. 启动

```bash
./mvnw spring-boot:run
```

或在 IDEA 中运行 `LibrarySystemApplication`。

### 配置项

数据库口令和 JWT 密钥都写成 `${环境变量:默认值}` 形式，本地不配环境变量也能直接跑。部署时用环境变量覆盖：

| 环境变量 | 默认值 | 说明 |
|---|---|---|
| `DB_HOST` / `DB_PORT` / `DB_NAME` | `127.0.0.1` / `3306` / `library` | 数据库地址 |
| `DB_USERNAME` / `DB_PASSWORD` | `root` / `123456` | 数据库账号 |
| `JWT_SECRET` | 内置演示串 | HS256 密钥，**线上必须换**，至少 32 字节 |
| `JWT_EXPIRE_HOURS` | `168` | token 有效期（小时） |

启动后打开 <http://localhost:8080/>，用 `admin / 123456` 登录管理端，或用 `R2024001 / 123456` 登录读者端。接口文档在 <http://localhost:8080/swagger-ui/index.html>。

### 4. 查看接口文档

启动后打开：

- Swagger UI：<http://localhost:8080/swagger-ui/index.html>
- OpenAPI JSON：<http://localhost:8080/v3/api-docs>

### 5. 跑测试

```bash
./mvnw test
```

## 项目结构

```
library-system
├── sql/schema.sql                      建表脚本 + 初始数据
├── http/api-test.http                  接口测试（IDEA HTTP Client）
├── src/main/resources/static/index.html  管理页面（纯 HTML + fetch，无构建）
├── src/main/java/com/chenshenghao/library
│   ├── LibrarySystemApplication.java   启动类
│   ├── common/                         统一返回体、业务异常、全局异常处理
│   ├── config/                         MyBatis-Plus 分页、跨域、响应字符集
│   ├── controller/                     BookController、BorrowController
│   ├── service/                        业务接口与实现
│   ├── mapper/                         MyBatis-Plus Mapper
│   ├── entity/                         book / reader / borrow_record 实体
│   └── dto/                            请求入参对象（带校验注解）
└── src/test/java/.../service            单元测试
```

## 关键设计

**1. 库存扣减的并发安全**

没有采用「先查库存再更新」的写法（并发下会超借），而是把判断和扣减压到一条 SQL 里：

```sql
UPDATE book SET available_stock = available_stock - 1
WHERE id = #{bookId} AND available_stock > 0 AND deleted = 0
```

通过**影响行数**判断结果：返回 0 即库存不足。两人同时借最后一本，只有一个能成功。

**2. 借还书事务一致性**

`@Transactional(rollbackFor = Exception.class)` 包住「扣库存 + 写记录」，任一步失败整体回滚，避免库存与记录不一致。

**3. 业务边界**

- ISBN 唯一（应用层查重 + 数据库唯一索引兜底）
- 同一读者不能重复借同一本未归还的书
- 已归还的记录不能再次归还
- 有未归还记录的图书不允许删除
- 修改馆藏总量时，可借数量重新计算为「新总量 - 已借出数量」，不允许小于已借出数量

**4. 逻辑删除**

`book`、`reader` 使用 `deleted` 字段 + `@TableLogic`，删除只置标记位，MyBatis-Plus 自动为所有查询拼接 `deleted = 0`。

**5. 中文乱码处理**

Spring 6 的 Jackson 转换器按规范不写 `charset`，响应头为 `application/json`，Chrome 会按本地编码（GBK）猜测，导致中文乱码。通过 `CharsetResponseFilter` 包装 `HttpServletResponse`，对 JSON 响应强制追加 `charset=UTF-8`。

**6. 为什么没用 Knife4j**

初版集成的是 Knife4j 4.5.0，但它在 Spring Boot 3.5 上抛 `NoSuchMethodError: SpringDocConfigProperties.getGroupConfigs()`——Knife4j 4.5.0 编译时依赖旧版 springdoc API，而 Boot 3.5 必须用 springdoc 2.10.x，方法签名已变。最终改用官方 springdoc + Swagger UI，功能完全覆盖。

## TODO

- [x] 读者 CRUD 接口
- [x] 逾期计算（逾期列表 + 逾期统计 + 还书时返回逾期天数）
- [x] 借阅续借（每笔限 1 次，乐观锁防并发重复续借）
- [x] JWT 登录鉴权 + 管理员/读者双角色
- [x] 前端页面（`static/index.html`，访问根路径即可）
