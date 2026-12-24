package com.teamdocs;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.teamdocs.**.mapper")
public class TeamDocsApplication {

    public static void main(String[] args) {
        SpringApplication.run(TeamDocsApplication.class, args);
    }
}