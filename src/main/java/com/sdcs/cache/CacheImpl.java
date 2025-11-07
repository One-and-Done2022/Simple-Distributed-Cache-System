package com.sdcs.cache;

import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe implementation of Cache interface using ConcurrentHashMap
 */
public class CacheImpl implements Cache {
    private final ConcurrentHashMap<String, Object> storage;

    public CacheImpl() {
        this.storage = new ConcurrentHashMap<>();
    }

    @Override
    public void put(String key, Object value) {
        storage.put(key, value);
    }

    @Override
    public Object get(String key) {
        return storage.get(key);
    }

    @Override
    public int delete(String key) {
        return storage.remove(key) != null ? 1 : 0;
    }

    @Override
    public boolean containsKey(String key) {
        return storage.containsKey(key);
    }
}
