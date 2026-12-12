package esprit.tn.donationofferservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.data.mongodb.config.EnableMongoAuditing;

@SpringBootApplication
@EnableMongoAuditing
@EnableDiscoveryClient
public class DonationOfferServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(DonationOfferServiceApplication.class, args);
    }
}
