package kh.karazin.foodwise.surprisebox;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication(scanBasePackages = {"kh.karazin.foodwise.surprisebox", "kh.karazin.foodwise.common"})
@EntityScan(basePackages = {"kh.karazin.foodwise.surprisebox", "kh.karazin.foodwise.common"})
@EnableJpaRepositories(basePackages = {"kh.karazin.foodwise.surprisebox", "kh.karazin.foodwise.common"})
@EnableScheduling
public class SurpriseBoxApplication {
    public static void main(String[] args) {
        SpringApplication.run(SurpriseBoxApplication.class, args);
    }
}
