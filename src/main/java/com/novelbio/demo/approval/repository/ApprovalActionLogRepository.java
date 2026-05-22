package com.novelbio.demo.approval.repository;

import com.novelbio.demo.approval.domain.ApprovalActionLog;
import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * 功能:
 * <p>
 * 审批动作日志的持久化入口。通过幂等键判断审批动作是否已经记录，
 * 用于抵抗重复点击和网络重试。
 * </p>
 */
public interface ApprovalActionLogRepository extends MongoRepository<ApprovalActionLog, String> {

  boolean existsByIdempotencyKey(String idempotencyKey);
}
