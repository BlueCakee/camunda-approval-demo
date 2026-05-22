package com.novelbio.demo.approval.camunda;

import com.novelbio.demo.approval.domain.ApprovalDecision;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * 功能:
 * <p>
 * 审批业务访问 Camunda 的边界接口。Service 只依赖这个业务语义接口，
 * 测试时可以替换成 fake，生产运行时由 Camunda Java Client 实现。
 * </p>
 */
public interface ApprovalProcessClient {

  long startApprovalProcess(ProcessStartCommand command);

  void completeManagerTask(ManagerTaskCommand command);

  List<ApprovalTaskSummary> findCreatedTasks(String assignee);

  record ProcessStartCommand(
      String applicationId, String businessKey, String applicant, String manager) {}

  record ManagerTaskCommand(
      long userTaskKey,
      String applicationId,
      String approver,
      ApprovalDecision decision,
      String comment) {}

  record ApprovalTaskSummary(
      Long userTaskKey,
      String name,
      String assignee,
      String state,
      String elementId,
      Long processInstanceKey,
      String bpmnProcessId,
      OffsetDateTime creationDate) {}
}
