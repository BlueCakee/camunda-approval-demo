# Camunda Approval Demo

一个最小但完整的审批系统 demo，用来演示如何使用 **Camunda 8 + Spring Boot + MongoDB** 实现业务审批流。

本项目的核心观点是：

```text
Camunda 负责流程运行时
Spring Boot 负责业务 API、权限入口和流程编排
MongoDB 负责审批业务数据、附件元数据和查询快照
```

它不是把 MongoDB 改造成流程引擎，也不是让 Camunda 在 MongoDB 中创建内部流程表。

## 项目背景

最初调研时参考了 Acheron 的 MongoDB Connector 项目：

```text
https://github.com/Acheron-Camunda/mongodb-connector
```

该仓库实现的是 **Camunda outbound connector + MongoDB CRUD**，适合在 BPMN Service Task 中读写 MongoDB。

本 demo 采用了不同的落地方式：

```text
Acheron-Camunda/mongodb-connector：
  流程节点直接配置 MongoDB CRUD 操作

camunda-approval-demo：
  Spring Boot 封装审批领域 API 和 Worker，MongoDB 只保存业务数据
```

审批系统通常需要权限、幂等、附件、审批日志、业务状态快照等领域规则，因此本项目更倾向于使用 Spring Boot 写审批领域服务，而不是在流程模型中暴露通用数据库 CRUD。

## 架构

```text
浏览器前端
  |
  v
Spring Boot
  |-- REST API：提交申请、查询申请、查询待办、提交审批动作
  |-- Camunda Client：启动流程、查询用户任务、完成用户任务
  |-- Worker：监听 BPMN Service Task，同步业务状态
  |
  +--> MongoDB：审批单、审批日志、业务状态快照
  |
  +--> Camunda 8：流程实例、UserTask、Gateway、Job
          |
          +--> Elasticsearch：Operate / Tasklist / 历史与查询索引
```

## 当前功能

- 提交采购审批申请。
- 启动 Camunda BPMN 流程实例。
- 自动进入主管审批 UserTask。
- 按审批人查询当前待办。
- 审批通过 / 驳回。
- Worker 将流程节点状态同步到 MongoDB。
- 前端页面支持提交、查询、加载待办、审批。

## 技术版本

### Java 项目

| 组件 | 版本 |
|---|---:|
| Java | 21 |
| Spring Boot | 3.5.14 |
| Camunda Spring Boot Starter | 8.8.8 |
| Maven artifact | `io.camunda:camunda-spring-boot-starter:8.8.8` |
| MongoDB Driver | 由 Spring Boot Data MongoDB 管理 |

### Docker 镜像

本地验证过的镜像：

| 服务 | 镜像 | 说明 |
|---|---|---|
| Camunda 8 | `camunda/camunda:8.8.8` | Camunda 8 Run，包含 broker / operate / tasklist / identity profile |
| Elasticsearch | `docker.elastic.co/elasticsearch/elasticsearch:8.19.0` | Camunda 8.8.8 的 secondary storage |
| MongoDB | `mongo:7` | 业务数据存储，文档推荐版本 |

> 注意：Camunda 8.8.8 不支持 H2 作为 secondary storage。若使用 8.8.x，本地完整运行仍需要 Elasticsearch / OpenSearch。Camunda 8.9.x 开始更适合轻量 H2 本地验证。

## 端口

| 服务 | 宿主机端口 | 容器端口 | 用途 |
|---|---:|---:|---|
| Spring Boot demo | 8081 | - | 业务 API 和前端页面 |
| Camunda Web / REST | 9090 | 8080 | Camunda UI 和 REST API |
| Zeebe gRPC | 26500 | 26500 | Camunda Java Client / Worker |
| Elasticsearch | 9200 | 9200 | Camunda secondary storage |
| MongoDB | 27017 | 27017 | 审批业务数据 |

## 本地启动

### 1. 创建 Docker network 和 volume

```bash
docker network create camunda8-net

docker volume create camunda8-data
docker volume create camunda8-logs
docker volume create camunda8-elasticsearch-data
docker volume create mongo-approval-demo-data
```

### 2. 启动 Elasticsearch

```bash
docker run -d \
  --name camunda8-elasticsearch \
  --network camunda8-net \
  -p 9200:9200 \
  -e discovery.type=single-node \
  -e xpack.security.enabled=false \
  -e cluster.routing.allocation.disk.threshold_enabled=false \
  -e "ES_JAVA_OPTS=-Xms512m -Xmx512m" \
  -v camunda8-elasticsearch-data:/usr/share/elasticsearch/data \
  docker.elastic.co/elasticsearch/elasticsearch:8.19.0
```

确认 Elasticsearch 可访问：

```bash
curl http://localhost:9200
```

### 3. 启动 Camunda 8

先获取 Elasticsearch 在 Docker network 中的 IP：

```bash
docker inspect camunda8-elasticsearch \
  --format '{{range .NetworkSettings.Networks}}{{.IPAddress}}{{end}}'
```

假设返回 `172.xx.x.x`，启动 Camunda：

```bash
docker run -d \
  --name camunda8 \
  --network camunda8-net \
  -p 9090:8080 \
  -p 26500:26500 \
  -e CAMUNDA_DATA_SECONDARYSTORAGE_TYPE=elasticsearch \
  -e CAMUNDA_DATA_SECONDARYSTORAGE_ELASTICSEARCH_URL=http://172.18.0.2:9200 \
  -e CAMUNDA_SECURITY_AUTHENTICATION_UNPROTECTEDAPI=true \
  -v camunda8-data:/usr/local/camunda/data \
  -v camunda8-logs:/usr/local/camunda/logs \
  camunda/camunda:8.8.8
```

