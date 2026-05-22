package com.novelbio.demo.approval.controller;

import com.novelbio.demo.approval.domain.ApprovalApplication;
import com.novelbio.demo.approval.dto.ManagerDecisionRequest;
import com.novelbio.demo.approval.dto.SubmitApprovalRequest;
import com.novelbio.demo.approval.service.ApprovalApplicationService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 功能:
 * <p>
 * 审批 demo 的 REST 入口。Controller 只做参数接收和响应返回，
 * 审批流转、幂等判断和 Camunda 调用都委托给应用服务。
 * </p>
 */
@RestController
@RequestMapping("/api/approvals")
public class ApprovalController {

  private final ApprovalApplicationService applicationService;

  public ApprovalController(ApprovalApplicationService applicationService) {
    this.applicationService = applicationService;
  }

  @PostMapping
  public ApprovalApplication submit(@Valid @RequestBody SubmitApprovalRequest request) {
    return applicationService.submit(
        request.title(), request.applicant(), request.manager(), request.amount());
  }

  @PostMapping("/{applicationId}/tasks/{userTaskKey}/decision")
  public ApprovalApplication decide(
      @PathVariable String applicationId,
      @PathVariable long userTaskKey,
      @Valid @RequestBody ManagerDecisionRequest request) {
    return applicationService.submitManagerDecision(
        applicationId, userTaskKey, request.approver(), request.decision(), request.comment());
  }

  @GetMapping("/{applicationId}")
  public ApprovalApplication get(@PathVariable String applicationId) {
    return applicationService.findApplication(applicationId);
  }
}
