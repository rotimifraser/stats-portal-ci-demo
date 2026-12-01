package com.example.statsportal.support;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.Tracing;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.extension.AfterTestExecutionCallback;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.nio.file.Paths;

/**
 * Shared setup for browser tests: one browser per test class, and a fresh
 * context (clean cookies) plus page for every test. A Playwright trace is saved
 * to target/traces/ only when a test fails.
 */
public abstract class BaseUiTest {

    protected static Playwright playwright;
    protected static Browser browser;

    protected BrowserContext context;
    protected Page page;

    private boolean testFailed;

    /** Runs right after the test method, before @AfterEach, so we know whether it failed. */
    @RegisterExtension
    final AfterTestExecutionCallback failureRecorder =
            extensionContext -> testFailed = extensionContext.getExecutionException().isPresent();

    @BeforeAll
    static void launchBrowser() {
        playwright = Playwright.create();
        // HEADLESS=false opens a visible browser; SLOW_MO=800 waits 800 ms between actions
        boolean headless = !"false".equalsIgnoreCase(Config.getOrDefault("HEADLESS", "true"));
        double slowMo = Double.parseDouble(Config.getOrDefault("SLOW_MO", "0"));
        browser = playwright.chromium().launch(new BrowserType.LaunchOptions()
                .setHeadless(headless)
                .setSlowMo(slowMo));
    }

    @BeforeEach
    void openPage() {
        context = browser.newContext(new Browser.NewContextOptions().setBaseURL(TestServer.baseUrl()));
        context.tracing().start(new Tracing.StartOptions().setScreenshots(true).setSnapshots(true));
        page = context.newPage();
    }

    @AfterEach
    void closePage(TestInfo testInfo) {
        if (testFailed) {
            String name = testInfo.getTestClass().map(Class::getSimpleName).orElse("Test")
                    + "-" + testInfo.getTestMethod().map(m -> m.getName()).orElse("unknown");
            context.tracing().stop(new Tracing.StopOptions().setPath(Paths.get("target", "traces", name + ".zip")));
        } else {
            context.tracing().stop();
        }
        context.close();
    }

    @AfterAll
    static void closeBrowser() {
        if (browser != null) {
            browser.close();
        }
        if (playwright != null) {
            playwright.close();
        }
    }
}
