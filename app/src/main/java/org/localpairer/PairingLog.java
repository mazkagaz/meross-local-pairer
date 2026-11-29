package org.localpairer;

import android.util.Log;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Bounded in-memory log for pairing diagnostics. Always mirrored to logcat;
 * only retained for the copy-to-clipboard action when the user enabled it.
 */
public final class PairingLog {
    private static final String LOG_TAG = "MerossPairing";
    private static final int MAX_LINES = 2000;
    private static final List<String> LINES = new ArrayList<>();
    private static final SimpleDateFormat TIME_FORMAT =
            new SimpleDateFormat("HH:mm:ss.SSS", Locale.US);

    private static volatile boolean enabled = false;

    private PairingLog() {
    }

    public static void setEnabled(boolean value) {
        enabled = value;
    }

    public static boolean isEnabled() {
        return enabled;
    }

    public static void log(String area, String message) {
        String line;
        synchronized (TIME_FORMAT) {
            line = TIME_FORMAT.format(new Date()) + " [" + area + "] " + message;
        }
        if (!enabled) {
            return;
        }
        Log.d(LOG_TAG, line);
        synchronized (LINES) {
            LINES.add(line);
            while (LINES.size() > MAX_LINES) {
                LINES.remove(0);
            }
        }
    }

    public static String dump() {
        StringBuilder builder = new StringBuilder();
        builder.append("Meross Local Pairer ").append(BuildConfig.VERSION_NAME)
                .append(" - pairing log\n");
        synchronized (LINES) {
            for (String line : LINES) {
                builder.append(redact(line)).append('\n');
            }
        }
        return builder.toString();
    }

    /** Remove identifiers before the log is copied off the device. */
    static String redact(String line) {
        if (line == null) {
            return "";
        }
        return line
                .replaceAll("(?i)(ssid=)[^ ]+", "$1<redacted>")
                .replaceAll("(?i)(bssid=)[^ ]+", "$1<redacted>")
                .replaceAll("(?i)(mac=)[^ ]+", "$1<redacted>")
                .replaceAll("(?i)(uuid=)[^ ]+", "$1<redacted>")
                .replaceAll("(?i)([0-9a-f]{2}:){5}[0-9a-f]{2}", "<mac>")
                .replaceAll("(?i)\\b[0-9a-f]{24,}\\b", "<id>");
    }

    public static void clear() {
        synchronized (LINES) {
            LINES.clear();
        }
    }
}
