import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * TaskSentinel (Java)
 * ---------------------------------------
 * Logs in, polls a page or API on a loop, and sends a Telegram
 * message the moment a NEW item appears that wasn't there before.
 *
 * SETUP REQUIRED before this will work — see SETUP.md in this folder.
 * You must fill in the CONFIG values below (or set them as env vars)
 * and finish the login() and getCurrentTasks() methods.
 *
 * Dependency: org.json (see SETUP.md for how to get the jar).
 * Everything else uses Java's built-in java.net.http.HttpClient
 * (Java 11+), so there's nothing else to install.
 */
public class TaskSentinel {

    // ============== CONFIG — fill these in, or set as env vars ==============
    static final String SITE_EMAIL = env("SITE_EMAIL", "your_email@example.com");
    static final String SITE_PASSWORD = env("SITE_PASSWORD", "your_password");

    static final String TELEGRAM_BOT_TOKEN = env("TELEGRAM_BOT_TOKEN", "123456:ABC-your-bot-token");
    static final String TELEGRAM_CHAT_ID = env("TELEGRAM_CHAT_ID", "your_chat_id");

    static final int CHECK_INTERVAL_SECONDS = 90; // don't go much lower than 60 — be a good citizen of the target site
    static final String SEEN_TASKS_FILE = "seen_items.txt";
    static final String BASE_URL = "https://example.com"; // TODO: set to your target site
    // ===========================================================================

    // Cookie-aware HTTP client — this is what keeps you "logged in" between requests
    static final CookieManager cookieManager = new CookieManager();
    static final HttpClient client;
    static {
        cookieManager.setCookiePolicy(CookiePolicy.ACCEPT_ALL);
        client = HttpClient.newBuilder()
                .cookieHandler(cookieManager)
                .build();
    }

    static String env(String key, String fallback) {
        String v = System.getenv(key);
        return (v == null || v.isEmpty()) ? fallback : v;
    }

    /**
     * TODO: Fill this in using what you find in your browser's Network tab
     * (see SETUP.md, Step 1).
     *
     * Typically a POST to something like https://remotetaskpesa.com/api/auth/login
     * with a JSON body of {"email": ..., "password": ...}. The HttpClient's
     * cookie handler will automatically store the session cookie it gets back.
     *
     * Example:
     *
     *   JSONObject body = new JSONObject();
     *   body.put("email", SITE_EMAIL);
     *   body.put("password", SITE_PASSWORD);
     *
     *   HttpRequest req = HttpRequest.newBuilder()
     *       .uri(URI.create(BASE_URL + "/api/auth/login"))
     *       .header("Content-Type", "application/json")
     *       .POST(BodyPublishers.ofString(body.toString()))
     *       .build();
     *
     *   HttpResponse<String> resp = client.send(req, BodyHandlers.ofString());
     *   if (resp.statusCode() >= 400) {
     *       throw new IOException("Login failed: HTTP " + resp.statusCode());
     *   }
     */
    static void login() throws Exception {
        throw new UnsupportedOperationException("Fill in login() using SETUP.md instructions");
    }

    /**
     * TODO: Fill this in using what you find in your browser's Network tab
     * (see SETUP.md, Step 2).
     *
     * Should return a set of unique task identifiers currently available.
     *
     * Example if the dashboard calls a JSON API:
     *
     *   HttpRequest req = HttpRequest.newBuilder()
     *       .uri(URI.create(BASE_URL + "/api/tasks"))
     *       .GET()
     *       .build();
     *   HttpResponse<String> resp = client.send(req, BodyHandlers.ofString());
     *   JSONObject data = new JSONObject(resp.body());
     *   JSONArray tasks = data.getJSONArray("tasks");
     *   Set<String> ids = new HashSet<>();
     *   for (int i = 0; i < tasks.length(); i++) {
     *       ids.add(tasks.getJSONObject(i).get("id").toString());
     *   }
     *   return ids;
     */
    static Set<String> getCurrentTasks() throws Exception {
        throw new UnsupportedOperationException("Fill in getCurrentTasks() using SETUP.md instructions");
    }

    static void sendTelegram(String message) {
        try {
            String url = "https://api.telegram.org/bot" + TELEGRAM_BOT_TOKEN + "/sendMessage";
            String form = "chat_id=" + java.net.URLEncoder.encode(TELEGRAM_CHAT_ID, StandardCharsets.UTF_8)
                    + "&text=" + java.net.URLEncoder.encode(message, StandardCharsets.UTF_8);

            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(BodyPublishers.ofString(form))
                    .build();

            HttpResponse<String> resp = client.send(req, BodyHandlers.ofString());
            if (resp.statusCode() >= 400) {
                System.err.println("[!] Telegram API error: HTTP " + resp.statusCode() + " " + resp.body());
            }
        } catch (Exception e) {
            System.err.println("[!] Failed to send Telegram message: " + e.getMessage());
        }
    }

    static Set<String> loadSeen() {
        try {
            Path p = Paths.get(SEEN_TASKS_FILE);
            if (Files.exists(p)) {
                return new HashSet<>(Files.readAllLines(p, StandardCharsets.UTF_8));
            }
        } catch (IOException e) {
            System.err.println("[!] Could not read seen tasks file: " + e.getMessage());
        }
        return new HashSet<>();
    }

    static void saveSeen(Set<String> seen) {
        try {
            Files.write(Paths.get(SEEN_TASKS_FILE), seen, StandardCharsets.UTF_8);
        } catch (IOException e) {
            System.err.println("[!] Could not save seen tasks file: " + e.getMessage());
        }
    }

    public static void main(String[] args) throws Exception {
        System.out.println("[*] Logging in...");
        login();
        System.out.println("[*] Logged in. Starting watch loop.");

        Set<String> seen = loadSeen();
        int consecutiveErrors = 0;

        while (true) {
            try {
                Set<String> current = getCurrentTasks();
                Set<String> newTasks = new HashSet<>(current);
                newTasks.removeAll(seen);

                if (!newTasks.isEmpty()) {
                    System.out.println("[+] New task(s) found: " + newTasks);
                    sendTelegram("🔔 " + newTasks.size() + " new item(s) available:\n"
                            + BASE_URL);
                }

                seen.addAll(current);
                saveSeen(seen);
                consecutiveErrors = 0;

            } catch (Exception e) {
                consecutiveErrors++;
                System.err.println("[!] Error during check: " + e.getMessage());

                if (consecutiveErrors >= 3) {
                    System.out.println("[*] Too many errors, re-logging in...");
                    try {
                        login();
                        consecutiveErrors = 0;
                    } catch (Exception loginErr) {
                        System.err.println("[!] Re-login failed: " + loginErr.getMessage());
                    }
                }
            }

            Thread.sleep(CHECK_INTERVAL_SECONDS * 1000L);
        }
    }
}
