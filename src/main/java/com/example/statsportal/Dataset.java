package com.example.statsportal;

import java.math.BigDecimal;

/** One statistical figure, e.g. "Population (thousands)" for region PL21 in 2025. */
public record Dataset(int id, String name, String regionCode, int year, double value) {

    /** The value without trailing zeros: 3.10 -> "3.1", 10450.0 -> "10450". */
    public String formattedValue() {
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }

    public String toJson() {
        return "{\"id\":" + id
                + ",\"name\":" + Json.quote(name)
                + ",\"regionCode\":" + Json.quote(regionCode)
                + ",\"year\":" + year
                + ",\"value\":" + formattedValue()
                + "}";
    }
}
