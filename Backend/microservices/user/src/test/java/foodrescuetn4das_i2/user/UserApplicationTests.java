package foodrescuetn4das_i2.user;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {"eureka.client.enabled=false", "spring.datasource.url=jdbc:h2:mem:test"})
class UserApplicationTests {
    @Test
    void contextLoads() {}
}
