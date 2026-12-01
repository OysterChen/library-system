# AI 辅助开发记录

> 本项目全程使用 AI 辅助开发（代码生成、报错分析、方案对比）。
> 这份文档记录的不是"我用了 AI"，而是**在 AI 给出的方案里，我怎么判断哪个能用、哪个是错的**。
>
> 一句话立场：AI 能写代码，但**它不知道你的环境、你的版本、你的数据**。判断权必须在人手里。

## 目录

- [案例 1：技术栈版本选型——为什么不用 Spring Boot 4.x](#案例-1技术栈版本选型为什么不用-spring-boot-4x)
- [案例 2：MyBatis-Plus 包路径变更——AI 第一次给错了](#案例-2mybatis-plus-包路径变更ai-第一次给错了)
- [案例 3：中文乱码——连续两次修复无效后怎么定位](#案例-3中文乱码连续两次修复无效后怎么定位)
- [案例 4：改了代码没生效——最贵的 40 分钟](#案例-4改了代码没生效最贵的-40-分钟)
- [案例 5：Knife4j 二进制不兼容](#案例-5knife4j-二进制不兼容)
- [我的 AI 使用原则](#我的-ai-使用原则)

---

## 案例 1：技术栈版本选型——为什么不用 Spring Boot 4.x

### 问题

用 Spring Initializr 生成工程，习惯性指定 Spring Boot 3.5.16，接口直接拒绝：

```json
{"status":400,"message":"Invalid Spring Boot version '3.5.16',
 Spring Boot compatibility range is >=4.0.0"}
```

Spring Initializr 官方已经不再生成 3.x 工程了，默认是 4.2.0。

### 我的提问

> Spring Boot 4.2 和 3.5 做课程设计该怎么选？

### AI 给的方案

两条路：
1. 用 4.2 的最新特性，享受长期支持；
2. 降级到 3.5.x，改 `pom.xml` 的 parent 版本。

AI 倾向推荐"用最新版"。

### 我的判断

没有采纳"用最新版"，理由三条：

1. **依赖生态**：本项目依赖 MyBatis-Plus、Knife4j 这类第三方库。Spring Boot 4 基于 Spring Framework 7，生态跟进有滞后，容易踩到"框架升级了但依赖不兼容"的坑（后来案例 5 就真的踩到了）。
2. **排错资料量**：遇到问题要搜解决方案，3.5.x 的搜索结果远多于 4.x。3.5 是 3.x 最后一个维护版本，不是"老版本"，是"稳定版本"。
3. **就业相关性**：企业主力是 3.x，简历写 4.2 反而可能被问"你为什么不选稳定版"。

**做法**：Initializr 生成 4.2 的骨架（拿到 `mvnw` 和目录结构），再把 `pom.xml` 的 parent 改成 3.5.16，并把 Boot 4 改名的依赖换回 3.5 的名字——注意 `spring-boot-starter-webmvc` 在 3.5 里叫 `spring-boot-starter-web`，这是 Boot 4 才做的拆分。

### 沉淀

**版本选型不是"越新越好"，是"生态 + 资料 + 就业"的综合判断。** AI 不知道你后面要用什么库，这个决定只能自己做。

---

## 案例 2：MyBatis-Plus 包路径变更——AI 第一次给错了

### 问题

代码里 `com.baomidou.mybatisplus.extension.service.IService` 编译报错：

```
程序包 com.baomidou.mybatisplus.extension.service 不存在
符号: 类 IService
```

### 我的提问

> MyBatis-Plus 3.5.19 里 IService 找不到符号，什么原因？

### AI 给的方案

第一轮答案：**"3.5.9 之后模块拆分，IService 在 `mybatis-plus-extension` 里，加这个依赖就行。"**

### 我的判断

看着很合理，加了依赖，**编译依然失败**。

于是我没有继续问 AI，而是自己去验证——**解开 jar 看里面到底有没有这个类**：

```bash
unzip -l ~/.m2/repository/com/baomidou/mybatis-plus-extension/3.5.19/*.jar | grep -i service
```

结果是：**空的**。然后遍历所有 3.5.19 的 jar：

```bash
for j in ~/.m2/repository/com/baomidou/*/3.5.19/*.jar; do
  echo "[$j]"; unzip -l "$j" | grep -c "IService.class"
done
```

发现 `IService` 在 `mybatis-plus-spring` 里，包名变成了：

```
com.baomidou.mybatisplus.spring.service.IService
```

也就是说 AI 说的"模块拆分"方向对了，但**具体包名是错的**——它按旧知识回答的。

### 最终方案

没有去改 import（那样能跑通），而是**整个降级到 MyBatis-Plus 3.5.12**。理由：

- 网上 99% 的教程、以及任何 AI 生成的 MyBatis-Plus 代码，用的都是 `extension.service.IService`；
- 如果坚持用 3.5.19，我以后每贴一段 AI 代码都要手改 import，属于给自己制造摩擦；
- 3.5.12 功能完全够用。

### 沉淀

1. **AI 说"加个依赖就行"时，要去 jar 里验证类到底在哪**，不能只信文字。
2. 选版本要算"一致性成本"：不是最先进的版本最好，是**和你的资料库、AI 输出习惯对齐**的版本最好。

---

## 案例 3：中文乱码——连续两次修复无效后怎么定位

### 现象

接口 `/api/books` 在浏览器里返回：

```json
{"title":"鎏茶","author":"鍙搁┈杩?"}
```

预期是 `史记`、`司马迁`。典型的 UTF-8 字节被按 GBK 解码。

### 第一步：先判断是"存错了"还是"显示错了"

这一步最关键。没有直接改代码，而是分两头查：

```bash
# 数据库里到底存的是什么
mysql -e "select title, hex(title) from book where id=6;"
# 结果：史记    E58FB2E8AEB0
```

`E58FB2 E8AEB0` 正是"史记"的 UTF-8 编码。**数据库没问题。**

再用 curl 看原始响应（curl 不做编码猜测）：

```bash
curl -s -D - -o body.json "http://localhost:8080/api/books"
```

响应头只有：

```
Content-Type: application/json
```

没有 `charset`。而解析出来的 JSON 是 `史记`。

→ **结论：数据是对的、传输是对的，问题在响应头缺少 charset，浏览器自己猜错了编码。**

### 第二步：两次无效的修复

**尝试 1（AI 建议）**：改 Jackson 的 `MappingJackson2HttpMessageConverter` 的 `supportedMediaTypes` 为 `application/json;charset=UTF-8`。

结果：**无效**，响应头还是 `application/json`。

**尝试 2（AI 建议）**：`server.servlet.encoding.force=true`。

结果：**仍然无效**。

原因（后来查证）：**Spring 6 的 Jackson 转换器是故意不写 charset 的**——按 JSON 规范，UTF-8 是默认编码，不需要声明。所以任何在 converter 层面的修改都会被忽略。

### 第三步：换层级解决

既然 Spring 上层不肯写，就下到 **Servlet 层**拦截：包装 `HttpServletResponse`，在 `setContentType` 时自动给 `application/json` 补上 `;charset=UTF-8`。

**关键动作**：改完先验证"我的 Filter 到底有没有被执行"，在 Filter 里加了一个探针响应头 `X-Charset-Filter: on`，重启后 curl 一看——没有这个头，说明代码压根没生效（直接引出案例 4）。

### 最终结果

```http
HTTP/1.1 200
Content-Type: application/json;charset=UTF-8
```

```json
{"title":"史记","author":"司马迁"}
```

### 沉淀

1. **乱码先分层**：存储层（数据库编码）→ 传输层（响应头/连接编码）→ 显示层（浏览器猜测）。定位到层再动手，否则就是在瞎改。
2. **Spring 6 不写 charset 是设计，不是 bug**，搜到的 3.x 时代方案全部失效。
3. 修复要**可验证**：加探针、看响应头，别靠"我觉得应该好了"。

---

## 案例 4：改了代码没生效——最贵的 40 分钟

### 现象

案例 3 里改完 Filter，重启应用，curl 结果**和改之前一模一样**。

### 排查过程

第一反应是"代码写错了"，但先做了一件更基础的事——**确认新代码有没有跑起来**：

```bash
ps -o pid,lstart,command -p $(lsof -ti:8080)
```

输出：

```
PID      STARTED
53967    Tue Dec  1 21:01:49 2026
```

**当前时间 21:07，进程是 21:01 启动的——那是我第三次"重启"之前的进程。**

也就是说：前面三次"重启"全部失败了，一直跑的是最早的旧代码。

原因：`kill`（SIGTERM）之后 JVM 没有立刻退出，新进程启动时 8080 还被占着，直接 `BUILD FAILURE`；而 curl 请求被老进程接住了，看起来"服务正常"。

### 解决

```bash
kill -9 $(lsof -ti:8080)   # 强杀
pkill -f "spring-boot:run" # 连 Maven 父进程一起清
sleep 2
./mvnw spring-boot:run
```

同时改成"轮询等端口返回 200 再测"，而不是 `sleep 30` 拍脑袋。

### 沉淀

**调试任何问题之前，先确认"我改的代码真的在跑"。**
判断依据不是"我点过重启了"，而是：进程启动时间、启动日志、加个探针看输出。
这条经验省下的时间，比任何具体 bug 的修复都值钱。

---

## 案例 5：Knife4j 二进制不兼容

### 现象

按清单集成 Knife4j 生成接口文档，启动成功，但访问 `/v3/api-docs` 返回 500，日志：

```
java.lang.NoSuchMethodError:
'java.util.List org.springdoc.core.properties.SpringDocConfigProperties.getGroupConfigs()'
```

### 判断

`NoSuchMethodError`（不是 `ClassNotFoundException`）的含义很明确：**类加载到了，但方法签名对不上**——即编译期和运行期的依赖版本不一致。

推理：Knife4j 4.5.0 编译时链接的是 springdoc 2.3 的 `getGroupConfigs()`（返回 `List`）；而 Spring Boot 3.5 必须配 springdoc 2.10.x，这个方法的签名已经变了。

### 尝试

先试了"排除 Knife4j 自带的旧 springdoc，手动升到 2.10.1"：

```xml
<exclusions>
  <exclusion>
    <groupId>org.springdoc</groupId>
    <artifactId>springdoc-openapi-starter-webmvc-ui</artifactId>
  </exclusion>
</exclusions>
```

结果：**还是同一个 `NoSuchMethodError`**。因为 Knife4j 的代码本身就在调那个旧方法，光换依赖版本救不了它。

### 最终方案

**放弃 Knife4j，改用官方 `springdoc-openapi-starter-webmvc-ui:2.10.1` + Swagger UI。**

- 接口文档、在线调试、数据模型展示，功能完全覆盖；
- 少一个第三方依赖，版本矩阵更简单；
- 访问 `/swagger-ui/index.html`，8 个接口全部正常。

### 沉淀

1. **`NoSuchMethodError` = 依赖版本冲突**，先看堆栈里那个类属于哪个 jar、哪个版本。
2. 第三方库和框架的"兼容"要看**发布时间**：Knife4j 4.5.0 是 2023 年的包，想配 2026 年的 Spring Boot 3.5，本来就该先怀疑。
3. 能用官方方案就不引第三方——**少一个依赖，少一类问题**。

---

## 案例 6：逻辑删除和唯一索引打架，插入直接 500

**现象**

读者模块写完后实测，新增读者返回：

```json
{ "code": 500, "message": "系统繁忙，请稍后再试" }
```

日志里是：

```
DuplicateKeyException: Duplicate entry 'R2024999' for key 'reader.uk_reader_no'
```

诡异的是：列表里根本查不到 `R2024999` 这个读者。

**我的提问**

"接口里已经做了证号查重，查不到重复才 insert，为什么数据库还是报唯一键冲突？"

**AI 的方案**

AI 让先确认库里到底有没有这条记录：

```sql
SELECT id, reader_no, deleted FROM reader WHERE reader_no = 'R2024999';
```

结果：有，`deleted = 1`。上一轮测试点删除时，MyBatis-Plus 的 `@TableLogic` 把它改成了 `deleted = 1`，记录还在表里。

根因链条一下就串起来了：

1. 应用层查重走 `this.count(...)`，MyBatis-Plus 会自动拼上 `deleted = 0`
2. 已删除的记录查不到 → 认为证号可用 → 执行 insert
3. 数据库的 `uk_reader_no` 唯一索引**不认识逻辑删除**，`deleted = 1` 的行照样占着索引
4. 插入失败 → 抛 `DuplicateKeyException` → 兜底 handler 当成未知异常返回 500

**我的判断**

这是"逻辑删除"和"唯一约束"这对设计的天然矛盾，不是偶发 bug。三条路：

- 唯一索引改成 `(reader_no, deleted)` 联合唯一 → 只要删两次（两条 deleted=1）就再次冲突，治标不治本
- 删记录时把 `reader_no` 改写成 `R2024999_deleted_时间戳` → 破坏可追溯性
- **应用层查重时穿透逻辑删除** → 已用过的证号一律不允许复用，符合图书馆证号的实际业务语义

选了第三条。自定义 SQL 手写 count，绕开 `@TableLogic` 的自动拼接：

```java
@Select("SELECT COUNT(*) FROM reader WHERE reader_no = #{readerNo}")
long countByReaderNoIgnoreLogicDelete(@Param("readerNo") String readerNo);
```

`BookMapper` 的 ISBN 有完全一样的问题，顺手补了对称的 `countByIsbnIgnoreLogicDelete`，别等它爆。

顺带把错误提示写清楚："读者证号已存在（含已删除的读者）：R2024999"——用户看到"我明明删了"的时候，需要知道为什么。

**最终方案**

查重穿透逻辑删除 + 提示信息说明原因。重跑 19 个接口用例全绿，其中第 18 条专门验证"用已删除的证号新增会被拦下"。

**沉淀**

**有唯一索引的字段，只要表用了逻辑删除，应用层查重就必须绕开 `@TableLogic`。** 这两个机制各自都对，凑一起就是对不上——数据库管的是物理行的唯一性，MyBatis-Plus 管的是逻辑行的可见性，中间这道缝要自己补。

---

## 我的 AI 使用原则

这五轮下来，总结成四条：

1. **报错原文直接给 AI，不要自己转述。** 转述会丢掉堆栈里的关键类名和行号。
2. **AI 的每个结论都要能被验证。** "加个依赖"→ 去 jar 里看类在不在；"改了就好了"→ 加探针看输出。验证不了的建议，不采纳。
3. **优先验证假设，而不是直接改代码。** 案例 3 里如果一上来就改 `application.yml` 的编码配置，改十次也没用——因为问题根本不在那里。
4. **版本问题查仓库，不靠记忆。** `maven-metadata.xml` 里有什么版本、jar 里有什么类，都是可查的事实，AI 的记忆可能过时。

> AI 负责"给我 80% 的代码和 90% 的方向"，剩下 20% 的适配和 10% 的判断，是人的工作。
> 而这 10%，恰好是面试官唯一真正想听的部分。
