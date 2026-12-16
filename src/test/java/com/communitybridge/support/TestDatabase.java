package com.communitybridge.support;

import org.testcontainers.containers.PostgreSQLContainer;

/** One PostgreSQL container for the whole integration run. Testcontainers removes it when the JVM ends. */
public final class TestDatabase {

    public static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17.9-alpine");

    static {
        POSTGRES.start();
    }

    private TestDatabase() {
    }
}
