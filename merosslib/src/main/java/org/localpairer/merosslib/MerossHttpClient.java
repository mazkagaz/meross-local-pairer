package org.localpairer.merosslib;

import org.localpairer.merosslib.model.http.ApiCredentials;
import org.localpairer.merosslib.model.http.ApiResponse;
import org.localpairer.merosslib.model.http.DeviceInfo;
import org.localpairer.merosslib.model.http.ErrorCodes;
import org.localpairer.merosslib.model.http.LoginResponseData;
import org.localpairer.merosslib.model.http.exceptions.HttpApiBadDomainException;
import org.localpairer.merosslib.model.http.exceptions.HttpApiException;
import org.localpairer.merosslib.model.http.exceptions.HttpApiInvalidCredentialsException;
import org.localpairer.merosslib.model.http.exceptions.HttpApiMissingMFAException;
import org.localpairer.merosslib.model.http.exceptions.HttpApiTokenException;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

import org.apache.commons.codec.binary.Base64;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.Serializable;
import java.io.UnsupportedEncodingException;
import java.lang.reflect.Type;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

import javax.net.SocketFactory;
import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.X509TrustManager;

import lombok.NonNull;
import lombok.SneakyThrows;


public class MerossHttpClient implements Serializable {
    // Static attributes
    private final static Logger l = Logger.getLogger(MerossHttpClient.class.getName());

    private static final Gson g =  Utils.getGson();
    private static final String NOONCE_ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final String LOGIN_PATH = "/v1/Auth/signIn";
    private static final String DEVICE_LIST = "/v1/Device/devList";
    private static final String LOGOUT_PATH = "/v1/Profile/logout";
    private static final String SECRET = "23x17ahWarFH6w29";
    private static final HashMap<String, Object> DEFAULT_PARAMS = new HashMap<>();

    // Class attributes
    private ApiCredentials mCredentials;
    private OkHttpClient.Builder mClientBuilder;
    private OkHttpClient mClient;
    private static volatile TlsPolicy tlsPolicy;

    public MerossHttpClient() {
        this(null, new OkHttpClient.Builder());
    }

    public void setSocketFactory(SocketFactory socketFactory) {
        mClientBuilder.socketFactory(socketFactory);
        mClient = mClientBuilder.build();
    }

    /**
     * Installs the trust policy used for https:// broker endpoints. The app
     * supplies a pinning policy; tests may leave it unset.
     */
    public static void setTlsPolicy(TlsPolicy policy) {
        tlsPolicy = policy;
    }

    private void configureTls(String url) {
        TlsPolicy policy = tlsPolicy;
        if (policy == null || url == null || !url.regionMatches(true, 0, "https://", 0, 8)) {
            return;
        }
        SSLSocketFactory socketFactory = policy.socketFactoryFor(url);
        X509TrustManager trustManager = policy.trustManagerFor(url);
        HostnameVerifier hostnameVerifier = policy.hostnameVerifierFor(url);
        if (socketFactory != null && trustManager != null) {
            mClientBuilder.sslSocketFactory(socketFactory, trustManager);
        }
        if (hostnameVerifier != null) {
            mClientBuilder.hostnameVerifier(hostnameVerifier);
        }
        mClient = mClientBuilder.build();
    }

    public MerossHttpClient(ApiCredentials creds) {
        this(creds, new OkHttpClient.Builder());
    }

