package com.rikkei.hretl;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

// com.rikkei.hr.etl (entities, repositories, @Service/@RestController beans) is a sibling of this
// class's package, not a subpackage, so it falls outside Spring Boot's default scan roots and
// needs to be added explicitly on all three axes: component scan, entity scan, and repository scan.
@SpringBootApplication(scanBasePackages = {"com.rikkei.hretl", "com.rikkei.hr.etl"})
@EntityScan(basePackages = "com.rikkei.hr.etl")
@EnableJpaRepositories(basePackages = "com.rikkei.hr.etl")
public class RikkeiHrEtlApplication {

    public static void main(String[] args) {
        SpringApplication.run(RikkeiHrEtlApplication.class, args);
    }

}
