package com.example.statsportal.pages;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;

/** Page object for /login. Tests call its methods instead of using locators directly. */
public class LoginPage {

    private final Page page;
    private final Locator usernameField;
    private final Locator passwordField;
    private final Locator signInButton;
    private final Locator errorMessage;

    public LoginPage(Page page) {
        this.page = page;
        this.usernameField = page.getByLabel("Username", new Page.GetByLabelOptions().setExact(true));
        this.passwordField = page.getByLabel("Password", new Page.GetByLabelOptions().setExact(true));
        this.signInButton = page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Sign in"));
        this.errorMessage = page.getByRole(AriaRole.ALERT);
    }

    public LoginPage open() {
        page.navigate("/login");
        return this;
    }

    public void signInAs(String username, String password) {
        usernameField.fill(username);
        passwordField.fill(password);
        signInButton.click();
    }

    public Locator signInButton() {
        return signInButton;
    }

    public Locator errorMessage() {
        return errorMessage;
    }
}
