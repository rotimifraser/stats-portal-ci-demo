# Stats Portal: Playwright Java UI and API tests with GitHub Actions

A small web app for collecting statistical datasets, plus an automated test suite:

- **5 UI tests** that drive Chromium through the login page and the datasets page
- **5 API tests** against the app's REST API
- **A GitHub Actions workflow** that runs every test on each push and pull request to `main` and fails if any test fails

The app lives in the same repo and the tests start it themselves, so nothing external has to be running.

## Tech stack

Java 17+, Maven, Playwright for Java 1.65.1, JUnit 5, Gson, dotenv-java, GitHub Actions.

## Project structure

```
src/main/java/com/example/statsportal/      the app under test (JDK only, no libraries)
  StatsPortalApp.java                        web pages + REST API
  DatasetValidator.java                      validation rules shared by form and API
src/test/java/com/example/statsportal/
  support/Config.java                        reads login details from .env or env vars
  support/TestServer.java                    starts the app once on a free port
  support/BaseUiTest.java                    browser setup, saves traces for failed tests
  support/BaseApiTest.java                   API request context + login helper
  pages/LoginPage.java, DatasetsPage.java    page objects
  ui/LoginUiTest.java, ui/DatasetsUiTest.java
  api/DatasetsApiTest.java
.github/workflows/tests.yml                  the GitHub Actions workflow
.env.example                                 template for your local .env
```

## The 10 tests

| # | Test | Checks |
|---|------|--------|
| UI 1 | Valid user signs in | Lands on /datasets, sees the "Datasets" heading and their username |
| UI 2 | Wrong password | Error "Invalid username or password", stays on /login |
| UI 3 | Signed-out user opens /datasets | Redirected to /login |
| UI 4 | Add a valid dataset | Success message, new row in the table with region and value |
| UI 5 | Add a negative value | Validation error shown, no row added |
| API 1 | GET /api/health | 200, `status` is `UP` |
| API 2 | GET /api/datasets | 200, at least 3 items, each has id, name, regionCode, year, value |
| API 3 | POST /api/datasets with a token | 201 + Location header, then GET by id returns the same data |
| API 4 | POST with invalid region and year | 400 with both validation errors |
| API 5 | POST without a token | 401 "Missing or invalid token" |

## Run it locally

1. Install Java 17 or newer and Maven.
2. Create your local secrets file:
   ```
   cp .env.example .env
   ```
   Then edit `.env` and choose any username and password. `.env` is in `.gitignore`, so it is never committed.
3. Run all tests:
   ```
   mvn test
   ```
   The first run downloads the Playwright browsers, so it takes a few minutes.

More options:

- Watch the browser, slowed down: `HEADLESS=false SLOW_MO=800 mvn test -Dgroups=ui`
- Step through one test in the Playwright Inspector: `PWDEBUG=1 mvn test -Dtest=DatasetsUiTest#addingValidDatasetShowsItInTable`
- Only API tests: `mvn test -Dgroups=api`. Only UI tests: `mvn test -Dgroups=ui`.
- One class: `mvn test -Dtest=LoginUiTest`.
- Open the app yourself: `mvn compile exec:java -Dexec.mainClass=com.example.statsportal.StatsPortalApp`, then go to http://127.0.0.1:8080/login and sign in with the details from `.env`. Stop it with Ctrl+C.
- On Linux, if the browser fails to start because of missing system libraries:
  `mvn exec:java -Dexec.mainClass=com.microsoft.playwright.CLI -Dexec.classpathScope=test -Dexec.args="install-deps chromium"`

## Put it on GitHub and run the tests there

1. Log in to GitHub from the terminal once (`brew install gh`, then `gh auth login`).
2. Create the repo and push, from the project folder:
   ```
   git init -b main
   git add .
   git status          # check that .env is NOT listed
   git commit -m "Playwright Java UI and API tests"
   gh repo create stats-portal-playwright --public --source=. --remote=origin --push
   ```
3. On GitHub, open the repo's **Settings > Secrets and variables > Actions** and add two **repository secrets**:
   - `APP_USER`: any username
   - `APP_PASSWORD`: any password
4. Open the **Actions** tab and select the **Playwright tests** workflow. Press **Run workflow** for the first run, because the run triggered by your first push started before the secrets existed. From now on it runs on every push and pull request to `main`.

## What happens when a test fails

The workflow uses the official `mcr.microsoft.com/playwright/java` Docker image, which already has Java, Maven and the browsers. It runs `mvn test`. If any test fails, Maven exits with an error code, so:

- **The run turns red.** The commit or pull request shows a red X. On a pull request, this blocks merging if you turn on branch protection.
- **The run's summary page** shows a test report table with every test, passed or failed, and the error for each failure. Failures are also marked on the commit as annotations.
- **GitHub emails you** about the failed run. This is on by default; check Settings > Notifications > Actions if you don't receive it.
- **The run's artifacts** include `test-results`, a zip of the Surefire reports plus a Playwright trace for every failed UI test (`target/traces/*.zip`). Drag a trace into https://trace.playwright.dev to replay the test step by step, with screenshots and DOM snapshots.

### Try it

Change the expected text in `LoginUiTest` (for example `"Invalid username or password"` to `"Wrong text"`), push, and watch the run fail with that test named in the report. Revert the change and push again to go back to green.

### Protect main (recommended)

To stop untested code reaching `main`, go to **Settings > Branches > Add branch protection rule** (or **Rulesets**) for `main`. Require a pull request and require the **UI and API tests** check to pass. Changes then go through a branch and pull request, and can only merge when all tests are green.

## Keeping versions in step

The Docker image tag in `.github/workflows/tests.yml` (`v1.65.1-noble`) must match `playwright.version` in `pom.xml`. That way the workflow uses the browsers already in the image instead of downloading them. When you upgrade Playwright, change both.

## Design choices

- **Page Object Model:** locators live in `pages/`, so a UI change means one fix in one place.
- **User-facing locators** (`getByRole`, `getByLabel`) and web-first assertions (`assertThat(...)`), which wait automatically, so there are no `sleep` calls.
- **Independent tests:** every UI test gets a fresh browser context, and test data uses unique names, so tests don't depend on run order.
- **Secrets outside the repo:** `.env` locally and repository secrets on GitHub, both read by `Config`.
- **Traces only on failure:** a failing test leaves evidence, and passing runs stay light.
