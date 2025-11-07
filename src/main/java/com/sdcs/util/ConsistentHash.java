package com.sdcs.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * Consistent hashing implementation for distributing keys across nodes
 */
public class ConsistentHash {
    private final SortedMap<Long, String> circle = new TreeMap<>();
    private final int numberOfReplicas;
    private final List<String> nodes;

    public ConsistentHash(List<String> nodes, int numberOfReplicas) {
        this.nodes = nodes;
        this.numberOfReplicas = numberOfReplicas;
        
        for (String node : nodes) {
            add(node);
        }
    }

    private void add(String node) {
        for (int i = 0; i < numberOfReplicas; i++) {
            long hash = hash(node + ":" + i);
            circle.put(hash, node);
        }
    }

    /**
     * Get the node responsible for the given key
     */
    public String getNode(String key) {
        if (circle.isEmpty()) {
            return null;
        }
        
        long hash = hash(key);
        
        if (!circle.containsKey(hash)) {
            SortedMap<Long, String> tailMap = circle.tailMap(hash);
            hash = tailMap.isEmpty() ? circle.firstKey() : tailMap.firstKey();
        }
        
        return circle.get(hash);
    }

    /**
     * Hash function using MD5
     */
    private long hash(String key) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(key.getBytes(StandardCharsets.UTF_8));
            long hash = 0;
            for (int i = 0; i < 4; i++) {
                hash <<= 8;
                hash |= (digest[i] & 0xFF);
            }
            return hash;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public List<String> getNodes() {
        return nodes;
    }
}
