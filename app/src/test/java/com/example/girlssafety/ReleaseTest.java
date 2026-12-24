package com.example.girlssafety;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Mistakes that a build does not notice and users would. */
public class ReleaseTest {
    private static String read(String path) throws Exception {
        return new String(Files.readAllBytes(Paths.get(path)), "UTF-8");
    }

    /** Android ignores a shortcut that names another app, so a new application ID must be changed there too. */
    @Test
    public void shortcutsOpenThisApp() throws Exception {
        Matcher target = Pattern.compile("android:targetPackage=\"([^\"]+)\"").matcher(read("src/main/res/xml/shortcuts.xml"));
        int count = 0;
        for (; target.find(); count++) assertEquals(BuildConfig.APPLICATION_ID, target.group(1));
        assertTrue(count > 0);
    }

    @Test
    public void theAppAsksOnlyForPermissionsThatAreDocumented() throws Exception {
        String documented = read("../docs/ANDROID_PERMISSIONS.md");
        Matcher asked = Pattern.compile("android\\.permission\\.([A-Z_]+)\"").matcher(
                read("src/main/AndroidManifest.xml").replaceAll("android:permission=\"[^\"]+\"", ""));
        while (asked.find()) assertTrue(asked.group(1), documented.contains(asked.group(1)));
    }

    @Test
    public void plainHttpIsOffForUsers() throws Exception {
        assertTrue(read("build.gradle").contains("manifestPlaceholders = [cleartext: \"false\"]"));
        assertFalse(read("src/main/AndroidManifest.xml").contains("usesCleartextTraffic=\"true\""));
    }
}
