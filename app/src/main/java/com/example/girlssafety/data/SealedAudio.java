package com.example.girlssafety.data;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Encrypts a recording piece by piece while it is made, so the plain sound never touches the storage and a crash
 * costs only the last moment. Each file has its own key, which is locked with the master key of the phone.
 */
final class SealedAudio {
    private static final int MAGIC = 0x47534531;
    private static final int PIECE = 4096;
    private static final int TAG = 16;
    private static final String CIPHER = "AES/GCM/NoPadding";

    private SealedAudio() {
    }

    static final class Writer extends OutputStream {
        private final DataOutputStream out;
        private final SecretKeySpec key;
        private final byte[] piece = new byte[PIECE];
        private int filled;
        private long number;

        Writer(OutputStream target, SecretKey master) throws IOException {
            byte[] secret = new byte[32];
            new SecureRandom().nextBytes(secret);
            key = new SecretKeySpec(secret, "AES");
            out = new DataOutputStream(target);
            try {
                Cipher lock = Cipher.getInstance(CIPHER);
                lock.init(Cipher.ENCRYPT_MODE, master);
                byte[] locked = lock.doFinal(secret);
                out.writeInt(MAGIC);
                out.writeInt(lock.getIV().length);
                out.write(lock.getIV());
                out.writeInt(locked.length);
                out.write(locked);
            } catch (GeneralSecurityException e) {
                throw new IOException(e);
            }
        }

        @Override
        public void write(int b) throws IOException {
            write(new byte[]{(byte) b}, 0, 1);
        }

        @Override
        public void write(byte[] data, int offset, int length) throws IOException {
            while (length > 0) {
                int part = Math.min(length, PIECE - filled);
                System.arraycopy(data, offset, piece, filled, part);
                filled += part;
                offset += part;
                length -= part;
                if (filled == PIECE) seal();
            }
        }

        private void seal() throws IOException {
            if (filled == 0) return;
            try {
                byte[] sealed = cipher(Cipher.ENCRYPT_MODE, key, number++).doFinal(piece, 0, filled);
                out.writeInt(sealed.length);
                out.write(sealed);
                out.flush();
            } catch (GeneralSecurityException e) {
                throw new IOException(e);
            }
            filled = 0;
        }

        @Override
        public void close() throws IOException {
            try {
                seal();
            } finally {
                out.close();
            }
        }
    }

    /** The key is used for one file only, so counting up never repeats a value and also fixes the order. */
    private static Cipher cipher(int mode, SecretKey key, long number) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance(CIPHER);
        cipher.init(mode, key, new GCMParameterSpec(TAG * 8, ByteBuffer.allocate(12).putLong(4, number).array()));
        return cipher;
    }

    /** @throws IOException when the file was changed or belongs to another phone; a cut-off end is accepted */
    static byte[] read(InputStream source, SecretKey master) throws IOException {
        try (DataInputStream in = new DataInputStream(source)) {
            if (in.readInt() != MAGIC) throw new IOException("Not a recording");
            byte[] iv = bytes(in, 64);
            Cipher unlock = Cipher.getInstance(CIPHER);
            unlock.init(Cipher.DECRYPT_MODE, master, new GCMParameterSpec(TAG * 8, iv));
            SecretKeySpec key = new SecretKeySpec(unlock.doFinal(bytes(in, 256)), "AES");
            ByteArrayOutputStream sound = new ByteArrayOutputStream();
            for (long number = 0; ; number++) {
                byte[] sealed;
                try {
                    sealed = bytes(in, PIECE + TAG);
                } catch (EOFException e) {
                    return sound.toByteArray();
                }
                sound.write(cipher(Cipher.DECRYPT_MODE, key, number).doFinal(sealed));
            }
        } catch (GeneralSecurityException e) {
            throw new IOException(e);
        }
    }

    private static byte[] bytes(DataInputStream in, int limit) throws IOException {
        int length = in.readInt();
        if (length < 1 || length > limit) throw new IOException("Damaged recording");
        byte[] out = new byte[length];
        in.readFully(out);
        return out;
    }
}
