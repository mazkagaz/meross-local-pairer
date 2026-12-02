package org.localpairer;

import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Bounded in-memory log for pairing diagnostics.
 *
 * <p>The retained log is always sanitized. Identifiers that are useful for
 * correlating events are replaced by a per-session token, so two occurrences
 * of the same value can be matched without exposing the value itself. Only a
 * local {@code dev} build may mirror raw identifiers to logcat; distributed
 * builds mirror the sanitized line.</p>
 */
public final class PairingLog {
    private static final String LOG_TAG = "MerossPairing";
    private static final int MAX_LINES = 2000;
    private static final int TOKEN_BYTES = 6;
    private static final List<String> LINES = new ArrayList<>();
    private static final SimpleDateFormat TIME_FORMAT =
            new SimpleDateFormat("HH:mm:ss.SSS", Locale.US);
    private static final SecureRandom RANDOM = new SecureRandom();

    private static volatile boolean enabled = false;
    private static volatile byte[] sessionSalt = newSalt();
    private static volatile boolean rawWarningLogged = false;

    private PairingLog() {
    }

    /** Categories used to keep tokens from different domains distinct. */
    public enum SensitiveKind {
        SSID,
        BSSID,
        MAC,
        UUID,
        USER_ID,
        DEVICE_NAME,
        HOST,
        IP,
        URL,
        EMAIL,
        TOKEN,
        KEY,
        PASSWORD,
        MESSAGE_ID
    }

    /** A value that must never be retained in clear text. */
    public static final class SensitiveValue {
        private final SensitiveKind kind;
        private final String value;

        private SensitiveValue(SensitiveKind kind, String value) {
            this.kind = kind;
            this.value = value;
        }

        public String safe() {
            return token(kind, value);
        }

        public String raw() {
            return value == null ? "" : value;
        }
    }

    /**
     * Structured log event. Call {@link #log()} once the fields are set.
     */
    public static final class Event {
        private final String area;
        private final String message;
        private final List<String> safeFields = new ArrayList<>();
        private final List<String> rawFields = new ArrayList<>();

        private Event(String area, String message) {
            this.area = area == null ? "" : area;
            this.message = message == null ? "" : message;
        }

        public Event field(String key, Object value) {
            String raw = value == null ? "" : String.valueOf(value);
            safeFields.add(renderField(key, sanitizeText(raw)));
            rawFields.add(renderField(key, raw));
            return this;
        }

        /**
         * Field whose value is known to be safe and must not be altered, such
         * as a public certificate fingerprint or a firmware version.
         */
        public Event fieldExact(String key, Object value) {
            String raw = value == null ? "" : String.valueOf(value);
            safeFields.add(renderField(key, raw));
            rawFields.add(renderField(key, raw));
            return this;
        }

        public Event sensitive(String key, SensitiveKind kind, String value) {
            SensitiveValue sensitive = PairingLog.sensitive(kind, value);
            safeFields.add(renderField(key, sensitive.safe()));
            rawFields.add(renderField(key, sensitive.raw()));
            return this;
        }

        public Event payload(JSONObject payload) {
            String summary = PayloadSummary.of(payload);
            // A summary never contains raw payload values, including in a dev
            // build: payloads can contain secrets such as Wi-Fi passwords.
            fieldExact("payload", summary);
            return this;
        }

        public Event payload(String json) {
            if (json == null) {
                fieldExact("payload", "null");
                return this;
            }
            try {
                return payload(new JSONObject(json));
            } catch (Exception ignored) {
                fieldExact("payload", "unparsed bytes="
                        + json.getBytes(StandardCharsets.UTF_8).length);
                return this;
            }
        }

        public Event error(Throwable error) {
            if (error == null) {
                return this;
            }
            field("error", error.getClass().getSimpleName());
            String detail = error.getMessage();
            if (detail != null && !detail.isEmpty()) {
                field("detail", detail);
            }
            return this;
        }

        public void log() {
            PairingLog.logEvent(this);
        }

        private String render(String prefix, boolean raw) {
            StringBuilder builder = new StringBuilder(prefix);
            builder.append(raw ? message : sanitizeText(message));
            List<String> fields = raw ? rawFields : safeFields;
            for (String field : fields) {
                builder.append(' ').append(field);
            }
            return builder.toString();
        }
    }

    public static SensitiveValue sensitive(SensitiveKind kind, String value) {
        return new SensitiveValue(kind, value);
    }

    public static Event event(String area, String message) {
        return new Event(area, message);
    }

    /**
     * Log an exception without exposing its raw message or stack trace in a
     * distributed build. The local dev build keeps the full stack.
     */
    public static void logException(String tag, String message, Throwable error) {
        logThrowable(Log.ERROR, tag, message, error);
    }

