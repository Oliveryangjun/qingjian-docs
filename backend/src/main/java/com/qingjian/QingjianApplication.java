package com.qingjian;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.qingjian.**.mapper")
public class QingjianApplication {

    public static void main(String[] args) {
        SpringApplication.run(QingjianApplication.class, args);
    }
}