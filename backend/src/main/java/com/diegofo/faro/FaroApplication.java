package com.diegofo.faro;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class FaroApplication {

    public static void main(String[] args) {
        SpringApplication.run(FaroApplication.class, args);
    }
}
