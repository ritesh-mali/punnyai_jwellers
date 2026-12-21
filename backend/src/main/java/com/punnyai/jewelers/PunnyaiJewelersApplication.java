package com.punnyai.jewelers;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class PunnyaiJewelersApplication {
    public static void main(String[] args) {
        SpringApplication.run(PunnyaiJewelersApplication.class, args);
    }
}
