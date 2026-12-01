package com.example.statsportal;

import java.time.Year;
import java.util.ArrayList;
import java.util.List;

/** Validation rules shared by the web form and the REST API. */
public final class DatasetValidator {

    public static final List<String> REGION_CODES = List.of("PL", "PL21", "PL22", "PL41", "PL51", "PL91");
    public static final int FIRST_YEAR = 1995;
    public static final int MAX_NAME_LENGTH = 100;

    private DatasetValidator() {
    }

    /** Returns every rule the input breaks; an empty list means the input is valid. */
    public static List<String> validate(String name, String regionCode, String year, String value) {
        List<String> errors = new ArrayList<>();

        if (name == null || name.isBlank()) {
            errors.add("Name is required");
        } else if (name.trim().length() > MAX_NAME_LENGTH) {
            errors.add("Name must be " + MAX_NAME_LENGTH + " characters or fewer");
        }

        if (regionCode == null || !REGION_CODES.contains(regionCode.trim())) {
            errors.add("Region code must be one of: " + String.join(", ", REGION_CODES));
        }

        int lastYear = Year.now().getValue();
        Integer parsedYear = parseYear(year);
        if (parsedYear == null || parsedYear < FIRST_YEAR || parsedYear > lastYear) {
            errors.add("Year must be between " + FIRST_YEAR + " and " + lastYear);
        }

        Double parsedValue = parseValue(value);
        if (parsedValue == null) {
            errors.add("Value must be a number");
        } else if (parsedValue < 0) {
            errors.add("Value cannot be negative");
        }

        return errors;
    }

    public static Integer parseYear(String year) {
        try {
            return year == null ? null : Integer.valueOf(year.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Accepts "12.5"; rejects "12,5", "NaN" and "Infinity". */
    public static Double parseValue(String value) {
        if (value == null || !value.trim().matches("-?\\d+(\\.\\d+)?")) {
            return null;
        }
        return Double.valueOf(value.trim());
    }
}
