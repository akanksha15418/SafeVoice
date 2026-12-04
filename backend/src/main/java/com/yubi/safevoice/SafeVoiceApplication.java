package com.yubi.safevoice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class SafeVoiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(SafeVoiceApplication.class, args);
    }
}
