package com.example.girlssafety.data;

import android.os.Handler;
import android.os.Looper;

import com.example.girlssafety.BuildConfig;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Finds places in OpenStreetMap through its public search service. The service only gets the area, rounded to about
 * a kilometre; the distance is worked out on the phone.
 */
public final class Places {
    public enum Kind {
        POLICE("[amenity=police]"),
        HOSPITAL("[amenity=hospital]"),
        PHARMACY("[amenity=pharmacy]"),
        AMBULANCE("[~\"^(emergency|amenity)$\"~\"^(ambulance_station|fire_station)$\"]"),
        SUPPORT("[amenity=social_facility][\"social_facility:for\"~\"wom[ae]n\"]");

        private final String filter;

        Kind(String filter) {
            this.filter = filter;
        }
    }

    public static final class Place {
        /** Empty when the map has no name for it. */
        public String name = "";
        public String address = "";
        /** Only what can be dialled, otherwise empty. */
        public String phone = "";
        public double latitude;
        public double longitude;
        public double meters;
        public boolean alwaysOpen;
        /** Day of the last change in the map, such as 2025-02-18. It does not mean that somebody checked it. */
        public String changed = "";
    }

    /** Can be moved to an own server; the public one is meant for light use. */
    private static final String SERVICE = "https://overpass-api.de/api/interpreter";
    private static final int NEAR_METERS = 5_000;
    private static final int FAR_METERS = 25_000;
    private static final int TWIN_METERS = 200;
    private static final int MAX_BYTES = 4_000_000;
    public static final int MAX_PLACES = 25;

    private Places() {
    }

    /** Calls back on the main thread, with null when the service could not be reached. */
    public static void find(Kind kind, double latitude, double longitude, boolean hindi, Consumer<List<Place>> done) {
        Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            List<Place> found = null;
            try {
                found = parse(ask(query(kind, latitude, longitude, NEAR_METERS)), latitude, longitude, hindi);
                if (found.isEmpty()) {
                    found = parse(ask(query(kind, latitude, longitude, FAR_METERS)), latitude, longitude, hindi);
                }
            } catch (IOException | JSONException | RuntimeException e) {
                // The caller offers the maps app instead.
            }
            List<Place> result = found;
            main.post(() -> done.accept(result));
        }).start();
    }

    static String query(Kind kind, double latitude, double longitude, int meters) {
        return String.format(Locale.US, "[out:json][timeout:20];nwr(around:%d,%.2f,%.2f)", meters, latitude, longitude)
                + kind.filter + ";out center meta 600;";
    }

    private static String ask(String query) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(SERVICE).openConnection();
        try {
            connection.setConnectTimeout(10_000);
            connection.setReadTimeout(25_000);
            connection.setRequestMethod("POST");
            connection.setDoOutput(true);
            // The service asks every app to name itself. It says nothing about the user.
            connection.setRequestProperty("User-Agent", "GirlsSafetyAndroid/" + BuildConfig.VERSION_NAME);
            try (OutputStream out = connection.getOutputStream()) {
                out.write(("data=" + URLEncoder.encode(query, "UTF-8")).getBytes("UTF-8"));
            }
            if (connection.getResponseCode() != 200) throw new IOException("HTTP " + connection.getResponseCode());
            try (InputStream in = connection.getInputStream()) {
                ByteArrayOutputStream text = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                for (int read; (read = in.read(buffer)) > 0; ) {
                    text.write(buffer, 0, read);
                    if (text.size() > MAX_BYTES) throw new IOException("Answer too long");
                }
                return text.toString("UTF-8");
            }
        } finally {
            connection.disconnect();
        }
    }

    /** Nearest first. */
    static List<Place> parse(String json, double latitude, double longitude, boolean hindi) throws JSONException {
        JSONObject answer = new JSONObject(json);
        JSONArray elements = answer.getJSONArray("elements");
        // The service reports its own time limit this way. An empty list would wrongly say that there is nothing.
        if (elements.length() == 0 && answer.optString("remark").contains("error")) throw new JSONException("remark");
        List<Place> out = new ArrayList<>();
        for (int i = 0; i < elements.length(); i++) {
            JSONObject element = elements.getJSONObject(i);
            JSONObject tags = element.optJSONObject("tags");
            JSONObject at = element.has("lat") ? element : element.optJSONObject("center");
            if (tags == null || at == null) continue;
            Place place = new Place();
            place.latitude = at.getDouble("lat");
            place.longitude = at.getDouble("lon");
            place.meters = meters(latitude, longitude, place.latitude, place.longitude);
            place.name = first(tags, hindi ? "name:hi" : "name:en", "name", "operator");
            place.address = first(tags, "addr:full", "addr:street");
            place.phone = dialable(first(tags, "phone", "contact:phone", "contact:mobile"));
            place.alwaysOpen = "24/7".equals(tags.optString("opening_hours"));
            String changed = first(tags, "check_date");
            if (changed.isEmpty()) changed = element.optString("timestamp");
            place.changed = changed.matches("\\d{4}-\\d{2}-\\d{2}.*") ? changed.substring(0, 10) : "";
            out.add(place);
        }
        out.sort((a, b) -> Double.compare(a.meters, b.meters));
        out = withoutTwins(out);
        return new ArrayList<>(out.subList(0, Math.min(MAX_PLACES, out.size())));
    }

    /** The map often has both a point and the building of the same place. The one with a phone number stays. */
    private static List<Place> withoutTwins(List<Place> places) {
        List<Place> out = new ArrayList<>();
        for (Place place : places) {
            int twin = -1;
            for (int i = 0; i < out.size() && twin < 0; i++) {
                Place other = out.get(i);
                if (!place.name.isEmpty() && place.name.equalsIgnoreCase(other.name) && meters(place.latitude,
                        place.longitude, other.latitude, other.longitude) < TWIN_METERS) twin = i;
            }
            if (twin < 0) out.add(place);
            else if (out.get(twin).phone.isEmpty() && !place.phone.isEmpty()) out.set(twin, place);
        }
        out.sort((a, b) -> Double.compare(a.meters, b.meters));
        return out;
    }

    private static String first(JSONObject tags, String... keys) {
        for (String key : keys) if (!tags.optString(key).trim().isEmpty()) return tags.optString(key).trim();
        return "";
    }

    /** Several numbers are separated by semicolons. A broken one is left out: a wrong number costs time. */
    static String dialable(String phones) {
        for (String phone : phones.split("[;,/]")) {
            String plain = phone.replaceAll("[\\s().-]", "");
            if (plain.matches("\\+?\\d{3,15}")) return plain;
        }
        return "";
    }

    static double meters(double lat1, double lon1, double lat2, double lon2) {
        double a = Math.pow(Math.sin(Math.toRadians(lat2 - lat1) / 2), 2) + Math.cos(Math.toRadians(lat1))
                * Math.cos(Math.toRadians(lat2)) * Math.pow(Math.sin(Math.toRadians(lon2 - lon1) / 2), 2);
        return 2 * 6_371_000 * Math.asin(Math.min(1, Math.sqrt(a)));
    }
}
