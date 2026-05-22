# Camunda 审批 Demo 设计

## 职责划分

```text
Controller -> ApprovalApplicationService -> Repository
                                      \-> ApprovalProcessClient -> Camunda
Camunda Worker -> ApprovalApplicationService -> Repository
```

- Controller：只处理 HTTP 入参、校验和响应。
- ApprovalApplicationService：编排审批提交、审批动作、业务状态同步。
- Domain：表达审批单状态、审批决定、审批动作日志。
- Repository：通过 Spring Data MongoDB 保存业务数据。
- ApprovalProcessClient：隔离 Camunda Java Client，避免业务服务直接依赖流程 SDK 细节。
- Worker：监听 BPMN service task，把流程节点状态写回 MongoDB。
- Static frontend：作为本地业务操作台，只调用 Spring Boot 已有 REST API，不直接调用 MongoDB。

## 数据模型

- `approval_application`：审批申请单业务快照。
- `approval_action_log`：审批动作审计日志，含幂等键。

当前 demo 未单独建 `approval_process_mapping` 集合，而是把 `processInstanceKey` 放在申请单上。生产系统如果存在一张业务单多次发起流程、子流程或补偿流程，应拆出独立映射集合。

## 流程模型

```text
Start
 -> mark-waiting-manager-approval ServiceTask
 -> manager UserTask
 -> approved Gateway
 -> finish-approval ServiceTask
 -> End
```

`UserTask_ManagerApproval` 使用 Camunda 8 user task 实现，并使用流程变量 `manager` 作为 assignee。审批动作接口必须传入 Camunda 用户任务自己的 `userTaskKey`，不能传 `processInstanceKey` 或元素实例 key。完成用户任务时写入 `approved`、`approver`、`comment` 等变量，网关根据 `approved` 决定通过或驳回。

## 一致性与幂等

MongoDB 与 Camunda 不在同一个事务里。demo 采用轻量策略：

- 先保存业务申请单，再启动流程实例，再回写 `processInstanceKey`。
- 审批动作通过 `applicationId:userTaskKey:approver:decision` 作为幂等键。
- Worker 状态同步只写最终业务状态，允许 Camunda job retry 重放。

生产系统建议补充：

- Outbox 或重试补偿表。
- Camunda 与业务库之间的对账任务。
- 更严格的审批权限校验。
- 审批动作日志唯一索引冲突的并发兜底处理。

## 为什么不用通用 MongoDB Connector

通用 MongoDB CRUD connector 适合在 BPMN service task 中临时读写数据库，但审批系统需要明确领域语义、幂等和权限边界。直接暴露 insert/update/delete/drop 操作会让流程模型承担过多数据库细节，也容易产生误删风险。

本 demo 选择审批领域服务和 Worker，让 BPMN 只表达“业务节点”，MongoDB 写入逻辑放在 Spring Boot 后端中。

## 前端 Demo

前端页面放在 Spring Boot 静态资源目录：

```text
src/main/resources/static
```

页面面向“试剂与耗材采购审批”场景，提供提交申请、查询状态、主管审批三个工作区。主管审批区会调用 `GET /api/approval-tasks?assignee=xxx` 查询 Camunda 当前 CREATED 状态的用户任务，并把真实 `userTaskKey` 填入审批表单。

后续生产化建议：

- 将 `GET /api/approval-tasks?assignee=xxx` 扩展为业务待办聚合接口，拼接 MongoDB 申请标题、金额和申请人。
- 前端最终不直接暴露 Camunda 任务 key，而是展示业务待办列表并在后台完成映射。
- 增加登录用户上下文，用当前用户校验审批权限。
