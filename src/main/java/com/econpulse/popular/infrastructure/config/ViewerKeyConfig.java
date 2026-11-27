package com.econpulse.popular.infrastructure.config;

import com.econpulse.popular.application.ViewerKeyHasher;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(ViewerKeyProperties.class)
public class ViewerKeyConfig {

    @Bean
    public ViewerKeyHasher viewerKeyHasher(ViewerKeyProperties properties) {
        return new ViewerKeyHasher(properties.decodedSecret());
    }
}
