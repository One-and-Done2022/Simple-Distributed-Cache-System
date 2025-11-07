package com.sdcs;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sdcs.cache.Cache;
import com.sdcs.cache.CacheImpl;
import com.sdcs.util.ConsistentHash;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

/**
 * Main cache server class
 */
public class CacheServer {
    private final int port;
    private final Cache cache;
    private final ConsistentHash consistentHash;
    private final String currentNode;
    private final Gson gson;
    private HttpServer server;

    public CacheServer(int port, List<String> allNodes) {
        this.port = port;
        this.cache = new CacheImpl();
        this.currentNode = "node-" + port;
        this.consistentHash = new ConsistentHash(allNodes, 150);
        this.gson = new Gson();
    }

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", new RequestHandler());
        server.setExecutor(Executors.newFixedThreadPool(10));
        server.start();
        System.out.println("Cache server started on port " + port);
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    /**
     * Main HTTP request handler
     */
    class RequestHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String method = exchange.getRequestMethod();
            String path = exchange.getRequestURI().getPath();

            try {
                switch (method) {
                    case "POST":
                        handlePost(exchange);
                        break;
                    case "GET":
                        handleGet(exchange, path);
                        break;
                    case "DELETE":
                        handleDelete(exchange, path);
                        break;
                    default:
                        sendResponse(exchange, 405, "Method Not Allowed");
                }
            } catch (Exception e) {
                e.printStackTrace();
                sendResponse(exchange, 500, "Internal Server Error");
            }
        }

        private void handlePost(HttpExchange exchange) throws IOException {
            String body = readRequestBody(exchange);
            
            try {
                JsonObject jsonObject = JsonParser.parseString(body).getAsJsonObject();
                
                for (Map.Entry<String, JsonElement> entry : jsonObject.entrySet()) {
                    String key = entry.getKey();
                    JsonElement value = entry.getValue();
                    
                    String targetNode = consistentHash.getNode(key);
                    
                    if (targetNode.equals(currentNode)) {
                        // Store locally
                        cache.put(key, value);
                    } else {
                        // Forward to target node
                        forwardPost(targetNode, key, value);
                    }
                }
                
                sendResponse(exchange, 200, "");
            } catch (Exception e) {
                e.printStackTrace();
                sendResponse(exchange, 400, "Bad Request");
            }
        }

        private void handleGet(HttpExchange exchange, String path) throws IOException {
            String key = path.substring(1); // Remove leading "/"
            
            if (key.isEmpty()) {
                sendResponse(exchange, 400, "Bad Request");
                return;
            }

            String targetNode = consistentHash.getNode(key);
            
            if (targetNode.equals(currentNode)) {
                // Get from local cache
                Object value = cache.get(key);
                if (value != null) {
                    JsonObject result = new JsonObject();
                    result.add(key, (JsonElement) value);
                    sendJsonResponse(exchange, 200, result);
                } else {
                    sendResponse(exchange, 404, "");
                }
            } else {
                // Forward to target node
                String result = forwardGet(targetNode, key);
                if (result != null) {
                    sendResponse(exchange, 200, result);
                } else {
                    sendResponse(exchange, 404, "");
                }
            }
        }

        private void handleDelete(HttpExchange exchange, String path) throws IOException {
            String key = path.substring(1); // Remove leading "/"
            
            if (key.isEmpty()) {
                sendResponse(exchange, 400, "Bad Request");
                return;
            }

            String targetNode = consistentHash.getNode(key);
            
            if (targetNode.equals(currentNode)) {
                // Delete from local cache
                int count = cache.delete(key);
                sendResponse(exchange, 200, String.valueOf(count));
            } else {
                // Forward to target node
                int count = forwardDelete(targetNode, key);
                sendResponse(exchange, 200, String.valueOf(count));
            }
        }

        private void forwardPost(String targetNode, String key, JsonElement value) throws IOException {
            int targetPort = Integer.parseInt(targetNode.replace("node-", ""));
            String urlString = "http://127.0.0.1:" + targetPort + "/";
            
            JsonObject payload = new JsonObject();
            payload.add(key, value);
            
            HttpURLConnection conn = (HttpURLConnection) new URL(urlString).openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            conn.setDoOutput(true);
            
            try (OutputStream os = conn.getOutputStream()) {
                byte[] input = gson.toJson(payload).getBytes(StandardCharsets.UTF_8);
                os.write(input, 0, input.length);
            }
            
            conn.getResponseCode();
            conn.disconnect();
        }

        private String forwardGet(String targetNode, String key) throws IOException {
            int targetPort = Integer.parseInt(targetNode.replace("node-", ""));
            String urlString = "http://127.0.0.1:" + targetPort + "/" + key;
            
            HttpURLConnection conn = (HttpURLConnection) new URL(urlString).openConnection();
            conn.setRequestMethod("GET");
            
            int responseCode = conn.getResponseCode();
            if (responseCode == 200) {
                BufferedReader in = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder response = new StringBuilder();
                String line;
                while ((line = in.readLine()) != null) {
                    response.append(line);
                }
                in.close();
                conn.disconnect();
                return response.toString();
            } else {
                conn.disconnect();
                return null;
            }
        }

        private int forwardDelete(String targetNode, String key) throws IOException {
            int targetPort = Integer.parseInt(targetNode.replace("node-", ""));
            String urlString = "http://127.0.0.1:" + targetPort + "/" + key;
            
            HttpURLConnection conn = (HttpURLConnection) new URL(urlString).openConnection();
            conn.setRequestMethod("DELETE");
            
            int responseCode = conn.getResponseCode();
            if (responseCode == 200) {
                BufferedReader in = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                String result = in.readLine();
                in.close();
                conn.disconnect();
                return Integer.parseInt(result);
            } else {
                conn.disconnect();
                return 0;
            }
        }

        private String readRequestBody(HttpExchange exchange) throws IOException {
            InputStreamReader isr = new InputStreamReader(exchange.getRequestBody(), StandardCharsets.UTF_8);
            BufferedReader br = new BufferedReader(isr);
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line);
            }
            return sb.toString();
        }

        private void sendResponse(HttpExchange exchange, int statusCode, String response) throws IOException {
            byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
            exchange.sendResponseHeaders(statusCode, bytes.length);
            OutputStream os = exchange.getResponseBody();
            os.write(bytes);
            os.close();
        }

        private void sendJsonResponse(HttpExchange exchange, int statusCode, JsonObject json) throws IOException {
            sendResponse(exchange, statusCode, gson.toJson(json));
        }
    }

    public static void main(String[] args) throws IOException {
        if (args.length < 2) {
            System.err.println("Usage: java CacheServer <port> <total_nodes>");
            System.exit(1);
        }

        int port = Integer.parseInt(args[0]);
        int totalNodes = Integer.parseInt(args[1]);

        // Build list of all nodes
        List<String> allNodes = new ArrayList<>();
        for (int i = 0; i < totalNodes; i++) {
            allNodes.add("node-" + (9527 + i));
        }

        CacheServer server = new CacheServer(port, allNodes);
        server.start();

        // Add shutdown hook
        Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
    }
}
