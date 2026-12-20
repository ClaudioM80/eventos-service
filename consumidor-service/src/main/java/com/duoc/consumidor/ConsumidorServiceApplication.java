package com.duoc.consumidor.service;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootApplication(scanBasePackages = "com.duoc.consumidor")
@EnableJpaRepositories(basePackages = "com.duoc.consumidor.repository")
@EntityScan(basePackages = "com.duoc.consumidor.model")
public class ConsumidorServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ConsumidorServiceApplication.class, args);
    }
}