package com.clauselens;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class ClauseLensApplication {

    public static void main(String[] args) {
        SpringApplication.run(ClauseLensApplication.class, args);
    }
}
