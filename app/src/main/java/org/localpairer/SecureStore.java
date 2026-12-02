package org.localpairer;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import android.util.Log;

import androidx.security.crypto.EncryptedSharedPreferences;
import androidx.security.crypto.MasterKey;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.UnrecoverableKeyException;
import java.util.Map;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Keystore-backed storage for credentials and Wi-Fi passwords.
 *
 * A biometric-bound KEK wraps a random session key. The KEK requires a
 * CryptoObject, so the wrapped key is only available after an explicit
 * biometric prompt. The session key lives in memory until the app is locked.
 */
final class SecureStore {
    private static final String TAG = "SecureStore";
    private static final String FILE = "org.localpairer.secure_prefs_v3";
    private static final String LEGACY_FILE = "SecurePreferences";
    private static final String LEGACY_ALIAS = "adorsysKeyPair";
    private static final String ENCRYPTED_FILE = "org.localpairer.secure_prefs_v2";
    private static final String KEY_ALIAS = "localpairer_secret_store";
    private static final String KEK_ALIAS = "localpairer_secret_store_session_kek";
    private static final String WRAPPED_SESSION = "wrapped_session_key";
    private static final String SESSION_MIGRATED = "session_key_migrated";
    private static final String MIGRATED = "legacy_migrated";
    private static final String ENCRYPTED_MIGRATED = "encrypted_v2_migrated";
    private static final String SESSION_AAD = "localpairer-session-key-v1";

    private static SharedPreferences preferences;
    private static volatile SecretKey sessionKey;

    private SecureStore() {
    }

    static final class SessionChallenge {
        final Cipher cipher;
        final byte[] wrapped;
        final boolean create;

        SessionChallenge(Cipher cipher, byte[] wrapped, boolean create) {
            this.cipher = cipher;
            this.wrapped = wrapped;
            this.create = create;
        }
    }

    static synchronized String get(Context context, String key) {
        if (sessionKey == null && BiometricLock.isLockedForTest()) {
            return null;
        }
        SharedPreferences store = open(context);
        if (store == null) {
            return null;
        }
        String encrypted = store.getString(key, null);
        if (encrypted == null) {
            return null;
        }
        try {
            return decrypt(key, encrypted);
        } catch (Exception e) {
            PairingLog.logException(TAG, "Could not decrypt a stored secret.", e);
            return null;
        }
    }

    static synchronized boolean put(Context context, String key, String value) {
        if (sessionKey == null && BiometricLock.isLockedForTest()) {
            Log.w(TAG, "Secure storage is locked; refusing to persist a secret.");
            return false;
        }
        SharedPreferences store = open(context);
        if (store == null) {
            Log.e(TAG, "Secure storage unavailable; refusing to persist a secret.");
            return false;
        }
        try {
            return store.edit().putString(key, encrypt(key, value)).commit();
        } catch (Exception e) {
            PairingLog.logException(TAG, "Could not encrypt a secret.", e);
            return false;
        }
    }

    static synchronized void remove(Context context, String key) {
        SharedPreferences store = open(context);
        if (store != null) {
            store.edit().remove(key).apply();
        }
    }

    static synchronized SessionChallenge prepareAuthentication(Context context) {
        SharedPreferences store = open(context);
        if (store == null) {
            return null;
        }
        try {
            SecretKey kek = sessionKek();
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            String wrapped = store.getString(WRAPPED_SESSION, null);
            if (wrapped == null) {
                cipher.init(Cipher.ENCRYPT_MODE, kek);
                return new SessionChallenge(cipher, null, true);
            }
            byte[] ivAndData = Base64.decode(wrapped, Base64.NO_WRAP);
            byte[] iv = new byte[12];
            if (ivAndData.length <= iv.length) {
                throw new IllegalArgumentException("Malformed wrapped session key");
            }
            System.arraycopy(ivAndData, 0, iv, 0, iv.length);
            byte[] data = new byte[ivAndData.length - iv.length];
            System.arraycopy(ivAndData, iv.length, data, 0, data.length);
            cipher.init(Cipher.DECRYPT_MODE, kek, new GCMParameterSpec(128, iv));
            return new SessionChallenge(cipher, data, false);
        } catch (Exception e) {
            PairingLog.logException(TAG, "Could not prepare biometric session.", e);
            return null;
        }
    }

