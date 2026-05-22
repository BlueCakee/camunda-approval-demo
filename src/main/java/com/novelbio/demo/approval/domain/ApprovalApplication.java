package com.novelbio.demo.approval.domain;

import java.math.BigDecimal;
import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * 功能:
 * <p>
 * 审批申请单的业务快照，保存申请人、标题、金额、审批人和当前业务状态。
 * Camunda 的流程实例负责真实流转，MongoDB 中的记录服务于业务查询和审计展示。
 * </p>
 */
@Document("approval_application")
public class ApprovalApplication {

  @Id private String id;
  @Indexed(unique = true) private String businessKey;
  private String title;
  private String applicant;
  private String manager;
  private BigDecimal amount;
  private ApprovalStatus status;
  private Long processInstanceKey;
  private String lastComment;
  private Instant createdAt;
  private Instant updatedAt;

  public static ApprovalApplication create(
      String title, String applicant, String manager, BigDecimal amount) {
    Instant now = Instant.now();
    ApprovalApplication application = new ApprovalApplication();
    application.businessKey = "APP-" + now.toEpochMilli();
    application.title = title;
    application.applicant = applicant;
    application.manager = manager;
    application.amount = amount;
    application.status = ApprovalStatus.SUBMITTED;
    application.createdAt = now;
    application.updatedAt = now;
    return application;
  }

  public void bindProcessInstance(long processInstanceKey) {
    this.processInstanceKey = processInstanceKey;
    this.updatedAt = Instant.now();
  }

  public void markWaitingManagerApproval() {
    this.status = ApprovalStatus.WAITING_MANAGER_APPROVAL;
    this.updatedAt = Instant.now();
  }

  public void finish(ApprovalDecision decision, String comment) {
    this.status = decision.isApproved() ? ApprovalStatus.APPROVED : ApprovalStatus.REJECTED;
    this.lastComment = comment;
    this.updatedAt = Instant.now();
  }

  public String getId() {
    return id;
  }

  public String getBusinessKey() {
    return businessKey;
  }

  public String getTitle() {
    return title;
  }

  public String getApplicant() {
    return applicant;
  }

  public String getManager() {
    return manager;
  }

  public BigDecimal getAmount() {
    return amount;
  }

  public ApprovalStatus getStatus() {
    return status;
  }

  public Long getProcessInstanceKey() {
    return processInstanceKey;
  }

  public String getLastComment() {
    return lastComment;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }
}
