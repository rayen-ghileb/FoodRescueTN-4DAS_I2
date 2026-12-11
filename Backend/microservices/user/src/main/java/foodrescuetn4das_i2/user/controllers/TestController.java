package foodrescuetn4das_i2.user.controllers;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TestController {
    @GetMapping("/users/hello")
    public String helloWorld() {
        return "hello world this is user microservice";
    }
}
