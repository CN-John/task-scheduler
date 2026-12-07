# TaskFlow — 通用分布式任务调度 / 工作流引擎

覆盖定时触发 → 实例生成 → 分发 → 分片执行 → 结果回传 → 失败重试 → DAG 编排 → 可观测治理的完整链路。

## 一、实现范围与取舍

| 设计文档要求 | 本实现 |
| --- | --- |
| Spring Boot 3.5.x + JDK 17 | Spring Boot 3.5.16 + JDK 17 |
| RocketMQ / Redis / Sentinel | 全部有适配器；默认 `local` profile 用进程内事件总线 + 本地幂等 + MySQL，单机启动即可跑通业务链路 |
| 存储 | MySQL 8；`local` 用 `ddl-auto=update`，`prod` 用 `validate` + `sql/init.sql` |
| Dubbo 查询服务 | 定义 `SchedulerQueryService` / `SchedulerControlService` 接口，管理台直连实现；生产可直接加 `@DubboService` / `@DubboReference` 暴露 |
| 管理台登录、多租户 | 已实现登录鉴权（Spring Security + Session + BCrypt）与用户数据范围：管理员管全部，普通用户只看/操作自己创建的任务与 DAG；多租户按文档 Out of Scope，未实现 |

**关键取舍**：中间件通过接口隔离（`TaskMessageGateway`、`IdempotencyStore`、`ResultReporter`），本地模式与生产模式只切换配置，不改业务代码。

## 二、工程结构

```
task-scheduler/
├── pom.xml                          单体工程，jar 打包
├── src/main/java/com/john3/
│   ├── TaskSchedulerApplication     启动类（放在根包，默认扫描 com.john3 全部子包）
│   ├── api/                         dto / event / handler / message / service —— 对外的接口契约
│   ├── common/                      entity / enums / repository / util / idempotent —— 实体与基础设施
│   ├── coordinator/                 graph / flow —— DAG 环检测、拓扑排序、流程流转
│   ├── scheduler/                   trigger / dispatch / core / retry / message / governance / config
│   ├── executor/                    handler / consumer / registry / governance / config
│   └── console/                     controller / security / config / dto / message —— REST 与管理台
├── src/main/resources/
│   ├── application.yml              本地模式配置
│   ├── application-prod.yml         生产模式配置
│   └── static/                      前端构建产物（由 task-console-ui 打包生成）
├── src/test/java/com/john3/         单元测试（common / coordinator / scheduler）
├── task-console-ui/                 Vue 3 + Element Plus 管理台（看板 / 任务 / 实例 / DAG 设计器）
└── sql/init.sql                     一次性建库建表脚本（业务表 + 登录用户表）
```

## 三、核心实现要点

- **触发**：`TriggerScanner` 每秒扫 `job_definition.next_trigger_time <= now`，近 1 分钟的触发交给 `JobTimeWheel`（60 格秒级时间轮），两者靠 `job:trigger:{code}:{time}` 幂等 key 去重；停机期间错过的触发点不补跑，直接按当前时间重新排期。
- **实例与幂等**：数据库唯一索引 `(job_code, trigger_time, sharding_id)` 是第一道防线，执行器侧 Redis/本地 `SETNX` 是第二道。
- **分发**：`ROUND`（轮询）、`CONSISTENT_HASH`（160 虚拟节点一致性哈希）、`BROADCAST`（每执行器独立 consumerGroup，按 `sharding_id` 认领分片）。
- **状态机**：`WAITING → RUNNING → SUCCESS/FAILED/TIMEOUT`，终态禁止回退；结果消息先校验流转合法性再落库。
- **重试/超时/故障转移**：失败按 10s / 30s / 1min 递增延时重试；`RUNNING` 超过 `timeout_ms` 置 `TIMEOUT` 并重试；心跳超过 30s 的执行器置 `OFFLINE`，其 `WAITING` 实例重新分发。
- **DAG**：保存前 DFS 三色标记检测环，运行时 Kahn 拓扑排序；节点完成检查所有入边前置状态与 SpEL 条件；失败策略支持 `TERMINATE / SKIP / COMPENSATE`。
- **任务配置**：管理台直接写 `job_definition`，调度器每秒扫库，新建 / 启停 / 删除 / 改 Cron 均 1 秒内生效，不依赖外部配置中心。
- **治理**：Sentinel 动态注册 `job:submit:{jobCode}` QPS 规则与 `job:exec:{group}` 熔断规则；执行器侧另有连续失败熔断。
- **登录鉴权**：Spring Security 的 `AuthenticationManager` + `BCryptPasswordEncoder` + 数据库 `UserDetailsService`；JSON 登录 `/api/auth/login` 建立 Session，`/api/**` 全部需认证，401/403 统一返回 JSON。默认账号 `admin`，初始密码由 `TASKFLOW_AUTH_DEFAULT_PASSWORD` 指定，首次启动自动创建（同名账号已存在时不覆盖）。
- **用户与任务关联**：`sys_user.role` 区分 `ADMIN` / `USER`；`job_definition.create_by` / `dag_definition.create_by` 记录归属人。新建自动写入当前用户，编辑/启停/删除/触发/重试均校验归属，禁止篡改 `createBy` 转移归属。过滤逻辑集中在 `console` 包的 Controller 层，`api` 包契约与调度核心不变。看板统计对普通用户只计其个人任务。

