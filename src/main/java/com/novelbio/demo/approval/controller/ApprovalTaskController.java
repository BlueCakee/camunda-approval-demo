package com.novelbio.demo.approval.controller;

import com.novelbio.demo.approval.camunda.ApprovalProcessClient.ApprovalTaskSummary;
import com.novelbio.demo.approval.service.ApprovalApplicationService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 功能:
 * <p>
 * 审批待办查询入口。前端通过这个接口获取 Camunda 当前可完成的用户任务 key，
 * 避免把流程实例 key 或元素实例 key 误填到审批接口里。
 * </p>
 */
@RestController
@RequestMapping("/api/approval-tasks")
public class ApprovalTaskController {

  private final ApprovalApplicationService applicationService;

  public ApprovalTaskController(ApprovalApplicationService applicationService) {
    this.applicationService = applicationService;
  }

  @GetMapping
  public List<ApprovalTaskSummary> listCreatedTasks(@RequestParam String assignee) {
    return applicationService.findCreatedTasks(assignee);
  }
}
