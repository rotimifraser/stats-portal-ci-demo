package com.example.statsportal.pages;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;

/** Page object for /datasets: the table of datasets and the "Add dataset" form. */
public class DatasetsPage {

    private final Page page;

    public DatasetsPage(Page page) {
        this.page = page;
    }

    public Locator heading() {
        return page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Datasets").setExact(true));
    }

    public Locator currentUser() {
        return page.getByTestId("current-user");
    }

    public Locator successMessage() {
        return page.getByRole(AriaRole.STATUS);
    }

    public Locator validationErrors() {
        return page.getByRole(AriaRole.ALERT);
    }

    /** Table rows whose text contains the dataset name. */
    public Locator rowFor(String datasetName) {
        return page.getByTestId("datasets-table")
                .getByRole(AriaRole.ROW)
                .filter(new Locator.FilterOptions().setHasText(datasetName));
    }

    public void addDataset(String name, String regionCode, String year, String value) {
        field("Name").fill(name);
        field("Region").selectOption(regionCode);
        field("Year").fill(year);
        field("Value").fill(value);
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Add dataset")).click();
    }

    private Locator field(String label) {
        return page.getByLabel(label, new Page.GetByLabelOptions().setExact(true));
    }
}
