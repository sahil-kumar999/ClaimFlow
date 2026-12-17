package com.claimflow.claims_core;

import com.claimflow.claims_core.common.ClaimFlowProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
@EnableConfigurationProperties(ClaimFlowProperties.class)
public class ClaimsCoreApplication {

	public static void main(String[] args) {
		SpringApplication.run(ClaimsCoreApplication.class, args);
	}
}
