package com.sdcs.cache;

/**
 * Cache interface for key-value storage
 */
public interface Cache {
    /**
     * Store a key-value pair in cache
     * @param key The key
     * @param value The value (JSON object or primitive)
     */
    void put(String key, Object value);

    /**
     * Get value by key
     * @param key The key
     * @return The value, or null if not found
     */
    Object get(String key);

    /**
     * Delete a key-value pair
     * @param key The key to delete
     * @return 1 if deleted, 0 if key not found
     */
    int delete(String key);

    /**
     * Check if key exists
     * @param key The key
     * @return true if exists, false otherwise
     */
    boolean containsKey(String key);
}
