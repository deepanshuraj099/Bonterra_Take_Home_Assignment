package com.communitybridge;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Profiles;

@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class CommunityBridgeApplication {

    public static void main(String[] args) {
        ConfigurableApplicationContext context = SpringApplication.run(CommunityBridgeApplication.class, args);
        // "setup" is a one-off command. Any other run stays up and serves MCP over stdio.
        if (context.getEnvironment().acceptsProfiles(Profiles.of("setup"))) {
            System.exit(SpringApplication.exit(context));
        }
    }
}
