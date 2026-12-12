package foodrescuetn4das_i2.impact;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@SpringBootApplication
@EnableDiscoveryClient
public class ImpactApplication {

    public static void main(String[] args) {
        SpringApplication.run(ImpactApplication.class, args);
    }

}
