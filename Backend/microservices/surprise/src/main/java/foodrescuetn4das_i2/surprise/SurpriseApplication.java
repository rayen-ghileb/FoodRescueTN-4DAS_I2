package foodrescuetn4das_i2.surprise;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@SpringBootApplication
@EnableDiscoveryClient
public class SurpriseApplication {

    public static void main(String[] args) {
        SpringApplication.run(SurpriseApplication.class, args);
    }

}