    private MerossHttpClient(ApiCredentials creds, OkHttpClient.Builder builder) {
        this.mCredentials = creds;
        this.mClientBuilder = builder
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS);
        this.mClient = this.mClientBuilder.build();
    }

    @SneakyThrows(UnsupportedEncodingException.class)
    public void login(String apiUrl, String username, String password, @Nullable String mfa) throws IOException, HttpApiException {
        HashMap<String, Object> data = new HashMap<>();
        data.put("email", username);
        data.put("password", password);
        if (mfa != null) {
            data.put("mfaCode", mfa);
        }
        LoginResponseData result;

        try {
            result = authenticatedPost(apiUrl + LOGIN_PATH, data, null, LoginResponseData.class);
        } catch (HttpApiBadDomainException ex) {
            // Only follow a redirect that stays on the validated origin.
            if (!isSameOrigin(apiUrl, ex.getDomain())) {
                throw ex;
            }
            result = authenticatedPost(ex.getDomain() + LOGIN_PATH, data, null, LoginResponseData.class);
        }

        this.mCredentials = new ApiCredentials(
                apiUrl,
                result.getToken(),
                result.getUserId(),
                result.getEmail(),
                result.getKey(),
                new Date()
        );
    }

    private static boolean isSameOrigin(String base, String target) {
        if (base == null || target == null) {
            return false;
        }
        try {
            HttpUrl first = HttpUrl.get(base);
            HttpUrl second = HttpUrl.get(target);
            return first.scheme().equalsIgnoreCase(second.scheme())
                    && first.host().equalsIgnoreCase(second.host())
                    && first.port() == second.port();
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    public List<DeviceInfo> listDevices() throws IOException, HttpApiException, HttpApiInvalidCredentialsException {
        HashMap<String, Object> data = new HashMap<>();
        TypeToken<?> typeToken = TypeToken.getParameterized(List.class, DeviceInfo.class);
        List<DeviceInfo> devices = authenticatedPost( mCredentials.getApiServer()+DEVICE_LIST, data, this.mCredentials.getToken(), typeToken.getType());
        return devices;
    }

    public void deleteDevice(String uuid) throws IOException, HttpApiException, HttpApiInvalidCredentialsException {
        HashMap<String, Object> data = new HashMap<>();
        data.put("uuid", uuid);
        authenticatedPost(mCredentials.getApiServer() + "/v1/Device/delete", data,
                this.mCredentials.getToken(), Object.class);
    }

    /**
     * Lifts the broker revocation left by a previous forget, so a re-paired
     * device may log in again with its unchanged credentials.
     */
    public void claimDevice(String mac) throws IOException, HttpApiException, HttpApiInvalidCredentialsException {
        HashMap<String, Object> data = new HashMap<>();
        data.put("mac", mac);
        authenticatedPost(mCredentials.getApiServer() + "/v1/Device/claim", data,
                this.mCredentials.getToken(), Object.class);
    }

    /** Sets the display name stored by the broker for a paired device. */
    public void renameDevice(String uuid, String name) throws IOException, HttpApiException, HttpApiInvalidCredentialsException {
        HashMap<String, Object> data = new HashMap<>();
        data.put("uuid", uuid);
        data.put("name", name);
        authenticatedPost(mCredentials.getApiServer() + "/v1/Device/name", data,
                this.mCredentials.getToken(), Object.class);
    }

    public void logout() throws HttpApiInvalidCredentialsException, HttpApiException, IOException {
        if (mCredentials == null) {
            throw new IllegalStateException("Invalid logout operation: this client is not logged in.");
        }
        authenticatedPost(mCredentials.getApiServer()+LOGOUT_PATH, null, mCredentials.getToken(), Object.class);
    }

    private static String generateNonce(int targetStringLength) {
        StringBuilder result = new StringBuilder(targetStringLength);
        Random random = new Random();
        for (int i=0;i<targetStringLength;i++) {
            char randomChar = NOONCE_ALPHABET.charAt(random.nextInt(NOONCE_ALPHABET.length()));
            result.append(randomChar);
        }
        return result.toString();
    }

    private static String toHexString(byte[] bytes) {
        StringBuilder hexString = new StringBuilder();

        for (int i = 0; i < bytes.length; i++) {
            String hex = Integer.toHexString(0xFF & bytes[i]);
            if (hex.length() == 1) {
                hexString.append('0');
            }
            hexString.append(hex);
        }

        return hexString.toString();
    }

    @SneakyThrows({UnsupportedEncodingException.class, NoSuchAlgorithmException.class})
    private <T> T authenticatedPost(@NonNull String url, HashMap<String, Object> data, String httpToken, Type dataType) throws IOException, HttpApiException  {
        configureTls(url);

        String nonce = generateNonce(16);
        long timestampMillis = new Date().getTime();
        String params = new String(Base64.encodeBase64(g.toJson(data == null ? DEFAULT_PARAMS : data ).getBytes("utf8")), "utf8");

        // Generate the md5-hash (called signature)
        MessageDigest m = MessageDigest.getInstance("md5");
        String dataToSign = SECRET + timestampMillis + nonce + params;
        m.update(dataToSign.getBytes("utf8"));
        String md5hash = toHexString(m.digest());

        HashMap<String, Object> payload = new HashMap<>();
        payload.put("params", params);
        payload.put("sign", md5hash);
        payload.put("timestamp", timestampMillis);
        payload.put("nonce", nonce);

        String requestData = g.toJson(payload);
        Request request = new Request.Builder()
                .url(url)
                .addHeader("Content-Type", "application/json; charset=utf-8")
                .addHeader("Authorization",  httpToken == null ? "Basic" : "Basic " + httpToken)
                .addHeader("vender", "Meross")
                .addHeader("AppVersion", "1.3.0")
                .addHeader("AppLanguage", "EN")
                .addHeader("User-Agent", "okhttp/3.6.0")
                .post(RequestBody.create(requestData, MediaType.get("application/json; charset=utf-8")))
                .build();

        Response response = mClient.newCall(request).execute();
        String strdata = response.body().string();
        l.fine("HTTP " + request.method().toString() + " " + request.url().toString()
                + " -> " + response.code());
        if (response.code() != 200) {
            l.severe("Bad HTTP Response code: " + response.code());
        }

        TypeToken<?> token = TypeToken.getParameterized(ApiResponse.class, dataType);
        ApiResponse<T> responseData = g.fromJson(strdata, token.getType());

        switch (responseData.getApiStatus()) {
            case CODE_NO_ERROR:
                return responseData.getData();
            case CODE_MFA_REQUIRED:
                throw new HttpApiMissingMFAException(responseData.getApiStatus());
            case CODE_BAD_DOMAIN:
                token = TypeToken.getParameterized(ApiResponse.class, Map.class);
                ApiResponse<Map> errorData = g.fromJson(strdata, token.getType());
                String newDomain = errorData.getData().get("domain").toString();
                throw new HttpApiBadDomainException(responseData.getApiStatus(), newDomain);
            case CODE_WRONG_CREDENTIALS:
            case CODE_UNEXISTING_ACCOUNT:
                throw new HttpApiInvalidCredentialsException(responseData.getApiStatus());
            case CODE_TOKEN_ERROR:
            case CODE_TOKEN_EXPIRED:
            case CODE_TOKEN_INVALID:
            case CODE_TOO_MANY_TOKENS:
                throw new HttpApiTokenException(responseData.getApiStatus());
            default:
                l.severe("API Code was unknown. Passing CODE_ERROR_GENERIC to the handler.");
                ErrorCodes code = responseData.getApiStatus() == null
                        ? ErrorCodes.CODE_GENERIC_ERROR : responseData.getApiStatus();
                String info = responseData.getInfo();
                throw new HttpApiException(code,
                        info != null && !info.trim().isEmpty()
                                ? info : "HTTP Api returned status code " + code.getCode());
        }
    }

    public ApiCredentials getCredentials() {
        return mCredentials;
    }
}
