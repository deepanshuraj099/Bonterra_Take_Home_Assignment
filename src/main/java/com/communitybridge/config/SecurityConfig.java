package com.communitybridge.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;

/** Role checks are method-level (@PreAuthorize). There is no web filter chain under stdio. */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {
}