## 四、运行方式

**本地模式（只依赖 MySQL，不需要 RocketMQ / Redis）**

```bash
# 1. 准备数据库（本项目不做增量迁移，改过表结构就删库重建）
mysql -uroot -p -e "drop database if exists task_scheduler"
mysql -uroot -p < sql/init.sql      # 建库 + 建全部表（含 sys_user）

# 2. 使用 JDK 17 并传入 MySQL 密码
export JAVA_HOME=/c/Program\ Files/Zulu/zulu-17
export MYSQL_PASSWORD=你的密码
mvn spring-boot:run
# 浏览器打开 http://localhost:9010
```

在 IDEA 中运行时，在 Run Configuration 的 **Environment variables** 里加 `MYSQL_PASSWORD=你的密码`；如数据库账号不是 `root`，再加 `MYSQL_USER`。默认连接 `127.0.0.1:3306/task_scheduler`，当前端口为 `9010`（`application.yml` 中的 `server.port`，可自行调整）。

**登录鉴权**

启动后打开 `http://localhost:9010` 会跳转到登录页，默认账号 `admin`，初始密码取自环境变量 `TASKFLOW_AUTH_DEFAULT_PASSWORD`。启动时若不存在该账号会自动创建；已存在则不再覆盖。部署到服务器后**务必修改默认密码**：

```bash
curl -X POST http://服务器:9010/api/auth/password \
  -H 'Content-Type: application/json' -b cookies.txt \
  -d '{"oldPassword":"当前密码","newPassword":"你的新密码"}'
```

（需先带登录 Cookie，浏览器里登录后在管理台右上角改更方便。）默认账号可通过环境变量 `TASKFLOW_AUTH_DEFAULT_USERNAME` / `TASKFLOW_AUTH_DEFAULT_PASSWORD` 覆盖；未设置密码环境变量时初始值为 `CHANGE_ME`，上线前必须改掉。接口清单：`POST /api/auth/login`、`GET /api/auth/me`、`POST /api/auth/logout`、`POST /api/auth/password`。

**用户角色与数据范围**

| 角色 | 可见/可操作范围 |
| --- | --- |
| `ADMIN` 管理员 | 全部任务、DAG、实例与看板统计 |
| `USER` 普通用户 | 仅自己创建的任务与 DAG；实例列表、日志、重试、看板统计也只含自己的任务；可新建任务，归属自动记为自己 |

- 默认账号 `admin` 是管理员。新增用户手动往 `sys_user` 写入 BCrypt 密码并指定 `role`，示例在 `sql/init.sql` 末尾（注释掉的 INSERT）。
- 普通用户无法编辑/删除/触发别人的任务，也无法篡改创建人把任务转走；跨范围操作返回 403。
- 管理员在任务列表能看到"创建人"列，DAG 下拉框也会标注创建人。

**表结构变更怎么处理**

本项目不做增量迁移：改完表结构直接 `drop database task_scheduler;` 再执行 `sql/init.sql` 重建即可，`admin` 账号会在启动时自动创建。

**内置任务：通用 HTTP 调用**

