package com.novelbio.demo.approval.dto;

import com.novelbio.demo.approval.domain.ApprovalDecision;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record ManagerDecisionRequest(
    @NotBlank String approver, @NotNull ApprovalDecision decision, String comment) {}
