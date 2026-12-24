package com.example.girlssafety.data;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.example.girlssafety.BuildConfig;
import com.example.girlssafety.Contact;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreSettings;
import com.google.firebase.firestore.MemoryCacheSettings;
import com.google.firebase.firestore.SetOptions;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Keeps the signed-in account and this phone the same. Each account has one document, named after its user ID, which
 * the security rules open to that user only. Alerts use the phone's copy, so an SOS never waits for this. Main thread
 * only.
 */
public final class AccountSync {
    private static final String TAG = "AccountSync";
    private static final String COLLECTION = "emergencyContacts";
    private static final long TIMEOUT_MS = 30_000;
    private static final long SETTLE_MS = 1_500;

    private static final Handler HANDLER = new Handler(Looper.getMainLooper());
    private static final List<Consumer<Boolean>> WAITING = new ArrayList<>();
    private static boolean running;
    private static int runId;
    private static Runnable settling;
    private static FirebaseFirestore configured;

    private AccountSync() {
    }

    public static FirebaseUser user() {
        try {
            return FirebaseAuth.getInstance().getCurrentUser();
        } catch (IllegalStateException e) {
            return null; // Firebase is not set up. The app works without an account.
        }
    }

    public static boolean isSignedIn() {
        return user() != null;
    }

