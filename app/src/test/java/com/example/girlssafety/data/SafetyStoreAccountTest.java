package com.example.girlssafety.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.content.Context;

import com.example.girlssafety.Contact;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.util.Arrays;

/** What one account leaves on the phone must be gone for the next one, and must be back after signing in again. */
@RunWith(RobolectricTestRunner.class)
public class SafetyStoreAccountTest {
    private Application app;
    private SafetyStore store;

    @Before
    public void setUp() {
        app = RuntimeEnvironment.getApplication();
        store = new SafetyStore(app);
        store.clearAll();
        store.setOnboarded();
        store.saveContacts(Arrays.asList(new Contact("Maa", "9876543210"), new Contact("Asha", "9876543211")));
        store.saveProfile("Priya", "B+", "Asthma", true);
        store.setSosMessage("Check the hostel");
        store.setSosCondition("I am being followed");
        store.setCountdownSeconds(3);
        store.setSirenWithSos(true);
        store.setTheme(2);
        store.addHistory("button", false, 2);
    }

    @Test
    public void signingOutRemovesEverythingPersonal() {
        store.saveSynced("userA", store.accountData(), store.accountData());
        store.clearAccount();
        assertTrue(store.contacts().isEmpty());
        assertTrue(store.history().isEmpty());
        assertEquals("", store.name() + store.bloodGroup() + store.medicalForAlert() + store.sosMessage()
                + store.sosCondition());
        assertEquals(5, store.countdownSeconds());
        assertFalse(store.sirenWithSos());
        assertNull(store.syncedUid());
        String all = app.getSharedPreferences("safety", Context.MODE_PRIVATE).getAll().toString();
        assertFalse(all, all.contains("Priya") || all.contains("98765") || all.contains("Asthma"));
        assertTrue("setup is about the phone, not the account", store.onboarded());
    }

    @Test
    public void signingInAgainBringsItAllBack() {
        AccountData cloud = AccountData.fromCloud(store.accountData().toCloud());
        store.clearAccount();
        AccountData merged = AccountMerge.merge(store.accountBase(), store.accountData(), cloud);
        store.saveSynced("userA", merged, merged);
        assertEquals("Maa", store.contacts().get(0).getName());
        assertEquals("9876543211", store.contacts().get(1).getPhoneNumber());
        assertEquals("Priya", store.name());
        assertEquals("Blood group B+, Asthma", store.medicalForAlert());
        assertEquals("Check the hostel", store.sosMessage());
        assertEquals("I am being followed", store.sosCondition());
        assertEquals(3, store.countdownSeconds());
        assertTrue(store.sirenWithSos());
        assertEquals(2, store.theme());
        assertEquals(1, store.history().size());
        assertFalse(store.hasUnsyncedChanges());
    }

    @Test
    public void dataThatNeverReachedTheAccountStillDoesNotGoToTheNextOne() {
        store.clearAccount();
        AccountSync.claim(store, "userA"); // Signed in without internet, so there was no first sync.
        store.saveContacts(Arrays.asList(new Contact("Maa", "9876543210")));
        AccountSync.claim(store, "userA");
        assertEquals("the same person signing in again keeps it", 1, store.contacts().size());
        AccountSync.claim(store, "userB");
        assertTrue(store.contacts().isEmpty());
        assertNull(store.syncedUid());
        assertEquals("userB", store.ownerUid());
    }

    @Test
    public void contactsAddedBeforeTheFirstSignInAreKept() {
        AccountSync.claim(store, "userA");
        assertEquals(2, store.contacts().size());
        assertEquals("Priya", store.name());
    }

    @Test
    public void everyKindOfChangeIsNoticed() {
        AccountData now = store.accountData();
        store.saveSynced("userA", now, now);
        assertFalse(store.hasUnsyncedChanges());
        store.setSosCondition("Other");
        assertTrue(store.hasUnsyncedChanges());
        store.setSosCondition("I am being followed");
        assertFalse(store.hasUnsyncedChanges());
        store.addHistory("volume", true, 0);
        assertTrue(store.hasUnsyncedChanges());
    }

    @Test
    public void contactsFromTheVersionBeforeAreNotDeletedByTheUpdate() {
        // Version 2.0 stored only these two values about the account.
        app.getSharedPreferences("safety", Context.MODE_PRIVATE).edit().putString("synced_uid", "userA")
                .putBoolean("contacts_dirty", true).commit();
        AccountData cloud = new AccountData(Arrays.asList(new Contact("Maa", "9876543210")),
                new java.util.TreeMap<>(), new java.util.ArrayList<>());
        AccountData merged = AccountMerge.merge(store.accountBase(), store.accountData(), cloud);
        assertEquals(2, merged.contacts.size());
        assertEquals("Priya", merged.settings.get("name"));
    }
}
