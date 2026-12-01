package com.example.statsportal;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.atomic.AtomicInteger;

/** In-memory storage. Data resets every time the app starts. */
public final class DatasetStore {

    private final Map<Integer, Dataset> datasets = new ConcurrentSkipListMap<>();
    private final AtomicInteger nextId = new AtomicInteger(1);

    /** Demo figures only, not official statistics. */
    public static DatasetStore withSampleData() {
        DatasetStore store = new DatasetStore();
        store.add("Registered unemployment rate (%)", "PL41", 2025, 3.1);
        store.add("Average monthly wage (PLN)", "PL91", 2025, 10450.0);
        store.add("Population (thousands)", "PL21", 2025, 3430.5);
        return store;
    }

    public Dataset add(String name, String regionCode, int year, double value) {
        int id = nextId.getAndIncrement();
        Dataset dataset = new Dataset(id, name, regionCode, year, value);
        datasets.put(id, dataset);
        return dataset;
    }

    public List<Dataset> all() {
        return new ArrayList<>(datasets.values());
    }

    public Optional<Dataset> find(int id) {
        return Optional.ofNullable(datasets.get(id));
    }
}