    @SuppressLint("ApplySharedPref")
    static synchronized boolean completeAuthentication(Context context,
                                                        SessionChallenge challenge,
                                                        Cipher authenticatedCipher) {
        if (challenge == null || authenticatedCipher == null) {
            return false;
        }
        try {
            SharedPreferences store = open(context);
            if (store == null) {
                return false;
            }
            authenticatedCipher.updateAAD(
                    SESSION_AAD.getBytes(StandardCharsets.UTF_8));
            if (challenge.create) {
                KeyGenerator generator = KeyGenerator.getInstance("AES");
                generator.init(256);
                SecretKey generated = generator.generateKey();
                byte[] wrapped = authenticatedCipher.doFinal(generated.getEncoded());
                byte[] iv = authenticatedCipher.getIV();
                byte[] combined = new byte[iv.length + wrapped.length];
                System.arraycopy(iv, 0, combined, 0, iv.length);
                System.arraycopy(wrapped, 0, combined, iv.length, wrapped.length);
                store.edit().putString(WRAPPED_SESSION,
                        Base64.encodeToString(combined, Base64.NO_WRAP)).commit();
                sessionKey = generated;
            } else {
                byte[] plain = authenticatedCipher.doFinal(challenge.wrapped);
                sessionKey = new SecretKeySpec(plain, "AES");
            }
            migrateSecretsToSession(store);
            return true;
        } catch (Exception e) {
            PairingLog.logException(TAG, "Could not complete biometric session.", e);
            sessionKey = null;
            return false;
        }
    }

    static void lockSession() {
        sessionKey = null;
    }

    @SuppressLint("ApplySharedPref")
    private static void migrateSecretsToSession(SharedPreferences store) {
        if (store.getBoolean(SESSION_MIGRATED, false)) {
            return;
        }
        try {
            SecretKey legacy = legacySecretKey();
            SharedPreferences.Editor editor = store.edit();
            for (Map.Entry<String, ?> entry : store.getAll().entrySet()) {
                Object value = entry.getValue();
                if (!(value instanceof String)
                        || entry.getKey().equals(MIGRATED)
                        || entry.getKey().equals(ENCRYPTED_MIGRATED)
                        || entry.getKey().equals(WRAPPED_SESSION)
                        || entry.getKey().equals(SESSION_MIGRATED)) {
                    continue;
                }
                try {
                    String plain;
                    try {
                        plain = decryptWith(legacy, entry.getKey(), (String) value);
                    } catch (Exception legacyError) {
                        // Versions between 2.4.1 and the session-key change
                        // used a short-lived authenticated key during testing.
                        SecretKey oldAuth = oldAuthenticatedKey();
                        if (oldAuth == null) {
                            throw legacyError;
                        }
                        plain = decryptWith(oldAuth, entry.getKey(), (String) value);
                    }
                    editor.putString(entry.getKey(),
                            encryptWith(sessionKey, entry.getKey(), plain));
                } catch (Exception e) {
                    Log.w(TAG, "Could not migrate one secret to the session key.");
                }
            }
            editor.putBoolean(SESSION_MIGRATED, true);
            editor.commit();
        } catch (Exception e) {
            PairingLog.logException(TAG, "Could not migrate secrets to the session key.", e);
        }
    }

    private static SharedPreferences open(Context context) {
        if (preferences != null) {
            return preferences;
        }
        Context appContext = context.getApplicationContext();
        SharedPreferences store = appContext.getSharedPreferences(FILE, Context.MODE_PRIVATE);
        try {
            migrateEncryptedPreferences(appContext, store);
            migrateAdorsysPreferences(appContext, store);
            preferences = store;
            return preferences;
        } catch (Exception e) {
            PairingLog.logException(TAG, "Could not open encrypted preferences.", e);
            return null;
        }
    }

    /** Reads the AndroidX EncryptedSharedPreferences file once. */
    private static void migrateEncryptedPreferences(Context context,
                                                     SharedPreferences store) {
        if (store.getBoolean(ENCRYPTED_MIGRATED, false)) {
            return;
        }
        try {
            MasterKey masterKey = new MasterKey.Builder(context)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build();
            SharedPreferences old = EncryptedSharedPreferences.create(
                    context,
                    ENCRYPTED_FILE,
                    masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM);
            SharedPreferences.Editor editor = store.edit();
            boolean failed = false;
            for (Map.Entry<String, ?> entry : old.getAll().entrySet()) {
                if (entry.getKey().startsWith("__androidx_security_crypto")
                        || store.contains(entry.getKey())
                        || !(entry.getValue() instanceof String)) {
                    continue;
                }
                try {
                    editor.putString(entry.getKey(),
                            encrypt(entry.getKey(), (String) entry.getValue()));
                } catch (Exception e) {
                    failed = true;
                    Log.w(TAG, "Could not migrate one encrypted secure value.");
                }
            }
            if (!failed) {
                editor.putBoolean(ENCRYPTED_MIGRATED, true);
            }
            boolean committed = editor.commit();
            if (!failed && committed) {
                old.edit().clear().apply();
            }
        } catch (Exception e) {
            Log.i(TAG, "No AndroidX encrypted preferences to migrate.");
        }
    }

