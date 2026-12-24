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

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.Collections;
import java.util.function.BooleanSupplier;

/**
 * Two people using one phone, with the app's own account code against local Firebase emulators and the real security
 * rules. Skipped in normal runs, see {@link LiveShareBackendTest}.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class)
public class AccountBackendTest {
    private Application app;
    private SafetyStore store;

    @Before
    public void setUp() throws Exception {
        assumeFalse(BuildConfig.FIREBASE_EMULATOR.isEmpty());
        app = RuntimeEnvironment.getApplication();
        for (FirebaseApp old : FirebaseApp.getApps(app)) old.delete();
        FirebaseApp.initializeApp(app, new FirebaseOptions.Builder().setApplicationId("1:1:android:1")
                .setApiKey("test").setProjectId("demo-girls").build());
        FirebaseAuth.getInstance().useEmulator(BuildConfig.FIREBASE_EMULATOR, 9099);
        store = new SafetyStore(app);
        store.clearAll();
    }

    private static void until(String what, BooleanSupplier done) throws Exception {
        for (int i = 0; i < 600 && !done.getAsBoolean(); i++) {
            Thread.sleep(50);
            shadowOf(Looper.getMainLooper()).idle();
        }
        assertTrue(what, done.getAsBoolean());
    }

    private static void succeeds(String what, Task<?> task) throws Exception {
        until(what, task::isComplete);
        assertTrue(what + ": " + task.getException(), task.isSuccessful());
    }

    private static String email() {
        return "account" + System.nanoTime() + "@example.com";
    }

    private void signUp(String email) throws Exception {
        succeeds("signed up", FirebaseAuth.getInstance().createUserWithEmailAndPassword(email, "a-password"));
    }

    private void signIn(String email) throws Exception {
        succeeds("signed in", FirebaseAuth.getInstance().signInWithEmailAndPassword(email, "a-password"));
    }

    private void sync() throws Exception {
        Boolean[] ok = {null};
        AccountSync.sync(app, done -> ok[0] = done);
        until("synced", () -> ok[0] != null);
        assertTrue("the rules accept what the app writes", ok[0]);
    }

    private void saveEverything() {
        store.saveContacts(Arrays.asList(new Contact("Maa", "9876543210"), new Contact("Asha", "9876543211")));
        store.saveProfile("Priya", "B+", "Asthma", true);
        store.saveMedical("Penicillin", "Inhaler in the bag", Collections.singleton("9876543210"));
        store.setSosMessage("Check the hostel");
        store.setSosCondition("I am being followed");
        store.setCountdownSeconds(3);
        store.setSosUpdateMinutes(10);
        store.setSirenWithSos(true);
        store.setLiveMapWithSos(true);
        store.setBatteryTextPercent(15);
        store.setTheme(2);
        store.setLessMotion(true);
        store.addHistory("button", false, 2);
    }

    @Test
    public void twoPeopleOnOnePhoneNeverSeeEachOther() throws Exception {
        String priya = email();
        signUp(priya);
        saveEverything();
        AccountData before = store.accountData();
        sync();

        AccountSync.signOut(app);
        assertTrue(store.contacts().isEmpty() && store.name().isEmpty() && store.history().isEmpty());

        String other = email();
        signUp(other);
        sync();
        assertTrue("nothing of the first person", store.contacts().isEmpty() && store.name().isEmpty()
                && store.allergies().isEmpty() && store.history().isEmpty());
        store.saveContacts(Collections.singletonList(new Contact("Rahul", "9123456780")));
        sync();
        AccountSync.signOut(app);

        signIn(priya);
        sync();
        assertTrue("all of it is back", store.accountData().sameAs(before));
        assertEquals(2, store.contacts().size());
        assertEquals("Penicillin", store.allergies());
        AccountSync.signOut(app);
    }

    @Test
    public void aContactDeletedOnOnePhoneStaysDeletedOnTheOther() throws Exception {
        String priya = email();
        signUp(priya);
        saveEverything();
        sync();
        // The same phone plays the second one: it remembers what it last saw of the account.
        AccountData seen = store.accountData();
        store.saveContacts(Collections.singletonList(new Contact("Asha", "9876543211")));
        sync();
        store.saveSynced(store.ownerUid(), seen, seen);
        assertEquals(2, store.contacts().size());
        sync();
        assertEquals(1, store.contacts().size());
        assertEquals("Asha", store.contacts().get(0).getName());
        AccountSync.signOut(app);
    }

    @Test
    public void aDeletedAccountLeavesNothingOnline() throws Exception {
        String priya = email();
        signUp(priya);
        saveEverything();
        sync();
        succeeds("online copy deleted", AccountSync.deleteCloudCopy());
        succeeds("account deleted", FirebaseAuth.getInstance().getCurrentUser().delete());
        AccountSync.detach(app);
        assertEquals("SOS keeps working on this phone", 2, store.contacts().size());
        Task<?> again = FirebaseAuth.getInstance().signInWithEmailAndPassword(priya, "a-password");
        until("answered", again::isComplete);
        assertTrue("the account is gone", !again.isSuccessful());
    }
}