确认 Zeebe broker healthy：

```bash
curl http://localhost:9090/v2/topology
```

浏览器访问：

```text
http://localhost:8081
```

第一次进入会跳转到 Identity setup 页面。

### 4. 启动 MongoDB

```bash
docker run -d \
  --name mongo-approval-demo \
  -p 27017:27017 \
  -v mongo-approval-demo-data:/data/db \
  mongo:7
```

### 5. 启动 Spring Boot demo

```bash
cd camunda-approval-demo

mvn -Dmaven.repo.local=/tmp/m2-codex \
  spring-boot:run \
  -Dspring-boot.run.jvmArguments="-Dserver.port=8081"
```

默认配置见：

```text
src/main/resources/application.yml
```

关键配置：

```yaml
spring:
  data:
    mongodb:
      uri: mongodb://localhost:27017/camunda_approval_demo

camunda:
  client:
    mode: self-managed
    auth:
      method: none
    grpc-address: http://localhost:26500
    rest-address: http://localhost:9090
```

## 前端页面

启动 Spring Boot 后访问：

```text
http://localhost:8081
```

页面包含三个工作区：

- 提交采购审批申请。
- 查询 MongoDB 中的申请状态。
- 按审批人加载 Camunda 待办并提交审批动作。

当前默认审批人：

```text
managerA
```

## API 示例

### 提交申请

```bash
curl -X POST http://localhost:8081/api/approvals \
  -H 'Content-Type: application/json' \
  -d '{"title":"采购试剂","applicant":"alice","manager":"managerA","amount":1200}'
```

返回字段中会包含：

```json
{
  "id": "...",
  "businessKey": "APP-...",
  "status": "SUBMITTED",
  "processInstanceKey": 2251799813685626
}
```

### 查询待办

```bash
curl 'http://localhost:8081/api/approval-tasks?assignee=managerA'
```

返回示例：

```json
[
  {
    "userTaskKey": 2251799813685640,
    "name": "Manager approval",
    "assignee": "managerA",
    "state": "CREATED",
    "elementId": "UserTask_ManagerApproval",
    "processInstanceKey": 2251799813685626,
    "bpmnProcessId": "approval-process"
  }
]
```

`userTaskKey` 是完成审批任务必须使用的 key。不要把 `processInstanceKey` 当成 `userTaskKey`。

如果传错 key，Camunda 会返回类似错误：

```text
Expected to complete user task with key 'xxx', but no such user task was found
```

### 审批通过

```bash
curl -X POST http://localhost:8081/api/approvals/{applicationId}/tasks/{userTaskKey}/decision \
  -H 'Content-Type: application/json' \
  -d '{"approver":"managerA","decision":"APPROVE","comment":"同意"}'
```

### 审批驳回

```bash
curl -X POST http://localhost:8081/api/approvals/{applicationId}/tasks/{userTaskKey}/decision \
  -H 'Content-Type: application/json' \
  -d '{"approver":"managerA","decision":"REJECT","comment":"资料不完整"}'
```

### 查询申请

```bash
curl http://localhost:8081/api/approvals/{applicationId}
```

## BPMN 流程

流程文件：

```text
src/main/resources/approval-process.bpmn
```

流程结构：

```text
Start
 -> mark-waiting-manager-approval ServiceTask
 -> Manager approval UserTask
 -> Approved? Gateway
 -> finish-approval ServiceTask
 -> End
```

UserTask 使用 Camunda 8 user task：

```xml
<zeebe:userTask />
<zeebe:assignmentDefinition assignee="=manager" />
```

其中 `manager` 是流程启动时传入的变量，demo 中默认是 `managerA`。后续可以替换为你们系统中的 `userId`。

## MongoDB 数据

当前 demo 使用两个集合：

```text
approval_application
approval_action_log
```

推荐生产扩展：

```text
approval_application      审批单主数据 / 表单快照
approval_action_log       审批动作日志
approval_attachment       附件元数据
approval_task_snapshot    待办 / 已办查询快照
approval_process_mapping  业务单与流程实例映射
```

附件建议只把 `attachmentIds` 放入流程变量，文件本体放对象存储、文件服务或 GridFS。

## 测试

编译：

```bash
mvn -Dmaven.repo.local=/tmp/m2-codex -DskipTests compile
```

单元测试：

```bash
mvn -Dmaven.repo.local=/tmp/m2-codex test
```

如果当前 JDK 禁止 Mockito / ByteBuddy agent 自挂载，测试可能报：

```text
Could not initialize inline Byte Buddy mock maker
```

这是测试运行环境限制，不影响应用代码编译。可以给 Maven Surefire 配置 Mockito agent，或使用允许动态 agent attach 的 JDK 参数。

## 生产化建议

- 使用你们系统的 `userId` 作为 Camunda assignee。
- Spring Boot 中校验当前登录用户是否有权完成该审批任务。
- 不要让前端直接信任 `approver` 入参，审批人应来自登录态。
- 附件本体不要放入流程变量，只传附件 ID。
- 审批日志增加唯一幂等键，避免重复点击导致重复审批。
- 增加 Outbox / 补偿任务，处理 MongoDB 与 Camunda 非同事务的一致性。
- 将待办接口扩展为业务聚合接口，拼接申请标题、金额、申请人、附件数量等信息。
- 生产环境不要使用单节点 Elasticsearch，也不要使用无认证配置。

## 文档

更多设计说明：

- `docs/approval-demo.requirements.md`
- `docs/approval-demo.design.md`