    private static void migrateAdorsysPreferences(Context context,
                                                   SharedPreferences store) {
        if (store.getBoolean(MIGRATED, false)) {
            return;
        }
        SharedPreferences legacy = context.getSharedPreferences(LEGACY_FILE, Context.MODE_PRIVATE);
        Map<String, ?> entries = legacy.getAll();
        if (entries.isEmpty()) {
            store.edit().putBoolean(MIGRATED, true).apply();
            return;
        }
        SharedPreferences.Editor editor = store.edit();
        boolean failed = false;
        for (Map.Entry<String, ?> entry : entries.entrySet()) {
            Object value = entry.getValue();
            if (!(value instanceof String) || ((String) value).isEmpty()
                    || store.contains(entry.getKey())) {
                continue;
            }
            try {
                editor.putString(entry.getKey(),
                        encrypt(entry.getKey(), decryptLegacy((String) value)));
            } catch (Exception e) {
                failed = true;
                Log.w(TAG, "Could not migrate one legacy secure value.");
            }
        }
        if (!failed) {
            editor.putBoolean(MIGRATED, true);
        }
        boolean committed = editor.commit();
        if (!failed && committed) {
            legacy.edit().clear().apply();
        }
    }

    private static String encrypt(String key, String value) throws Exception {
        return encryptWith(activeKey(), key, value);
    }

    private static String encryptWith(SecretKey secretKey, String key,
                                      String value) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, secretKey);
        cipher.updateAAD(key.getBytes(StandardCharsets.UTF_8));
        byte[] iv = cipher.getIV();
        byte[] encrypted = cipher.doFinal(value.getBytes(StandardCharsets.UTF_8));
        return Base64.encodeToString(iv, Base64.NO_WRAP) + ":"
                + Base64.encodeToString(encrypted, Base64.NO_WRAP);
    }

    private static String decrypt(String key, String value) throws Exception {
        return decryptWith(activeKey(), key, value);
    }

    private static String decryptWith(SecretKey secretKey, String key,
                                      String value) throws Exception {
        String[] parts = value.split(":", 2);
        if (parts.length != 2) {
            throw new IllegalArgumentException("Malformed encrypted value");
        }
        byte[] iv = Base64.decode(parts[0], Base64.NO_WRAP);
        byte[] encrypted = Base64.decode(parts[1], Base64.NO_WRAP);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, secretKey, new GCMParameterSpec(128, iv));
        cipher.updateAAD(key.getBytes(StandardCharsets.UTF_8));
        return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
    }

    private static SecretKey activeKey() throws Exception {
        return sessionKey != null ? sessionKey : legacySecretKey();
    }

    private static SecretKey sessionKek() throws Exception {
        KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
        keyStore.load(null);
        if (!keyStore.containsAlias(KEK_ALIAS)) {
            KeyGenerator generator = KeyGenerator.getInstance(
                    KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
            generator.init(new KeyGenParameterSpec.Builder(KEK_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .setUserAuthenticationRequired(true)
                    .setInvalidatedByBiometricEnrollment(true)
                    .build());
            generator.generateKey();
        }
        try {
            return (SecretKey) keyStore.getKey(KEK_ALIAS, null);
        } catch (UnrecoverableKeyException e) {
            throw new IllegalStateException("Session KEK is unavailable", e);
        }
    }

    private static SecretKey oldAuthenticatedKey() {
        try {
            KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
            keyStore.load(null);
            if (!keyStore.containsAlias("localpairer_secret_store_auth")) {
                return null;
            }
            return (SecretKey) keyStore.getKey(
                    "localpairer_secret_store_auth", null);
        } catch (Exception e) {
            return null;
        }
    }

    private static SecretKey legacySecretKey() throws Exception {
        KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
        keyStore.load(null);
        if (!keyStore.containsAlias(KEY_ALIAS)) {
            KeyGenerator generator = KeyGenerator.getInstance(
                    KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
            generator.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build());
            generator.generateKey();
        }
        try {
            return (SecretKey) keyStore.getKey(KEY_ALIAS, null);
        } catch (UnrecoverableKeyException e) {
            throw new IllegalStateException("Secret store key is unavailable", e);
        }
    }

    private static String decryptLegacy(String value) throws Exception {
        KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
        keyStore.load(null);
        PrivateKey privateKey = (PrivateKey) keyStore.getKey(LEGACY_ALIAS, null);
        if (privateKey == null) {
            throw new IllegalStateException("Legacy keystore key is missing");
        }
        Cipher cipher = legacyCipher();
        cipher.init(Cipher.DECRYPT_MODE, privateKey);
        byte[] plain = cipher.doFinal(Base64.decode(value, Base64.DEFAULT));
        return new String(plain, StandardCharsets.UTF_8);
    }

    private static Cipher legacyCipher() throws Exception {
        try {
            return Cipher.getInstance("RSA/ECB/PKCS1Padding", "AndroidKeyStoreBCWorkaround");
        } catch (Exception ignored) {
            return Cipher.getInstance("RSA/ECB/PKCS1Padding");
        }
    }
}
