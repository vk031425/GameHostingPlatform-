package org.gamehosting.platform;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class GameHostingPlatformApplication {

    public static void main(String[] args) {
        SpringApplication.run(GameHostingPlatformApplication.class, args);
        System.out.println("The server is up and running!");
    }

}
