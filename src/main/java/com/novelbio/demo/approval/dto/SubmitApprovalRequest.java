package com.novelbio.demo.approval.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import java.math.BigDecimal;

public record SubmitApprovalRequest(
    @NotBlank String title,
    @NotBlank String applicant,
    @NotBlank String manager,
    @DecimalMin("0.01") BigDecimal amount) {}
