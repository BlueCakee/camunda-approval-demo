package com.novelbio.demo.approval.repository;

import com.novelbio.demo.approval.domain.ApprovalApplication;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * 功能:
 * <p>
 * 审批申请单的 MongoDB 持久化入口。Repository 只表达业务读取和保存语义，
 * 不承载流程推进、审批判断等业务规则。
 * </p>
 */
public interface ApprovalApplicationRepository
    extends MongoRepository<ApprovalApplication, String> {

  Optional<ApprovalApplication> findByBusinessKey(String businessKey);
}
