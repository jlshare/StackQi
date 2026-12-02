package com.jlshare.auth;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.jlshare.auth.rbac.mapper")
public class JlShareApplication {


    public static void main(String[] args) {
        SpringApplication.run(JlShareApplication.class,args);
    }
}
