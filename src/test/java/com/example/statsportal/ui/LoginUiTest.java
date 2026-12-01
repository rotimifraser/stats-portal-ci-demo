package com.example.statsportal.ui;

import com.example.statsportal.pages.DatasetsPage;
import com.example.statsportal.pages.LoginPage;
import com.example.statsportal.support.BaseUiTest;
import com.example.statsportal.support.Config;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.regex.Pattern;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

@Tag("ui")
class LoginUiTest extends BaseUiTest {

    @Test
    @DisplayName("UI 1: valid user signs in and lands on the datasets page")
    void validUserCanSignIn() {
        new LoginPage(page).open().signInAs(Config.get("APP_USER"), Config.get("APP_PASSWORD"));

        DatasetsPage datasets = new DatasetsPage(page);
        assertThat(page).hasURL(Pattern.compile(".*/datasets$"));
        assertThat(datasets.heading()).isVisible();
        assertThat(datasets.currentUser()).hasText(Config.get("APP_USER"));
    }

    @Test
    @DisplayName("UI 2: wrong password shows an error and stays on the login page")
    void wrongPasswordShowsError() {
        LoginPage login = new LoginPage(page).open();
        login.signInAs(Config.get("APP_USER"), "definitely-the-wrong-password");

        assertThat(login.errorMessage()).hasText("Invalid username or password");
        assertThat(page).hasURL(Pattern.compile(".*/login$"));
    }

    @Test
    @DisplayName("UI 3: signed-out user opening /datasets is sent to the login page")
    void signedOutUserIsRedirectedToLogin() {
        page.navigate("/datasets");

        assertThat(page).hasURL(Pattern.compile(".*/login$"));
        assertThat(new LoginPage(page).signInButton()).isVisible();
    }
}
