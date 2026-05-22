package com.novelbio.demo.approval.domain;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * 功能:
 * <p>
 * 审批动作审计记录。每次审批提交都用幂等键保护，避免用户重复点击或接口重试
 * 造成同一个 Camunda 用户任务被记录多次。
 * </p>
 */
@Document("approval_action_log")
public class ApprovalActionLog {

  @Id private String id;
  @Indexed(unique = true) private String idempotencyKey;
  private String applicationId;
  private long userTaskKey;
  private String approver;
  private ApprovalDecision decision;
  private String comment;
  private Instant createdAt;

  public static ApprovalActionLog create(
      String applicationId,
      long userTaskKey,
      String approver,
      ApprovalDecision decision,
      String comment) {
    ApprovalActionLog log = new ApprovalActionLog();
    log.applicationId = applicationId;
    log.userTaskKey = userTaskKey;
    log.approver = approver;
    log.decision = decision;
    log.comment = comment;
    log.idempotencyKey = applicationId + ":" + userTaskKey + ":" + approver + ":" + decision;
    log.createdAt = Instant.now();
    return log;
  }

  public String getId() {
    return id;
  }

  public String getIdempotencyKey() {
    return idempotencyKey;
  }

  public String getApplicationId() {
    return applicationId;
  }

  public long getUserTaskKey() {
    return userTaskKey;
  }

  public String getApprover() {
    return approver;
  }

  public ApprovalDecision getDecision() {
    return decision;
  }

  public String getComment() {
    return comment;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }
}
