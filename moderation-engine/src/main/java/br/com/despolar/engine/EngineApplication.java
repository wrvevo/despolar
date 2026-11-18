package br.com.despolar.engine;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import java.nio.file.Files;
import java.nio.file.Path;

@SpringBootApplication
public class EngineApplication {
    public static void main(String[] args) throws Exception {
        Files.createDirectories(Path.of("/tmp/despolar-uploads"));
        SpringApplication.run(EngineApplication.class, args);
    }
}
