package com.communitybridge.seed;

import java.util.List;

/** The workbook was refused. Holds every problem found, each as "Sheet!row column: reason". */
public class SeedException extends RuntimeException {

    private final List<String> errors;

    public SeedException(List<String> errors) {
        super("Workbook rejected:\n  " + String.join("\n  ", errors));
        this.errors = List.copyOf(errors);
    }

    public List<String> errors() {
        return errors;
    }
}
