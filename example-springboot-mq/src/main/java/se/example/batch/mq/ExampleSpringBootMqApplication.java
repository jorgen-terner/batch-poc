package se.example.batch.mq;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class ExampleSpringBootMqApplication {

    public static void main(String[] args) {
        SpringApplication.run(ExampleSpringBootMqApplication.class, args);
    }
}