`httpCallHandler` 用于定时调用**外部系统**的 HTTP 接口——对方不用改代码、不用接入本工程，只要有 HTTP 接口即可。

管理台"新建任务"，Handler 选 `httpCallHandler`，参数示例：

```json
{
  "url": "http://10.0.0.21:8080/api/notify",
  "method": "POST",
  "headers": {"Authorization": "Bearer xxx"},
  "body": {"jobCode": "${jobCode}", "time": "${datetime}"},
  "timeoutMs": 10000
}
```

| 参数 | 默认值 | 说明 |
| --- | --- | --- |
| `url` | 必填 | 必须是 `http://` 或 `https://` 开头 |
| `method` | `GET` | GET/POST/PUT/DELETE/PATCH |
| `headers` | 无 | JSON 对象 |
| `body` | 无 | 字符串原样发送；对象/数组自动序列化成 JSON |
| `contentType` | `application/json;charset=UTF-8` | 仅在有 body 且 headers 未指定时生效 |
| `timeoutMs` | `10000` | 单次请求超时 |
| `successCodes` | 2xx | 可写 `200,201` 或 `200-299` |
| `expectBodyContains` | 无 | 响应体必须包含该字符串，否则判失败 |
| `insecure` | `false` | `true` 跳过 HTTPS 证书校验，仅限内网自签 |

`url` / `body` / `headers` 支持占位符：`${jobCode}`、`${instanceId}`、`${datetime}`、`${timestamp}`、`${uuid}`、`${params.xxx}`（引用任务参数里的其他字段）。

失败会带上状态码和响应片段，例如 `HTTP_STATUS_500`、`HTTP_TIMEOUT`、`HTTP_CONNECT_FAILED`，可在执行实例页看到 `error_message`，需要重试就配 `retryCount`。

> 安全性：这个 Handler 等于把"发起任意 HTTP 请求"的能力开放给了建任务的人（SSRF 风险）。只给可信用户建任务权限，别让 `url` 指向内网敏感服务或云厂商元数据地址。

前端开发服务器：

```bash
cd task-console-ui
npm install
npm run dev          # http://localhost:5173，API 代理到 9010
```

如需把前端打包进管理台：

```bash
npm run build        # 产物输出到 src/main/resources/static
```

**生产模式（MySQL + RocketMQ + Redis）**

```bash
mysql -uroot -p < sql/init.sql       # prod 用 ddl-auto=validate，必须先建库建表
mvn clean package -DskipTests
java -jar target/task-scheduler.jar --spring.profiles.active=prod \
  --MYSQL_PASSWORD=xxx --ROCKETMQ_NAMESRV=127.0.0.1:9876
```

生产模式说明：需要 MySQL 8、RocketMQ 5.x、Redis。整套服务打成一个 jar，多实例部署时每个进程用不同 `server.port`，以 `executor_group` + `ip:port` 注册到 `executor_registry`。

## 五、验收标准对照

| 文档验收项 | 验证方式 |
| --- | --- |
| Cron 任务多执行器下只执行一次 | 启动两个执行器实例，观察 `job_instance` 同 `(job_code, trigger_time)` 只有一条 |
| 分片任务均匀分到 N 个执行器 | 自建分片 Handler，配 3 分片 + BROADCAST，看各分片日志合计 |
| kill 执行器后待执行任务转移 | 停掉一个执行器，等 30s，`FailureScanner` 摘除并把 `WAITING` 实例重新分发 |
| 失败按次数重试，耗尽后告警 | 自建会失败的 Handler 配 `retryCount=2`，看实例的 `retry_times` 与日志 |
| 分支 DAG 按依赖流转 | 管理台新建并运行 DAG，看 `dag_node_instance` 状态 |
| 通用 HTTP 调用 | 管理台建 `httpCallHandler` 任务指向任意可访问接口，看实例返回码与响应片段 |
| 管理台改 Cron 秒级生效 | 在管理台编辑任务的 Cron，观察 `next_trigger_time` 已重排 |
| Sentinel 限制提交速率 | 调小 `taskflow.sentinel.submit-qps`，看"提交被 Sentinel 限流"日志 |

## 六、测试

```bash
mvn test
```

覆盖 Cron 计算、分片归属、状态机、DAG 环检测/拓扑排序、一致性哈希稳定性。
