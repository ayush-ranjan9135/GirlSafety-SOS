package com.example.girlssafety.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeFalse;
import static org.robolectric.Shadows.shadowOf;

import android.app.Application;
import android.os.Looper;

import com.example.girlssafety.BuildConfig;
import com.example.girlssafety.Contact;
import com.google.android.gms.tasks.Task;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.auth.FirebaseAuth;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Scanner;
import java.util.function.BooleanSupplier;

/**
 * The app's own upload code against local Firebase emulators and the real security rules. Skipped in normal runs:
 * firebase emulators:exec --only auth,firestore --project demo-girls
 * "gradlew testDebugUnitTest --tests *LiveShareBackendTest -PfirebaseEmulator=127.0.0.1"
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class)
public class LiveShareBackendTest {
    private static final String DOCS =
            "http://127.0.0.1:8080/v1/projects/demo-girls/databases/(default)/documents";

    private static void until(String what, BooleanSupplier done) throws Exception {
        for (int i = 0; i < 300 && !done.getAsBoolean(); i++) {
            Thread.sleep(50);
            shadowOf(Looper.getMainLooper()).idle();
        }
        assertTrue(what, done.getAsBoolean());
    }

    /** What a browser without an account gets. */
    private static String browser(String method, String path, String body) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(DOCS + path).openConnection();
        connection.setRequestMethod(method);
        if (body != null) {
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "text/plain;charset=UTF-8"); // What fetch() sends.
            try (OutputStream out = connection.getOutputStream()) {
                out.write(body.getBytes(StandardCharsets.UTF_8));
            }
        }
        if (connection.getResponseCode() != 200) return "HTTP " + connection.getResponseCode();
        try (InputStream in = connection.getInputStream(); Scanner text = new Scanner(in, "UTF-8")) {
            return text.useDelimiter("\\A").next();
        }
    }

    @Test
    public void aShareIsUploadedAnsweredAndDeleted() throws Exception {
        assumeFalse(BuildConfig.FIREBASE_EMULATOR.isEmpty());
        Application app = RuntimeEnvironment.getApplication();
        for (FirebaseApp old : FirebaseApp.getApps(app)) old.delete();
        FirebaseApp.initializeApp(app, new FirebaseOptions.Builder().setApplicationId("1:1:android:1")
                .setApiKey("test").setProjectId("demo-girls").build());
        FirebaseAuth.getInstance().useEmulator(BuildConfig.FIREBASE_EMULATOR, 9099);
        Task<?> signUp = FirebaseAuth.getInstance()
                .createUserWithEmailAndPassword("live" + System.nanoTime() + "@example.com", "a-password");
        until("signed in", signUp::isComplete);
        assertTrue(String.valueOf(signUp.getException()), signUp.isSuccessful());

        SafetyStore store = new SafetyStore(app);
        store.saveProfile("Priya", "", "", false);
        Map<String, Long> seen = new HashMap<>();
        Contact asha = new Contact("Asha", "9876543211");
        LiveShare share = LiveShare.begin(app, LiveShare.ALERT, System.currentTimeMillis() + 3_600_000,
                Arrays.asList(new Contact("Maa", "9876543210"), asha), seen::putAll);
        Boolean[] arrived = {null};
        share.start(new Fix(12.9716, 77.5946, 12, System.currentTimeMillis()), ok -> arrived[0] = ok);
        until("answered", () -> arrived[0] != null);
        assertTrue("the rules accept what the app writes", arrived[0]);

        String link = share.link(asha);
        assertTrue(link, link.endsWith("-1"));
        String secret = link.substring(link.indexOf('#') + 1, link.lastIndexOf('-'));
        String path = "/liveShares/" + LiveLink.documentId(secret);
        String raw = browser("GET", path, null);
        assertTrue("no readable position online", !raw.contains("12.97") && !raw.contains("Priya"));
        JSONObject position = LiveLink.open(secret, new JSONObject(raw).getJSONObject("fields")
                .getJSONObject("data").getString("stringValue"));
        assertEquals(12.9716, position.getDouble("lat"), 0);

        String answer = browser("POST", ":commit", "{\"writes\":[{\"update\":{\"name\":\"projects/demo-girls/databases/(default)/documents"
                + path + "/seen/1\",\"fields\":{}},\"updateTransforms\":[{\"fieldPath\":\"at\",\"setToServerValue\":"
                + "\"REQUEST_TIME\"}],\"currentDocument\":{\"exists\":false}}]}");
        assertTrue(answer, !answer.startsWith("HTTP"));
        until("the phone hears who has seen it", () -> seen.containsKey(asha.getId()));

        share.close();
        until("deleted online", () -> store.liveSharesToDelete().isEmpty());
        assertTrue(browser("GET", path, null).startsWith("HTTP 40"));
    }
}
