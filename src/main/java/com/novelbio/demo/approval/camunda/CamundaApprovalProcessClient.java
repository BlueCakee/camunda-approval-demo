package com.novelbio.demo.approval.camunda;

import java.util.Map;
import java.util.List;

import io.camunda.client.CamundaClient;
import io.camunda.client.api.search.enums.UserTaskState;
import io.camunda.client.api.search.response.UserTask;
import org.springframework.stereotype.Component;

/**
 * 功能:
 * <p>
 * Camunda 8 Java Client 适配器。它只负责把审批领域命令翻译成 Camunda 命令，
 * 不判断审批是否通过，也不直接写 MongoDB。
 * </p>
 */
@Component
public class CamundaApprovalProcessClient implements ApprovalProcessClient {

  private static final String PROCESS_ID = "approval-process";
  private final CamundaClient camundaClient;

  public CamundaApprovalProcessClient(CamundaClient camundaClient) {
    this.camundaClient = camundaClient;
  }

  @Override
  public long startApprovalProcess(ProcessStartCommand command) {
    Map<String, Object> variables =
        Map.of(
            "applicationId", command.applicationId(),
            "businessKey", command.businessKey(),
            "applicant", command.applicant(),
            "manager", command.manager());

    return camundaClient
        .newCreateInstanceCommand()
        .bpmnProcessId(PROCESS_ID)
        .latestVersion()
        .variables(variables)
        .send()
        .join()
        .getProcessInstanceKey();
  }

  @Override
  public void completeManagerTask(ManagerTaskCommand command) {
    Map<String, Object> variables =
        Map.of(
            "applicationId", command.applicationId(),
            "approved", command.decision().isApproved(),
            "approver", command.approver(),
            "comment", command.comment());

    camundaClient
        .newCompleteUserTaskCommand(command.userTaskKey())
        .variables(variables)
        .send()
        .join();
  }

  @Override
  public List<ApprovalTaskSummary> findCreatedTasks(String assignee) {
    return camundaClient
        .newUserTaskSearchRequest()
        .filter(filter -> filter.assignee(assignee).state(UserTaskState.CREATED))
        .send()
        .join()
        .items()
        .stream()
        .map(this::toApprovalTaskSummary)
        .toList();
  }

  private ApprovalTaskSummary toApprovalTaskSummary(UserTask userTask) {
    return new ApprovalTaskSummary(
        userTask.getUserTaskKey(),
        userTask.getName(),
        userTask.getAssignee(),
        userTask.getState().name(),
        userTask.getElementId(),
        userTask.getProcessInstanceKey(),
        userTask.getBpmnProcessId(),
        userTask.getCreationDate());
  }
}
