package com.park.om;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 智慧园区网络运维工单系统 启动类
 */
@SpringBootApplication
@MapperScan("com.park.om.mapper")
@EnableScheduling
public class ParkOmApplication {

    public static void main(String[] args) {
        SpringApplication.run(ParkOmApplication.class, args);
        System.out.println("""

                ====================================================
                  智慧园区网络运维工单系统 启动成功
                  接口地址: http://localhost:8080/api
                  接口文档: http://localhost:8080/api/swagger-ui/index.html
                ====================================================
                """);
    }
}
