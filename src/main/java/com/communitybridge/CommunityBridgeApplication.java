package com.communitybridge;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Profiles;

/**
 * Entry point. The same jar is the MCP server (default) and the setup command ({@code setup} profile).
 *
 * <p>The default user store is excluded because callers are fixture staff, not logins.
 */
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
