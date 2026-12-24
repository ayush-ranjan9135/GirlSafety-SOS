package com.example.girlssafety.data;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.List;

import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;

/**
 * Sound recordings, encrypted with a key that cannot leave this phone. They are never uploaded. Every account has
 * its own folder: signing out hides the recordings from the next person, and signing in again brings them back.
 */
public final class Evidence {
    private static final String KEY = "evidence";
    private static final String ENDING = ".rec";
    /** Recordings made while nobody was signed in. */
    private static final String NO_ACCOUNT = "phone";

    private Evidence() {
    }

    private static File root(Context context) {
        return new File(context.getNoBackupFilesDir(), "evidence");
    }

    private static File folder(Context context, String owner) {
        return new File(root(context), owner == null ? NO_ACCOUNT : owner);
    }

    private static File folder(Context context) {
        return folder(context, new SafetyStore(context).ownerUid());
    }

    /** Newest first. The name is the start time, the last change is the end. */
    public static List<File> list(Context context) {
        List<File> out = new ArrayList<>();
        File[] files = folder(context).listFiles((dir, name) -> name.matches("\\d+\\" + ENDING));
        if (files != null) java.util.Collections.addAll(out, files);
        out.sort((a, b) -> Long.compare(startedAt(b), startedAt(a)));
        return out;
    }

    public static long startedAt(File recording) {
        return Long.parseLong(recording.getName().replace(ENDING, ""));
    }

    public static File create(Context context, long startedAt) throws IOException {
        File folder = folder(context);
        if (!folder.isDirectory() && !folder.mkdirs()) throw new IOException("No folder");
        return new File(folder, startedAt + ENDING);
    }

    public static OutputStream write(File recording) throws IOException {
        SecretKey master = master();
        return new SealedAudio.Writer(new FileOutputStream(recording), master);
    }

    /** The plain sound, in memory only. */
    public static byte[] read(File recording) throws IOException {
        return SealedAudio.read(new FileInputStream(recording), master());
    }

    private static SecretKey master() throws IOException {
        try {
            KeyStore store = KeyStore.getInstance("AndroidKeyStore");
            store.load(null);
            SecretKey known = (SecretKey) store.getKey(KEY, null);
            if (known != null) return known;
            KeyGenerator maker = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
            maker.init(new KeyGenParameterSpec.Builder(KEY,
                    KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build());
            return maker.generateKey();
        } catch (GeneralSecurityException e) {
            throw new IOException(e);
        }
    }

    /** Moves the recordings along when the data on this phone joins an account or leaves a deleted one. */
    static void changeOwner(Context context, String from, String to) {
        File[] files = folder(context, from).listFiles();
        File target = folder(context, to);
        if (files == null || files.length == 0 || !target.isDirectory() && !target.mkdirs()) return;
        for (File file : files) file.renameTo(new File(target, file.getName()));
    }

    /** Everything on this phone, of every account. */
    public static void deleteAll(Context context) {
        File[] folders = root(context).listFiles();
        if (folders == null) return;
        for (File folder : folders) {
            File[] files = folder.listFiles();
            if (files != null) for (File file : files) file.delete();
            folder.delete();
        }
    }
}
