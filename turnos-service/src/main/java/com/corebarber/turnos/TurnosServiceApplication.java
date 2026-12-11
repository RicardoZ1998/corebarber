package com.corebarber.turnos;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients
public class TurnosServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(TurnosServiceApplication.class, args);
    }
}
