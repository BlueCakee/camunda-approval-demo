package com.novelbio.demo.approval.service;

import com.novelbio.demo.approval.camunda.ApprovalProcessClient;
import com.novelbio.demo.approval.camunda.ApprovalProcessClient.ApprovalTaskSummary;
import com.novelbio.demo.approval.camunda.ApprovalProcessClient.ManagerTaskCommand;
import com.novelbio.demo.approval.camunda.ApprovalProcessClient.ProcessStartCommand;
import com.novelbio.demo.approval.domain.ApprovalActionLog;
import com.novelbio.demo.approval.domain.ApprovalApplication;
import com.novelbio.demo.approval.domain.ApprovalDecision;
import com.novelbio.demo.approval.repository.ApprovalActionLogRepository;
import com.novelbio.demo.approval.repository.ApprovalApplicationRepository;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 功能:
 * <p>
 * 审批申请的应用服务，负责协调 MongoDB 业务单据和 Camunda 流程实例。
 * 这里保留业务主流程：提交申请、绑定流程实例、记录审批动作、完成用户任务。
 * </p>
 */
@Service
public class ApprovalApplicationService {

  private final ApprovalApplicationRepository applicationRepository;
  private final ApprovalActionLogRepository actionLogRepository;
  private final ApprovalProcessClient approvalProcessClient;

  public ApprovalApplicationService(
      ApprovalApplicationRepository applicationRepository,
      ApprovalActionLogRepository actionLogRepository,
      ApprovalProcessClient approvalProcessClient) {
    this.applicationRepository = applicationRepository;
    this.actionLogRepository = actionLogRepository;
    this.approvalProcessClient = approvalProcessClient;
  }

  @Transactional
  public ApprovalApplication submit(
      String title, String applicant, String manager, BigDecimal amount) {
    ApprovalApplication application =
        applicationRepository.save(ApprovalApplication.create(title, applicant, manager, amount));

    long processInstanceKey =
        approvalProcessClient.startApprovalProcess(
            new ProcessStartCommand(
                application.getId(),
                application.getBusinessKey(),
                application.getApplicant(),
                application.getManager()));

    application.bindProcessInstance(processInstanceKey);
    return applicationRepository.save(application);
  }

  @Transactional
  public ApprovalApplication submitManagerDecision(
      String applicationId,
      long userTaskKey,
      String approver,
      ApprovalDecision decision,
      String comment) {
    ApprovalApplication application = findApplication(applicationId);
    ApprovalActionLog actionLog =
        ApprovalActionLog.create(applicationId, userTaskKey, approver, decision, comment);

    if (actionLogRepository.existsByIdempotencyKey(actionLog.getIdempotencyKey())) {
      return application;
    }

    approvalProcessClient.completeManagerTask(
        new ManagerTaskCommand(userTaskKey, applicationId, approver, decision, comment));
    actionLogRepository.save(actionLog);
    return application;
  }

  @Transactional
  public ApprovalApplication markWaitingManagerApproval(String applicationId) {
    ApprovalApplication application = findApplication(applicationId);
    application.markWaitingManagerApproval();
    return applicationRepository.save(application);
  }

  @Transactional
  public ApprovalApplication finish(
      String applicationId, boolean approved, String comment) {
    ApprovalApplication application = findApplication(applicationId);
    application.finish(approved ? ApprovalDecision.APPROVE : ApprovalDecision.REJECT, comment);
    return applicationRepository.save(application);
  }

  public ApprovalApplication findApplication(String applicationId) {
    return applicationRepository
        .findById(applicationId)
        .orElseThrow(() -> new IllegalArgumentException("审批申请不存在: " + applicationId));
  }

  public List<ApprovalTaskSummary> findCreatedTasks(String assignee) {
    return approvalProcessClient.findCreatedTasks(assignee);
  }
}
