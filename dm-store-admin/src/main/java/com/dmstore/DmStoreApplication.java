package com.dmstore;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.dmstore.mapper")
public class DmStoreApplication {
    public static void main(String[] args) {
        SpringApplication.run(DmStoreApplication.class, args);
    }
}
