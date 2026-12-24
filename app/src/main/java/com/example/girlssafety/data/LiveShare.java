package com.example.girlssafety.data;

import android.content.Context;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.example.girlssafety.BuildConfig;
import com.example.girlssafety.Contact;
import com.google.firebase.FirebaseApp;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * One live map link: a single document that holds only the latest position, sealed by {@link LiveLink}, and is deleted
 * when sharing stops. The secret is kept on the phone so a share survives the app's process being killed.
 * Nothing here may hold up a text message. Main thread only.
 */
public final class LiveShare {
    /** An SOS can run while a location share does, and each may have different recipients, so each has its own link. */
    public static final String ALERT = "live_alert";
    public static final String SESSION = "live_session";

    public static final long FIRST_INTERVAL_MS = LivePace.MOVING_MS;

    private static final String TAG = "LiveShare";
    private static final String COLLECTION = "liveShares";
    private static final Handler HANDLER = new Handler(Looper.getMainLooper());

    private final Context context;
    private final SafetyStore store;
    private final String slot;
    private final String secret;
    private final List<String> people;
    private final LivePace pace = new LivePace();
    private final Consumer<Map<String, Long>> onSeen;
    private ListenerRegistration answers;
    private long endsAt;
    private Fix latest;
    private boolean uploading;
    private boolean uploadAgain;
    private boolean closed;
    private boolean reached;

    private LiveShare(Context context, String slot, String secret, long endsAt, List<String> people,
                      Consumer<Map<String, Long>> onSeen) {
        this.context = context.getApplicationContext();
        this.store = new SafetyStore(context);
        this.slot = slot;
        this.secret = secret;
        this.endsAt = endsAt;
        this.people = people;
        this.onSeen = onSeen;
    }

    /** Live links belong to an account, so only their owner can change or delete them. */
    public static boolean isPossible() {
        return AccountSync.isSignedIn();
    }

    /** Makes a new link at once, without waiting for the internet. */
    public static LiveShare begin(Context context, String slot, long endsAt, List<Contact> contacts,
                                  Consumer<Map<String, Long>> onSeen) {
        List<String> ids = new ArrayList<>();
        for (Contact c : contacts) ids.add(c.getId());
        LiveShare share = new LiveShare(context, slot, LiveLink.newSecret(), endsAt, ids, onSeen);
        share.save();
        return share;
    }

    /** The link that was on when the app's process was last stopped, or null. */
    public static LiveShare restore(Context context, String slot, Consumer<Map<String, Long>> onSeen) {
        String json = new SafetyStore(context).liveShare(slot);
        if (json == null) return null;
        try {
            JSONObject o = new JSONObject(json);
            List<String> ids = new ArrayList<>();
            JSONArray array = o.getJSONArray("people");
            for (int i = 0; i < array.length(); i++) ids.add(array.getString(i));
            return new LiveShare(context, slot, o.getString("secret"), o.getLong("endsAt"), ids, onSeen);
        } catch (JSONException e) {
            return null;
        }
    }