    /** Memory only: Firestore's own disk cache would outlive a sign-out. SafetyStore is the offline copy. */
    static FirebaseFirestore database() {
        FirebaseFirestore database = FirebaseFirestore.getInstance();
        if (database == configured) return database;
        FirebaseFirestoreSettings.Builder settings = new FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build());
        if (!BuildConfig.FIREBASE_EMULATOR.isEmpty()) {
            settings.setHost(BuildConfig.FIREBASE_EMULATOR + ":8080").setSslEnabled(false);
        }
        database.setFirestoreSettings(settings.build());
        configured = database;
        return database;
    }

    private static DocumentReference document(String uid) {
        return database().collection(COLLECTION).document(uid);
    }

    /** Uploads a change shortly after it was made, so several quick edits become one upload. */
    public static void changed(Context context) {
        if (!isSignedIn()) return;
        if (settling != null) HANDLER.removeCallbacks(settling);
        Context app = context.getApplicationContext();
        settling = () -> {
            if (new SafetyStore(app).hasUnsyncedChanges()) sync(app, null);
        };
        HANDLER.postDelayed(settling, SETTLE_MS);
    }

    /** @param done told whether the phone and the account now hold the same; may be null */
    public static void sync(Context context, Consumer<Boolean> done) {
        FirebaseUser user = user();
        if (user == null) {
            if (done != null) done.accept(false);
            return;
        }
        if (done != null) WAITING.add(done);
        if (running) return;
        running = true;
        int run = ++runId;
        Context app = context.getApplicationContext();
        SafetyStore store = new SafetyStore(app);
        String uid = user.getUid();
        claim(context, store, uid);
        AccountData base = store.accountBase();
        AccountData local = store.accountData();
        DocumentReference document = document(uid);
        HANDLER.postDelayed(() -> finish(app, run, false), TIMEOUT_MS);
        database().runTransaction(transaction -> {
            DocumentSnapshot found = transaction.get(document);
            AccountData cloud = AccountData.fromCloud(found.getData());
            // A missing document, or one from version 1 without names, is no proof that contacts were deleted.
            boolean deletionsCount = found.contains("people");
            AccountData merged = AccountMerge.merge(base == null || deletionsCount ? base
                    : new AccountData(new ArrayList<>(), base.settings, base.history), local, cloud);
            if (!found.exists() || !merged.sameAs(cloud)) {
                Map<String, Object> data = merged.toCloud();
                data.put("userId", uid);
                data.put("updatedAt", FieldValue.serverTimestamp());
                transaction.set(document, data, SetOptions.merge());
            }
            return merged;
        }).addOnSuccessListener(merged -> {
            // Signed out or switched account meanwhile: this data must not land on the phone.
            FirebaseUser now = user();
            if (run != runId || !running || now == null || !now.getUid().equals(uid)) {
                finish(app, run, false);
                return;
            }
            // The user may have edited something while this was under way.
            AccountData current = store.accountData();
            store.saveSynced(uid, merged, current.sameAs(local) ? merged : AccountMerge.merge(local, current, merged));
            updateDisplayName(now, store.name());
            finish(app, run, true);
        }).addOnFailureListener(e -> {
            Log.w(TAG, "Sync failed: " + e.getClass().getSimpleName());
            finish(app, run, false);
        });
    }

    private static void finish(Context app, int run, boolean ok) {
        if (run != runId || !running) return;
        running = false;
        List<Consumer<Boolean>> waiting = new ArrayList<>(WAITING);
        WAITING.clear();
        if (isSignedIn()) {
            if (!ok) SyncJob.schedule(app);
            else if (new SafetyStore(app).hasUnsyncedChanges()) changed(app);
        }
        for (Consumer<Boolean> done : waiting) done.accept(ok);
    }

    /** Data left by another account is removed before anything of this account is loaded. */
    static void claim(Context context, SafetyStore store, String uid) {
        String owner = store.ownerUid();
        if (owner == null) Evidence.changeOwner(context, null, uid);
        if (owner != null && !owner.equals(uid)) store.clearAccount();
        store.setOwnerUid(uid);
    }

    /** Firebase puts this name in the greeting of its emails. */
    private static void updateDisplayName(FirebaseUser user, String name) {
        if (name.isEmpty() || name.equals(user.getDisplayName())) return;
        user.updateProfile(new UserProfileChangeRequest.Builder().setDisplayName(name).build());
    }

    /** Right after signing in: loads the account, but never keeps the user waiting longer than the limit. */
    public static void restore(Context context, long limitMs, Consumer<Boolean> done) {
        FirebaseUser user = user();
        if (user != null) claim(context, new SafetyStore(context), user.getUid());
        withLimit(context, limitMs, done);
    }

    public static void withLimit(Context context, long limitMs, Consumer<Boolean> done) {
        boolean[] answered = {false};
        Consumer<Boolean> once = ok -> {
            if (answered[0]) return;
            answered[0] = true;
            done.accept(ok);
        };
        HANDLER.postDelayed(() -> once.accept(false), limitMs);
        sync(context, once);
    }

    /** Ends the session on this phone and removes the account's data from it. The online copy stays. */
    public static void signOut(Context context) {
        FirebaseAuth.getInstance().signOut();
        stop(context);
        new SafetyStore(context).clearAccount();
        clearOfflineCopy();
    }

    private static void stop(Context context) {
        runId++;
        running = false;
        WAITING.clear();
        if (settling != null) HANDLER.removeCallbacks(settling);
        SyncJob.cancel(context);
    }

    /** The account was deleted. What is on this phone stays, so SOS keeps working. */
    public static void detach(Context context) {
        FirebaseAuth.getInstance().signOut();
        stop(context);
        SafetyStore store = new SafetyStore(context);
        Evidence.changeOwner(context, store.ownerUid(), null);
        store.detachAccount();
        clearOfflineCopy();
    }

    /** Last resort during an SOS when the phone has no contacts, e.g. right after signing in without internet. */
    public static void fetchForAlert(Context context, long timeoutMs, Consumer<List<Contact>> callback) {
        FirebaseUser user = user();
        if (user == null || user.getUid().equals(new SafetyStore(context).syncedUid())) {
            callback.accept(new ArrayList<>());
            return;
        }
        boolean[] finished = {false};
        Consumer<List<Contact>> once = list -> {
            if (finished[0]) return;
            finished[0] = true;
            callback.accept(list);
        };
        HANDLER.postDelayed(() -> once.accept(new ArrayList<>()), timeoutMs);
        document(user.getUid()).get()
                .addOnSuccessListener(d -> once.accept(AccountData.fromCloud(d.getData()).contacts))
                .addOnFailureListener(e -> once.accept(new ArrayList<>()));
    }

    /** Removes the disk cache that earlier versions kept, and whatever is in memory. */
    public static void clearOfflineCopy() {
        FirebaseFirestore database = FirebaseFirestore.getInstance();
        database.terminate().continueWithTask(done -> database.clearPersistence());
    }

    public static Task<Void> deleteCloudCopy() {
        return document(user().getUid()).delete();
    }
}