    public static void logWarning(String tag, String message, Throwable error) {
        logThrowable(Log.WARN, tag, message, error);
    }

    private static void logThrowable(
            int priority, String tag, String message, Throwable error) {
        String safeMessage = sanitizeText(message);
        String detail = error == null ? "" : sanitizeText(error.getMessage());
        String errorType = error == null ? "" : " (" + error.getClass().getSimpleName() + ")";
        String safeLine = prefix(tag) + safeMessage + errorType
                + (detail.isEmpty() ? "" : ": " + detail);
        if (BuildConfig.RAW_PAIRING_LOGS) {
            if (priority == Log.WARN) {
                Log.w(tag, safeMessage, error);
            } else {
                Log.e(tag, safeMessage, error);
            }
        } else {
            Log.println(priority, tag, safeMessage + errorType
                    + (detail.isEmpty() ? "" : ": " + detail));
        }
        if (enabled) {
            append(safeLine);
        }
    }

    public static void setEnabled(boolean value) {
        enabled = value;
        if (value && BuildConfig.RAW_PAIRING_LOGS && !rawWarningLogged) {
            rawWarningLogged = true;
            Log.w(LOG_TAG, "RAW pairing logs enabled: local dev build only; "
                    + "the copied log remains sanitized");
        }
    }

    public static boolean isEnabled() {
        return enabled;
    }

    /**
     * Legacy free-text entry point. Prefer {@link #event(String, String)} and
     * {@link Event#sensitive(String, SensitiveKind, String)}: a plain string
     * cannot be reliably classified as sensitive.
     */
    public static void log(String area, String message) {
        if (!enabled) {
            return;
        }
        String rawMessage = message == null ? "" : message;
        String prefix = prefix(area);
        String safeLine = prefix + sanitizeText(rawMessage);
        if (BuildConfig.RAW_PAIRING_LOGS) {
            Log.d(LOG_TAG, prefix + rawMessage);
        } else {
            Log.d(LOG_TAG, safeLine);
        }
        append(safeLine);
    }

    static void logEvent(Event event) {
        if (!enabled) {
            return;
        }
        String prefix = prefix(event.area);
        String safeLine = event.render(prefix, false);
        if (BuildConfig.RAW_PAIRING_LOGS) {
            // The paired copy is always the sanitized line.
            Log.d(LOG_TAG, event.render(prefix, true));
        } else {
            Log.d(LOG_TAG, safeLine);
        }
        append(safeLine);
    }

    public static String dump() {
        StringBuilder builder = new StringBuilder();
        builder.append("Meross Local Pairer ").append(BuildConfig.VERSION_NAME)
                .append(" - pairing log\n");
        synchronized (LINES) {
            for (String line : LINES) {
                builder.append(line).append('\n');
            }
        }
        return builder.toString();
    }

    /**
     * Remove identifiers from arbitrary text. Structured events should be
     * preferred; this method is a backstop for legacy free-text messages.
     */
    public static String sanitizeText(String text) {
        if (text == null) {
            return "";
        }
        String result = text.replaceAll("[\\r\\n]+", " ");
        result = result.replaceAll("(?i)\\bhttps?://[^\\s]+", "<url>");
        result = result.replaceAll(
                "(?i)[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}", "<email>");
        result = result.replaceAll(
                "(?i)(?:[0-9a-f]{2}:){5}[0-9a-f]{2}", "<mac>");
        result = result.replaceAll(
                "(?i)\\b[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\b",
                "<uuid>");
        result = result.replaceAll("(?i)\\b[0-9a-f]{24,}\\b", "<id>");
        // Meross identifiers are often long alphanumeric strings rather than
        // strict hex UUIDs.
        result = result.replaceAll(
                "(?i)\\b[A-Za-z0-9]{24,}\\b", "<id>");
        result = result.replaceAll(
                "\\b(?:\\d{1,3}\\.){3}\\d{1,3}\\b", "<ip>");
        result = result.replaceAll(
                "(?i)(?:[0-9a-f]{1,4}:){2,7}[0-9a-f]{1,4}", "<ip>");
        result = result.replaceAll(
                "(?i)((?:ssid|bssid|mac|uuid|userid|user_id|device|host|broker|ip|url|token|key|password|passwd|secret)=)[^\\s,;]+",
                "$1<redacted>");
        result = result.replaceAll(
                "(?i)((?:ssid|bssid|mac|uuid|userid|user_id|host|hostname|broker|ip|url|token|key|password|passwd|secret|name)\\s*:\\s*\"?)[^\\s,;\"}]+",
                "$1<redacted>");
        result = result.replaceAll(
                "(?i)((?:invalid\\s+)?broker\\s+address\\s*:\\s*)[^\\s,;]+",
                "$1<redacted>");
        result = result.replaceAll(
                "(?i)(UnknownHostException[: ]+)[^\\s,;]+", "$1<host>");
        return result;
    }