    private void save() {
        try {
            store.saveLiveShare(slot, new JSONObject().put("secret", secret).put("endsAt", endsAt)
                    .put("people", new JSONArray(people)).toString());
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** @param contact the person who gets this link, or null for a link passed on by hand */
    public String link(Contact contact) {
        return LiveLink.url(page(), secret, contact == null ? -1 : people.indexOf(contact.getId()));
    }

    /** The page is hosted by the same Firebase project as the account. */
    private static String page() {
        if (!BuildConfig.FIREBASE_EMULATOR.isEmpty()) return "http://127.0.0.1:5000/live/";
        return "https://" + FirebaseApp.getInstance().getOptions().getProjectId() + ".web.app/live/";
    }

    /** The first upload. Unlike {@link #offer} it always goes out, and tells whether it arrived. */
    public void start(Fix fix, Consumer<Boolean> done) {
        latest = fix;
        upload(done);
    }

    public long endsAt() {
        return endsAt;
    }

    /** True once a position or the empty map has arrived online. */
    public boolean isReached() {
        return reached;
    }

    public void setEnd(long time) {
        if (time == endsAt) return;
        endsAt = time;
        save();
        upload(null);
    }

    /** Takes a new position and returns how long to wait until the next one. */
    public long offer(Fix fix, long now) {
        latest = fix;
        if (pace.isWorthSending(fix, now)) upload(null);
        return pace.intervalAfter(fix, now);
    }

    /**
     * Uploads the latest position. Without internet only the newest one waits, never a queue of old ones.
     *
     * @param done told once whether this upload arrived; may be null
     */
    private void upload(Consumer<Boolean> done) {
        FirebaseUser user = AccountSync.user();
        // The stored link is gone when the user erased the app's data or another part of the app ended it.
        if (store.liveShare(slot) == null) release();
        if (closed || user == null) {
            if (done != null) done.accept(false);
            return;
        }
        if (uploading) {
            uploadAgain = true;
            if (done != null) done.accept(false);
            return;
        }
        uploading = true;
        long now = System.currentTimeMillis();
        if (latest != null) pace.sent(latest, now);
        Map<String, Object> data = new HashMap<>();
        data.put("owner", user.getUid());
        data.put("data", LiveLink.seal(secret, store.name(), latest, now, battery(), ALERT.equals(slot)));
        data.put("expiresAt", new Timestamp(new Date(endsAt)));
        data.put("updatedAt", FieldValue.serverTimestamp());
        document(LiveLink.documentId(secret)).set(data).addOnCompleteListener(task -> {
            uploading = false;
            if (closed) return;
            if (task.isSuccessful()) {
                reached = true;
                listen();
            } else {
                Log.w(TAG, "Upload refused: " + code(task.getException()));
            }
            if (done != null) done.accept(task.isSuccessful());
            if (uploadAgain && task.isSuccessful()) {
                uploadAgain = false;
                upload(null);
            }
        });
    }

    private int battery() {
        BatteryManager manager = context.getSystemService(BatteryManager.class);
        int percent = manager == null ? -1 : manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        return percent < 0 || percent > 100 ? -1 : percent;
    }

    /** Who pressed "I have seen this" on the page. The document must exist first, or the rules refuse. */
    private void listen() {
        if (answers != null || onSeen == null) return;
        answers = document(LiveLink.documentId(secret)).collection("seen").addSnapshotListener((found, error) -> {
            if (error != null || found == null) {
                answers = null; // Tried again after the next upload.
                return;
            }
            Map<String, Long> seen = new HashMap<>();
            for (DocumentSnapshot d : found.getDocuments()) {
                Timestamp at = d.getTimestamp("at");
                int person = number(d.getId());
                if (at != null && person >= 0 && person < people.size()) {
                    seen.put(people.get(person), at.toDate().getTime());
                }
            }
            if (!closed) onSeen.accept(seen);
        });
    }

    private static int number(String id) {
        try {
            return Integer.parseInt(id);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** Ends the link for everyone. Remembered until it has really happened online. */
    public void close() {
        if (closed) return;
        closed = true;
        if (answers != null) answers.remove();
        store.endLiveShare(slot, LiveLink.documentId(secret));
        SyncJob.schedule(context);
        flush(context, null);
    }

    /** Stops using the link in this process but leaves it on, for when the service is shut down by the system. */
    public void release() {
        closed = true;
        if (answers != null) answers.remove();
    }

    /** Ends a link from its stored state, for when no service is running. */
    public static void close(Context context, String slot) {
        LiveShare share = restore(context, slot, null);
        if (share != null) share.close();
    }

    /** Deletes ended links that could not be deleted yet. @param done told whether none is left; may be null */
    public static void flush(Context context, Consumer<Boolean> done) {
        SafetyStore store = new SafetyStore(context);
        Set<String> waiting = store.liveSharesToDelete();
        if (waiting.isEmpty() || !AccountSync.isSignedIn()) {
            if (done != null) done.accept(waiting.isEmpty());
            return;
        }
        Set<String> left = new HashSet<>(waiting);
        boolean[] ok = {true};
        for (String id : waiting) {
            document(id).delete().addOnCompleteListener(task -> {
                // Refused means it is not this account's or the backend is not set up; asking again cannot help.
                boolean settled = task.isSuccessful() || code(task.getException())
                        == FirebaseFirestoreException.Code.PERMISSION_DENIED;
                if (settled) store.liveShareDeleted(id);
                ok[0] &= settled;
                left.remove(id);
                if (left.isEmpty() && done != null) done.accept(ok[0]);
            });
        }
    }

    /** Like {@link #flush}, but answers within the limit even without internet. */
    public static void flush(Context context, long limitMs, Consumer<Boolean> done) {
        boolean[] answered = {false};
        Consumer<Boolean> once = ok -> {
            if (answered[0]) return;
            answered[0] = true;
            done.accept(ok);
        };
        HANDLER.postDelayed(() -> once.accept(false), limitMs);
        flush(context, once);
    }

    private static FirebaseFirestoreException.Code code(Exception e) {
        return e instanceof FirebaseFirestoreException ? ((FirebaseFirestoreException) e).getCode() : null;
    }

    private static DocumentReference document(String id) {
        return AccountSync.database().collection(COLLECTION).document(id);
    }
}
