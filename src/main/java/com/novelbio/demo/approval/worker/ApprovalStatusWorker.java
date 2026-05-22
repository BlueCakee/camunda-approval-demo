package com.novelbio.demo.approval.worker;

import com.novelbio.demo.approval.service.ApprovalApplicationService;
import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import org.springframework.stereotype.Component;

/**
 * 功能:
 * <p>
 * Camunda 服务任务 Worker，用于把流程节点状态同步回 MongoDB。
 * 它不决定流程走向，只按照 BPMN 已经走到的节点更新业务查询状态。
 * </p>
 */
@Component
public class ApprovalStatusWorker {

  private final ApprovalApplicationService applicationService;

  public ApprovalStatusWorker(ApprovalApplicationService applicationService) {
    this.applicationService = applicationService;
  }

  @JobWorker(type = "mark-waiting-manager-approval")
  public void markWaitingManagerApproval(@Variable String applicationId) {
    applicationService.markWaitingManagerApproval(applicationId);
  }

  @JobWorker(type = "finish-approval")
  public void finishApproval(
      @Variable String applicationId, @Variable Boolean approved, @Variable String comment) {
    applicationService.finish(applicationId, Boolean.TRUE.equals(approved), comment);
  }
}
