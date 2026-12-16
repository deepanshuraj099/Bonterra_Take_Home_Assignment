package com.communitybridge.support;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.platform.engine.TestExecutionResult;
import org.junit.platform.engine.support.descriptor.ClassSource;
import org.junit.platform.engine.support.descriptor.MethodSource;
import org.junit.platform.launcher.TestExecutionListener;
import org.junit.platform.launcher.TestIdentifier;

/** Appends one row per executed scenario to target/test-report.md, from both the unit and integration runs. */
public class TestReportListener implements TestExecutionListener {

    private static final Path REPORT = Path.of("target", "test-report.md");

    private final Map<String, Long> started = new ConcurrentHashMap<>();

    @Override
    public void executionStarted(TestIdentifier test) {
        started.put(test.getUniqueId(), System.nanoTime());
    }

    @Override
    public void executionFinished(TestIdentifier test, TestExecutionResult result) {
        boolean passed = result.getStatus() == TestExecutionResult.Status.SUCCESSFUL;
        // A container is a class or a parameterized group. Report it only when it failed, for example with no database.
        if (test.isTest() || !passed) {
            long millis = (System.nanoTime() - started.getOrDefault(test.getUniqueId(), System.nanoTime())) / 1_000_000;
            append(test, passed ? "PASSED" : "FAILED", millis);
        }
    }

    @Override
    public void executionSkipped(TestIdentifier test, String reason) {
        append(test, "SKIPPED", 0);
    }

    private static synchronized void append(TestIdentifier test, String status, long millis) {
        try {
            if (Files.notExists(REPORT)) {
                Files.createDirectories(REPORT.getParent());
                Files.writeString(REPORT, "# Test report\n\n| Class | Scenario | Status | ms |\n|---|---|---|---|\n");
            }
            String scenario = test.getDisplayName().replace("|", "\\|").replaceAll("\\R", " ");
            Files.writeString(REPORT, "| %s | %s | %s | %d |%n".formatted(className(test), scenario, status, millis),
                    StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String className(TestIdentifier test) {
        return test.getSource().map(source -> {
            if (source instanceof MethodSource method) {
                return method.getClassName();
            }
            return source instanceof ClassSource type ? type.getClassName() : "";
        }).map(name -> name.substring(name.lastIndexOf('.') + 1)).orElse("");
    }
}
