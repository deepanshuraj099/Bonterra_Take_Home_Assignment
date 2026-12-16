package com.communitybridge.seed;

import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.ExitCodeGenerator;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** The setup and reset command. Flyway has already migrated the schema when this runs. */
@Component
@Profile("setup")
public class SeedRunner implements ApplicationRunner, ExitCodeGenerator {

    private static final Logger log = LoggerFactory.getLogger(SeedRunner.class);

    private final WorkbookReader reader;
    private final SeedValidator validator;
    private final SeedImporter importer;
    private final Path file;
    private int exitCode;

    public SeedRunner(WorkbookReader reader, SeedValidator validator, SeedImporter importer,
            @Value("${app.seed.path}") Path file) {
        this.reader = reader;
        this.validator = validator;
        this.importer = importer;
        this.file = file;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            SeedData data = validator.validate(reader.read(file));
            importer.replaceAll(data);
            log.info("Setup complete: {} organizations, {} staff, {} participants, {} funds.", data.organizations().size(),
                    data.staff().size(), data.participants().size(), data.funds().size());
        } catch (SeedException e) {
            log.error("{}\nNothing was changed.", e.getMessage());
            exitCode = 1;
        }
    }

    @Override
    public int getExitCode() {
        return exitCode;
    }
}
