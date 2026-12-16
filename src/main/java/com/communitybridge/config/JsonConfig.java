package com.communitybridge.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Reads the schema files and writes tool results. Without spring-web, Boot does not create a mapper. */
@Configuration
public class JsonConfig {

    @Bean
    ObjectMapper toolObjectMapper() {
        return JsonMapper.builder().build();
    }
}
