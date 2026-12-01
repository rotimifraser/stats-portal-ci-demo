package com.example.statsportal.ui;

import com.example.statsportal.pages.DatasetsPage;
import com.example.statsportal.pages.LoginPage;
import com.example.statsportal.support.BaseUiTest;
import com.example.statsportal.support.Config;
import com.microsoft.playwright.Locator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

@Tag("ui")
class DatasetsUiTest extends BaseUiTest {

    private DatasetsPage datasets;

    @BeforeEach
    void signIn() {
        new LoginPage(page).open().signInAs(Config.get("APP_USER"), Config.get("APP_PASSWORD"));
        datasets = new DatasetsPage(page);
        assertThat(datasets.heading()).isVisible();
    }

    @Test
    @DisplayName("UI 4: adding a valid dataset shows it in the table")
    void addingValidDatasetShowsItInTable() {
        String name = uniqueName("Employment rate");

        datasets.addDataset(name, "PL41", "2024", "71.4");

        assertThat(datasets.successMessage()).hasText("Dataset \"" + name + "\" added");
        Locator row = datasets.rowFor(name);
        assertThat(row).hasCount(1);
        assertThat(row).containsText("PL41");
        assertThat(row).containsText("71.4");
    }

    @Test
    @DisplayName("UI 5: a negative value is rejected with a validation message")
    void negativeValueShowsValidationError() {
        String name = uniqueName("Invalid dataset");

        datasets.addDataset(name, "PL21", "2024", "-5");

        assertThat(datasets.validationErrors()).containsText("Value cannot be negative");
        assertThat(datasets.rowFor(name)).hasCount(0);
    }

    /** Unique names keep tests independent of each other and of run order. */
    private static String uniqueName(String prefix) {
        return prefix + " " + UUID.randomUUID().toString().substring(0, 8);
    }
}
