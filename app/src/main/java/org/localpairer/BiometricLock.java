package org.localpairer;

import android.content.Context;
import android.os.SystemClock;
import android.widget.Toast;

import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.FragmentActivity;

import java.util.concurrent.Executor;

import javax.crypto.Cipher;

/**
 * App-level biometric gate. The Keystore remains the storage protection; this
 * gate prevents the UI and the stored secrets from being used while the app is
 * locked or has been in the background for too long.
 */
public final class BiometricLock {
    private static final long BACKGROUND_TIMEOUT_MS = 60_000L;
    private static final int AUTHENTICATORS =
            BiometricManager.Authenticators.BIOMETRIC_STRONG;

    private static volatile boolean locked = true;
    private static volatile long backgroundAt;
    private static int startedActivities;

    private BiometricLock() {
    }

    static void resetForProcess(Context context) {
        SecureStore.lockSession();
        locked = isAvailable(context);
        backgroundAt = 0;
        startedActivities = 0;
    }

    static void onActivityStarted() {
        startedActivities++;
        if (startedActivities == 1 && backgroundAt > 0
                && SystemClock.elapsedRealtime() - backgroundAt
                > BACKGROUND_TIMEOUT_MS) {
            locked = true;
        }
        if (startedActivities == 1) {
            backgroundAt = 0;
        }
    }

    static void onActivityStopped() {
        if (startedActivities > 0) {
            startedActivities--;
        }
        if (startedActivities == 0) {
            backgroundAt = SystemClock.elapsedRealtime();
        }
    }

    static boolean isAvailable(Context context) {
        return BiometricManager.from(context).canAuthenticate(AUTHENTICATORS)
                == BiometricManager.BIOMETRIC_SUCCESS;
    }

    public static boolean isLocked(Context context) {
        return locked && isAvailable(context);
    }

    static void lock() {
        SecureStore.lockSession();
        locked = true;
    }

    static void unlock() {
        locked = false;
        backgroundAt = 0;
    }

    static boolean isLockedForTest() {
        return locked;
    }

    static void resetForProcessForTest() {
        locked = true;
        backgroundAt = 0;
        startedActivities = 0;
    }

    public static void ensureUnlocked(FragmentActivity activity, Runnable onUnlocked) {
        if (!isLocked(activity)) {
            unlock();
            onUnlocked.run();
            return;
        }
        SecureStore.SessionChallenge challenge = SecureStore.prepareAuthentication(activity);
        if (challenge == null) {
            Toast.makeText(activity,
                    "Unable to prepare the secure session.", Toast.LENGTH_LONG).show();
            if (activity instanceof LockActivity) {
                activity.finishAffinity();
            }
            return;
        }
        Executor executor = ContextCompat.getMainExecutor(activity);
        BiometricPrompt prompt = new BiometricPrompt(activity, executor,
                new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(
                            BiometricPrompt.AuthenticationResult result) {
                        Cipher cipher = result.getCryptoObject() == null
                                ? challenge.cipher
                                : result.getCryptoObject().getCipher();
                        if (!SecureStore.completeAuthentication(
                                activity, challenge, cipher)) {
                            Toast.makeText(activity,
                                    "Unable to open the secure session.",
                                    Toast.LENGTH_LONG).show();
                            return;
                        }
                        unlock();
                        onUnlocked.run();
                    }

                    @Override
                    public void onAuthenticationError(int code, CharSequence message) {
                        Toast.makeText(activity,
                                "Authentication is required to use Meross Local Pairer.",
                                Toast.LENGTH_LONG).show();
                        if (activity instanceof LockActivity) {
                            activity.finishAffinity();
                        }
                    }
                });
        BiometricPrompt.PromptInfo info = new BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock Meross Local Pairer")
                .setSubtitle("Confirm your identity to access broker credentials")
                .setAllowedAuthenticators(AUTHENTICATORS)
                .setNegativeButtonText("Cancel")
                .build();
        prompt.authenticate(info,
                new BiometricPrompt.CryptoObject(challenge.cipher));
    }
}
