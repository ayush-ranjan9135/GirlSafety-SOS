package com.example.girlssafety.data;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.example.girlssafety.Contact;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Optional backup of trusted contacts to the signed-in account. The phone's copy is the one alerts use. */
public final class ContactSync {
    private static final String COLLECTION = "emergencyContacts";

    private ContactSync() {
    }

    public static boolean isSignedIn() {
        return FirebaseAuth.getInstance().getCurrentUser() != null;
    }

    private static DocumentReference document(FirebaseUser user) {
        return FirebaseFirestore.getInstance().collection(COLLECTION).document(user.getUid());
    }

    /**
     * First sync for an account merges both lists. After that, unsaved local edits win;
     * otherwise a non-empty cloud list replaces the local one.
     */
    public static void sync(Context context, Runnable done) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;
        SafetyStore store = new SafetyStore(context);
        String lastUid = store.syncedUid();
        if (user.getUid().equals(lastUid) && store.contactsDirty()) {
            push(context, done);
            return;
        }
        document(user).get().addOnSuccessListener(doc -> {
            // An empty offline cache says nothing about what the account holds.
            if (!doc.exists() && doc.getMetadata().isFromCache()) return;
            if (store.contactsDirty() && user.getUid().equals(lastUid)) return;
            List<Contact> cloud = ContactCodec.fromCloud(doc.get("contacts"), doc.get("people"));
            if (user.getUid().equals(lastUid)) {
                if (!cloud.isEmpty()) store.saveContacts(cloud, false);
            } else {
                // Contacts that belong to another account must not be copied into this one.
                List<Contact> local = lastUid == null ? store.contacts() : new ArrayList<>();
                List<Contact> merged = ContactCodec.merge(local, cloud);
                store.saveContacts(merged, merged.size() != cloud.size());
                store.setSyncedUid(user.getUid());
                if (store.contactsDirty()) push(context, null);
            }
            if (done != null) done.run();
        });
    }

    public static void push(Context context, Runnable done) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;
        SafetyStore store = new SafetyStore(context);
        String sent = ContactCodec.toJson(store.contacts());
        document(user).set(ContactCodec.toCloud(store.contacts()), SetOptions.merge())
                .addOnSuccessListener(v -> {
                    // Keep the flag if the list changed again while this was uploading.
                    if (sent.equals(ContactCodec.toJson(store.contacts()))) store.setContactsDirty(false);
                    if (done != null) done.run();
                });
    }

    /** Last resort during an SOS when the phone has no contacts, e.g. right after an update from version 1. */
    public static void fetchForAlert(Context context, long timeoutMs, Consumer<List<Contact>> callback) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String lastUid = new SafetyStore(context).syncedUid();
        if (user == null || user.getUid().equals(lastUid)) {
            callback.accept(new ArrayList<>());
            return;
        }
        boolean[] finished = {false};
        Consumer<List<Contact>> once = list -> {
            if (finished[0]) return;
            finished[0] = true;
            callback.accept(list);
        };
        new Handler(Looper.getMainLooper()).postDelayed(() -> once.accept(new ArrayList<>()), timeoutMs);
        document(user).get()
                .addOnSuccessListener(d -> once.accept(ContactCodec.fromCloud(d.get("contacts"), d.get("people"))))
                .addOnFailureListener(e -> once.accept(new ArrayList<>()));
    }

    /** Firestore keeps its own offline copy of the list on the phone; "Erase app data" must remove that too. */
    public static void clearOfflineCopy() {
        FirebaseFirestore database = FirebaseFirestore.getInstance();
        database.terminate().continueWithTask(done -> database.clearPersistence());
    }

    public static Task<Void> deleteCloudCopy() {
        return document(FirebaseAuth.getInstance().getCurrentUser()).delete();
    }
}
