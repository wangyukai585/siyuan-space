package com.siyuan;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 程序入口。
 *
 * <p>运行方式：
 * <pre>
 *   mvn spring-boot:run
 *   mvn spring-boot:run -Dspring-boot.run.arguments=--reset   # 重置为演示初始数据
 * </pre>
 * 启动后浏览器打开 http://127.0.0.1:5050。
 *
 * <p>整个系统采用经典三层架构，调用方向严格自上而下：
 * <pre>
 *   web（控制层）      接收 HTTP 请求、绑定参数、渲染 Thymeleaf 页面
 *       ↓ 调用
 *   service（服务层）  实现全部业务规则、事务边界（@Transactional）与并发锁
 *       ↓ 调用
 *   repository（持久层）基于 Spring Data JPA 操作数据库，映射 domain/entity 实体
 * </pre>
 */
@SpringBootApplication
public class SiyuanApplication {

    public static void main(String[] args) {
        SpringApplication.run(SiyuanApplication.class, args);
    }
}
