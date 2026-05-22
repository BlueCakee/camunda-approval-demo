package com.novelbio.demo.approval.domain;

/**
 * 功能:
 * <p>
 * 审批人提交的业务决定。REST 接口只接受这些明确动作，避免把任意字符串
 * 透传给流程变量后造成网关判断不可控。
 * </p>
 */
public enum ApprovalDecision {
  APPROVE,
  REJECT;

  public boolean isApproved() {
    return this == APPROVE;
  }
}
