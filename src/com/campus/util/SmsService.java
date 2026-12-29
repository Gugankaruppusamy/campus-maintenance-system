package com.campus.util;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Sends real text messages via a paid SMS gateway. Uses Java's built-in
 * HttpClient (no extra jar needed).
 *
 * Two providers are supported — pick with sms.provider:
 *  - "twilio"   (default) — works globally, but its free trial can only text
 *                verified numbers, and India additionally requires DLT
 *                registration for a message to actually reach a handset even
 *                after Twilio's API accepts it.
 *  - "fast2sms" — an India-focused gateway. Its "q" (Quick SMS) route is
 *                built for exactly this kind of testing/development use and
 *                does not require DLT registration, which is why it's the
 *                easier path for a student project sending to Indian numbers.
 *
 * If neither is configured, the app just skips SMS silently; in-app
 * notifications and email (if configured) still work independently.
 */
public class SmsService {

    private static final String PROVIDER = System.getProperty("sms.provider", "twilio").trim().toLowerCase();

    // ---- Twilio config ----
    private static final String ACCOUNT_SID = System.getProperty("sms.accountSid", "");
    private static final String AUTH_TOKEN = System.getProperty("sms.authToken", "");
    private static final String FROM_NUMBER = System.getProperty("sms.fromNumber", "");
    private static final String TWILIO_API_BASE_URL = System.getProperty("sms.apiBaseUrl", "https://api.twilio.com");

    // ---- Fast2SMS config ----
    private static final String FAST2SMS_API_KEY = System.getProperty("sms.fast2sms.apiKey", "");
    private static final String FAST2SMS_ROUTE = System.getProperty("sms.fast2sms.route", "q");
    private static final String FAST2SMS_API_BASE_URL = System.getProperty("sms.fast2sms.apiBaseUrl", "https://www.fast2sms.com");

    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .build();

    private static final ExecutorService POOL = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "sms-sender");
        t.setDaemon(true);
        return t;
    });

    public static boolean isConfigured() {
        if (PROVIDER.equals("fast2sms")) return !FAST2SMS_API_KEY.isEmpty();
        return !ACCOUNT_SID.isEmpty() && !AUTH_TOKEN.isEmpty() && !FROM_NUMBER.isEmpty();
    }

    /** Fire-and-forget send. Failures are logged, never thrown back at the caller. */
    public static void sendAsync(String toPhoneRaw, String message) {
        if (!isConfigured()) return;
        if (toPhoneRaw == null || toPhoneRaw.isEmpty()) return;
        POOL.submit(() -> {
            try {
                if (PROVIDER.equals("fast2sms")) sendViaFast2Sms(toPhoneRaw, message);
                else sendViaTwilio(toPhoneRaw, message);
            } catch (Exception e) {
                System.out.println("[sms] FAILED to send to " + toPhoneRaw + ": " + e.getMessage());
            }
        });
    }

    private static void sendViaTwilio(String toPhoneRaw, String message) throws Exception {
        String to = PhoneUtil.toE164(toPhoneRaw);
        String form = "To=" + urlEncode(to) + "&From=" + urlEncode(FROM_NUMBER) + "&Body=" + urlEncode(message);

        String auth = Base64.getEncoder().encodeToString((ACCOUNT_SID + ":" + AUTH_TOKEN).getBytes(StandardCharsets.UTF_8));

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(TWILIO_API_BASE_URL + "/2010-04-01/Accounts/" + ACCOUNT_SID + "/Messages.json"))
                .header("Authorization", "Basic " + auth)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .timeout(Duration.ofSeconds(8))
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();

        HttpResponse<String> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() >= 200 && response.statusCode() < 300) {
            System.out.println("[sms] sent via Twilio to " + to);
        } else {
            System.out.println("[sms] FAILED via Twilio to " + to + " \u2014 HTTP " + response.statusCode() + ": " + response.body());
        }
    }

    private static void sendViaFast2Sms(String toPhoneRaw, String message) throws Exception {
        String to = PhoneUtil.toLocalTenDigit(toPhoneRaw);
        String form = "route=" + urlEncode(FAST2SMS_ROUTE)
                + "&message=" + urlEncode(message)
                + "&language=english"
                + "&flash=0"
                + "&numbers=" + urlEncode(to);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(FAST2SMS_API_BASE_URL + "/dev/bulkV2"))
                .header("authorization", FAST2SMS_API_KEY)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("Cache-Control", "no-cache")
                .timeout(Duration.ofSeconds(8))
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();

        HttpResponse<String> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());

        // Fast2SMS always answers HTTP 200 - success/failure is in the JSON body's "return" field.
        if (response.statusCode() == 200 && response.body().contains("\"return\":true")) {
            System.out.println("[sms] sent via Fast2SMS to " + to);
        } else {
            System.out.println("[sms] FAILED via Fast2SMS to " + to + " \u2014 HTTP " + response.statusCode() + ": " + response.body());
        }
    }

    private static String urlEncode(String s) throws Exception {
        return URLEncoder.encode(s, StandardCharsets.UTF_8.toString());
    }
}
