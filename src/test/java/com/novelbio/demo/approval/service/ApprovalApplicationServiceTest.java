package com.novelbio.demo.approval.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.novelbio.demo.approval.camunda.ApprovalProcessClient;
import com.novelbio.demo.approval.camunda.ApprovalProcessClient.ManagerTaskCommand;
import com.novelbio.demo.approval.camunda.ApprovalProcessClient.ProcessStartCommand;
import com.novelbio.demo.approval.domain.ApprovalActionLog;
import com.novelbio.demo.approval.domain.ApprovalApplication;
import com.novelbio.demo.approval.domain.ApprovalDecision;
import com.novelbio.demo.approval.domain.ApprovalStatus;
import com.novelbio.demo.approval.repository.ApprovalActionLogRepository;
import com.novelbio.demo.approval.repository.ApprovalApplicationRepository;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * 功能:
 * <p>
 * 验证审批应用服务的业务编排。测试不启动 Camunda 和 MongoDB，而是用 mock
 * 固定外部边界，重点守护“先落业务单、再启动流程、重复审批不重复完成任务”
 * 这几条生产流程中最容易回归的规则。
 * </p>
 */
class ApprovalApplicationServiceTest {

  private ApprovalApplicationRepository applicationRepository;
  private ApprovalActionLogRepository actionLogRepository;
  private ApprovalProcessClient approvalProcessClient;
  private ApprovalApplicationService applicationService;

  @BeforeEach
  void setUp() {
    applicationRepository = Mockito.mock(ApprovalApplicationRepository.class);
    actionLogRepository = Mockito.mock(ApprovalActionLogRepository.class);
    approvalProcessClient = Mockito.mock(ApprovalProcessClient.class);
    applicationService =
        new ApprovalApplicationService(
            applicationRepository, actionLogRepository, approvalProcessClient);
  }

  /**
   * 场景:
   * <p>
   * 用户提交一个审批单，系统必须先保存 MongoDB 业务快照，再用保存后的
   * applicationId 启动 Camunda 流程，最后把流程实例 key 回写到业务单。
   * </p>
   */
  @Test
  void submitShouldSaveApplicationAndBindProcessInstance() {
    AtomicInteger saveIndex = new AtomicInteger();
    when(applicationRepository.save(any(ApprovalApplication.class)))
        .thenAnswer(
            invocation -> {
              ApprovalApplication application = invocation.getArgument(0);
              if (saveIndex.getAndIncrement() == 0) {
                ReflectionTestUtils.setField(application, "id", "app-1");
              }
              return application;
            });
    when(approvalProcessClient.startApprovalProcess(any(ProcessStartCommand.class)))
        .thenReturn(90001L);

    ApprovalApplication application =
        applicationService.submit("采购试剂", "alice", "managerA", new BigDecimal("1200"));

    assertThat(application.getId()).isEqualTo("app-1");
    assertThat(application.getProcessInstanceKey()).isEqualTo(90001L);
    assertThat(application.getStatus()).isEqualTo(ApprovalStatus.SUBMITTED);

    ArgumentCaptor<ProcessStartCommand> captor =
        ArgumentCaptor.forClass(ProcessStartCommand.class);
    verify(approvalProcessClient).startApprovalProcess(captor.capture());
    assertThat(captor.getValue().applicationId()).isEqualTo("app-1");
    assertThat(captor.getValue().manager()).isEqualTo("managerA");
  }

  /**
   * 场景:
   * <p>
   * 审批人提交通过动作时，系统要完成 Camunda 用户任务并记录动作日志。
   * 如果这个断言失败，说明业务入口可能只写了本地库却没有推进流程。
   * </p>
   */
  @Test
  void submitManagerDecisionShouldCompleteUserTaskAndSaveActionLog() {
    ApprovalApplication application =
        ApprovalApplication.create("采购试剂", "alice", "managerA", new BigDecimal("1200"));
    ReflectionTestUtils.setField(application, "id", "app-1");
    when(applicationRepository.findById("app-1")).thenReturn(Optional.of(application));
    when(actionLogRepository.existsByIdempotencyKey(any())).thenReturn(false);

    applicationService.submitManagerDecision(
        "app-1", 88L, "managerA", ApprovalDecision.APPROVE, "同意");

    ArgumentCaptor<ManagerTaskCommand> taskCaptor =
        ArgumentCaptor.forClass(ManagerTaskCommand.class);
    verify(approvalProcessClient).completeManagerTask(taskCaptor.capture());
    assertThat(taskCaptor.getValue().userTaskKey()).isEqualTo(88L);
    assertThat(taskCaptor.getValue().decision()).isEqualTo(ApprovalDecision.APPROVE);
    verify(actionLogRepository).save(any(ApprovalActionLog.class));
  }

  /**
   * 场景:
   * <p>
   * 同一个审批动作已经存在幂等日志时，接口重试不能再次完成 Camunda 用户任务。
   * 这条规则保护审批结果不会因为重复点击而被重复推进。
   * </p>
   */
  @Test
  void repeatedDecisionShouldNotCompleteUserTaskAgain() {
    ApprovalApplication application =
        ApprovalApplication.create("采购试剂", "alice", "managerA", new BigDecimal("1200"));
    ReflectionTestUtils.setField(application, "id", "app-1");
    when(applicationRepository.findById("app-1")).thenReturn(Optional.of(application));
    when(actionLogRepository.existsByIdempotencyKey(any())).thenReturn(true);

    ApprovalApplication result =
        applicationService.submitManagerDecision(
            "app-1", 88L, "managerA", ApprovalDecision.APPROVE, "同意");

    assertThat(result).isSameAs(application);
    verify(approvalProcessClient, never()).completeManagerTask(any(ManagerTaskCommand.class));
    verify(actionLogRepository, never()).save(any(ApprovalActionLog.class));
  }

  /**
   * 场景:
   * <p>
   * Camunda Worker 走到最终同步节点后，MongoDB 业务单状态应跟随审批结果变更。
   * 这保证业务列表不需要直接扫描流程引擎运行时状态。
   * </p>
   */
  @Test
  void finishShouldUpdateBusinessStatus() {
    ApprovalApplication application =
        ApprovalApplication.create("采购试剂", "alice", "managerA", new BigDecimal("1200"));
    ReflectionTestUtils.setField(application, "id", "app-1");
    when(applicationRepository.findById("app-1")).thenReturn(Optional.of(application));
    when(applicationRepository.save(any(ApprovalApplication.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    ApprovalApplication result = applicationService.finish("app-1", true, "同意");

    assertThat(result.getStatus()).isEqualTo(ApprovalStatus.APPROVED);
    assertThat(result.getLastComment()).isEqualTo("同意");
  }
}
