package com.novelbio.demo.approval.domain;

/**
 * 功能:
 * <p>
 * 审批单在业务系统中的查询状态。Camunda 仍然是流程流转事实来源，
 * 这里的状态用于 MongoDB 查询、列表展示和业务报表。
 * </p>
 */
public enum ApprovalStatus {
  SUBMITTED,
  WAITING_MANAGER_APPROVAL,
  APPROVED,
  REJECTED
}
