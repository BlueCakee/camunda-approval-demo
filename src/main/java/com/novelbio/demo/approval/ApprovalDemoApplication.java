package com.novelbio.demo.approval;

import io.camunda.client.annotation.Deployment;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 功能:
 * <p>
 * 审批 demo 的 Spring Boot 启动入口，同时把 BPMN 流程定义部署到 Camunda。
 * 这个 demo 用 Camunda 负责流程状态和用户任务，用 MongoDB 保存业务申请单、
 * 审批动作日志和业务查询快照。
 * </p>
 */
@Deployment(resources = "classpath:approval-process.bpmn")
@SpringBootApplication
public class ApprovalDemoApplication {

  public static void main(String[] args) {
    SpringApplication.run(ApprovalDemoApplication.class, args);
  }
}
