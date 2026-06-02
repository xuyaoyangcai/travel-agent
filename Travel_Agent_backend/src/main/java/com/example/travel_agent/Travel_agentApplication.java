package com.example.travel_agent;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class Travel_agentApplication {

    public static void main(String[] args) {
        SpringApplication.run(Travel_agentApplication.class, args);
    }

}
