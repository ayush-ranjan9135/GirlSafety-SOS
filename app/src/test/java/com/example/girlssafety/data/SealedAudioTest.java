package com.example.girlssafety.data;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Random;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

public class SealedAudioTest {
    private final SecretKey master = new SecretKeySpec(new byte[32], "AES");
    private final byte[] sound = new byte[10_000];

    private byte[] seal() throws IOException {
        new Random(1).nextBytes(sound);
        ByteArrayOutputStream file = new ByteArrayOutputStream();
        try (SealedAudio.Writer out = new SealedAudio.Writer(file, master)) {
            out.write(sound, 0, 3000);
            out.write(sound, 3000, 7000);
        }
        return file.toByteArray();
    }

    private byte[] read(byte[] file, SecretKey key) throws IOException {
        return SealedAudio.read(new ByteArrayInputStream(file), key);
    }

    @Test
    public void comesBackUnchanged() throws IOException {
        assertArrayEquals(sound, read(seal(), master));
    }

    @Test
    public void aRecordingThatWasCutOffKeepsWhatWasWritten() throws IOException {
        byte[] file = seal();
        assertArrayEquals(Arrays.copyOf(sound, 8192), read(Arrays.copyOf(file, file.length - 5), master));
    }

    @Test
    public void aChangedFileOrAnotherPhoneIsRefused() throws IOException {
        byte[] file = seal();
        byte[] other = new byte[32];
        other[0] = 1;
        assertThrows(IOException.class, () -> read(file, new SecretKeySpec(other, "AES")));
        file[file.length / 2] ^= 1;
        assertThrows(IOException.class, () -> read(file, master));
    }
}
