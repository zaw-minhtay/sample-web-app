package com.example.webapp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** sample-web-app: a web page and a REST API to store items and later retrieve or update them. */
@SpringBootApplication
public class SampleWebApp {

    public static void main(String[] args) {
        SpringApplication.run(SampleWebApp.class, args);
    }
}