    /** Backwards-compatible name for the previous copy-time redaction. */
    static String redact(String line) {
        return sanitizeText(line);
    }

    public static void clear() {
        synchronized (LINES) {
            LINES.clear();
        }
        // A new session must not correlate with values from the previous one.
        sessionSalt = newSalt();
    }

    static String token(SensitiveKind kind, String value) {
        if (value == null || value.isEmpty()) {
            return "t:none";
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(sessionSalt, "HmacSHA256"));
            String domain = kind == null ? "VALUE" : kind.name();
            byte[] digest = mac.doFinal(
                    (domain + '\0' + value).getBytes(StandardCharsets.UTF_8));
            return "t:" + hex(digest, TOKEN_BYTES);
        } catch (Exception e) {
            return "t:error";
        }
    }

    private static String prefix(String area) {
        String time;
        synchronized (TIME_FORMAT) {
            time = TIME_FORMAT.format(new Date());
        }
        return time + " [" + (area == null ? "" : area) + "] ";
    }

    private static void append(String line) {
        synchronized (LINES) {
            LINES.add(line);
            while (LINES.size() > MAX_LINES) {
                LINES.remove(0);
            }
        }
    }

    private static String renderField(String key, String value) {
        String safeKey = key == null || key.isEmpty()
                ? "field" : key.replaceAll("[^A-Za-z0-9_.-]", "_");
        String safeValue = value == null ? "" : value
                .replace("\r", "\\r")
                .replace("\n", "\\n");
        if (safeValue.matches("[A-Za-z0-9_./:@+-]+")) {
            return safeKey + "=" + safeValue;
        }
        return safeKey + "=\"" + safeValue.replace("\"", "\\\"") + "\"";
    }

    private static byte[] newSalt() {
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        return salt;
    }

    private static String hex(byte[] bytes, int length) {
        StringBuilder builder = new StringBuilder(length * 2);
        for (int i = 0; i < length && i < bytes.length; i++) {
            builder.append(String.format(Locale.US, "%02x", bytes[i] & 0xff));
        }
        return builder.toString();
    }

    /**
     * Compact, value-free summary of a JSON payload. Known scalar diagnostic
     * fields keep their values; all other values are reduced to a type.
     */
    public static final class PayloadSummary {
        private static final Set<String> SAFE_KEYS = new HashSet<>(Arrays.asList(
                "namespace", "method", "payloadversion", "status", "online",
                "model", "type", "subtype", "version", "firmware", "hardware",
                "rc", "code", "channel", "timestamp", "time", "devicetype"));

        private PayloadSummary() {
        }

        public static String of(JSONObject payload) {
            if (payload == null) {
                return "null";
            }
            StringBuilder builder = new StringBuilder();
            appendObject(builder, payload, 0);
            builder.append(" bytes=")
                    .append(payload.toString().getBytes(StandardCharsets.UTF_8).length);
            return builder.toString();
        }

        private static void appendObject(
                StringBuilder builder, JSONObject object, int depth) {
            if (depth > 3) {
                builder.append("...");
                return;
            }
            List<String> keys = new ArrayList<>();
            Iterator<String> iterator = object.keys();
            while (iterator.hasNext()) {
                keys.add(iterator.next());
            }
            Collections.sort(keys);
            boolean first = true;
            for (String key : keys) {
                if (!first) {
                    builder.append(' ');
                }
                first = false;
                String safeKey = sanitizeText(key);
                Object value = object.opt(key);
                if (value instanceof JSONObject) {
                    builder.append(safeKey).append('{');
                    appendObject(builder, (JSONObject) value, depth + 1);
                    builder.append('}');
                } else if (value instanceof JSONArray) {
                    builder.append(safeKey).append('[')
                            .append(((JSONArray) value).length()).append(']');
                } else if (SAFE_KEYS.contains(key.toLowerCase(Locale.US))) {
                    builder.append(safeKey).append('=')
                            .append(sanitizeText(String.valueOf(value)));
                } else {
                    builder.append(safeKey).append(':').append(typeOf(value));
                }
            }
        }

        private static String typeOf(Object value) {
            if (value == null || value == JSONObject.NULL) {
                return "null";
            }
            if (value instanceof Number) {
                return "number";
            }
            if (value instanceof Boolean) {
                return "boolean";
            }
            if (value instanceof JSONObject) {
                return "object";
            }
            if (value instanceof JSONArray) {
                return "array";
            }
            return "string";
        }
    }
}
