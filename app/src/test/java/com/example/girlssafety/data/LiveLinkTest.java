package com.example.girlssafety.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;

import java.security.GeneralSecurityException;

public class LiveLinkTest {
    private static final long NOW = 1_800_000_000_000L;
    private static final String SECRET = "Abc123Abc123Abc123Abc1";

    /** Made with Node.js, so this fails if the phone and the web page ever stop understanding each other. */
    @Test
    public void matchesTheWebPage() throws Exception {
        assertEquals("390f7b434a58980389614609709758ce", LiveLink.documentId(SECRET));
        JSONObject content = LiveLink.open(SECRET, "BwcHBwcHBwcHBwcHSFip4/ZL7laCtgvH2jBgO1lyTFyiRSweOsxsfRiFNmBRc8xiAWf2oz8pvCbxnvg=");
        assertEquals(12.5, content.getDouble("lat"), 0);
        assertEquals("\u092e\u093e\u0901", content.getString("name"));
    }

    @Test
    public void secretsAreLongAndNeverRepeat() {
        String secret = LiveLink.newSecret();
        assertTrue(secret, secret.matches("[0-9A-Za-z]{22}"));
        assertNotEquals(secret, LiveLink.newSecret());
        assertFalse("the stored name must not give the secret away", LiveLink.documentId(secret).contains(secret));
    }

    @Test
    public void aPositionCanOnlyBeReadWithItsSecret() throws Exception {
        Fix fix = new Fix(12.9716, 77.5946, 12.4f, NOW - 5_000);
        String data = LiveLink.seal(SECRET, "Priya", fix, NOW, 40, true);
        JSONObject content = LiveLink.open(SECRET, data);
        assertEquals(12.9716, content.getDouble("lat"), 0);
        assertEquals(12, content.getInt("accuracy"));
        assertEquals(5, content.getInt("age"));
        assertTrue(content.getBoolean("sos"));
        assertThrows(GeneralSecurityException.class, () -> LiveLink.open(LiveLink.newSecret(), data));
        assertNotEquals("equal positions must not look equal", data, LiveLink.seal(SECRET, "Priya", fix, NOW, 40, true));
        assertTrue(data.length() < 1000);
    }

    @Test
    public void aMissingPositionIsLeftOutInsteadOfInvented() throws Exception {
        JSONObject content = LiveLink.open(SECRET, LiveLink.seal(SECRET, "", null, NOW, -1, false));
        assertFalse(content.has("lat"));
        assertFalse(content.has("lng"));
    }

    @Test
    public void linksCarryThePersonAfterTheHash() {
        assertEquals("https://x.app/live/#" + SECRET + "-3", LiveLink.url("https://x.app/live/", SECRET, 3));
        assertEquals("https://x.app/live/#" + SECRET, LiveLink.url("https://x.app/live/", SECRET, -1));
    }
}
