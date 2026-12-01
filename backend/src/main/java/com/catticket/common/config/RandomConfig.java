package com.catticket.common.config;

import java.util.random.RandomGenerator;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 乱数（06 の 4.9 の「乱数の注入」）。テストでモック・種を決めた乱数に替えられるよう Bean にする。
 */
@Configuration
public class RandomConfig {

	@Bean
	RandomGenerator randomGenerator() {
		return RandomGenerator.getDefault();
	}

}
