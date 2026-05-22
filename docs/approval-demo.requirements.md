# Camunda 审批 Demo 需求

## 业务目标

验证使用 Camunda + Spring Boot + MongoDB 实现审批系统的最小闭环。

Camunda 负责流程定义、用户任务和网关流转；Spring Boot 负责业务 API、权限入口和流程调用；MongoDB 保存审批单、审批动作日志和查询状态。

## 本次范围

- 提交审批申请。
- 启动 Camunda 流程实例。
- 主管用户任务审批通过或驳回。
- Camunda Worker 将流程节点状态同步到 MongoDB。
- 提供 MongoDB 中审批单查询接口。
- 提供一个静态前端页面，支持提交申请、查询状态、提交审批动作。
- 提供按审批人查询 Camunda 待办的接口，避免手工查找用户任务 key。
- 用单元测试覆盖业务编排和幂等规则。

## 明确不做

- 不做完整登录、鉴权、组织架构和候选组解析。
- 不做动态表单设计器。
- 不做多级会签、加签、转交、撤回。
- 不把 MongoDB 当流程运行时状态存储。
- 不直接使用通用 MongoDB CRUD connector 暴露删除库/删集合能力。

## 验收标准

- 提交申请后，MongoDB 保存申请单，Camunda 启动 `approval-process` 流程实例。
- 审批动作提交后，Spring Boot 完成 Camunda 用户任务，并保存审批动作日志。
- 同一个 `applicationId + userTaskKey + approver + decision` 重复提交时，不重复完成 Camunda 用户任务。
- Camunda 服务任务执行后，MongoDB 中的业务状态能变更为待主管审批、已通过或已驳回。
- 访问 Spring Boot 根路径时，能打开采购审批前端 demo，并可完成主流程接口调用。
- 通过 `GET /api/approval-tasks?assignee=managerA` 能获取当前可完成的 Camunda 用户任务 key。

## 运行约束

- Java 21。
- Spring Boot 3.x。
- Camunda 8.8.x self-managed。
- MongoDB 6.x 或以上。
