package com.example.girlssafety.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.json.JSONException;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.List;

@RunWith(RobolectricTestRunner.class)
public class PlacesTest {
    @Test
    public void theServiceOnlyGetsTheRoughArea() {
        String query = Places.query(Places.Kind.POLICE, 28.613912, 77.209021, 5000);
        assertTrue(query, query.contains("(around:5000,28.61,77.21)[amenity=police]"));
        assertFalse(query, query.contains("28.613"));
    }

    @Test
    public void sortsByDistanceAndKeepsOnlyWhatTheMapSays() throws JSONException {
        String json = "{\"elements\":["
                + "{\"type\":\"way\",\"center\":{\"lat\":28.70,\"lon\":77.20},\"timestamp\":\"2025-02-18T05:39:47Z\","
                + "\"tags\":{\"name\":\"Far\",\"name:hi\":\"दूर\",\"phone\":\"+91 11 2574-1234; 100\",\"opening_hours\":\"24/7\"}},"
                + "{\"type\":\"node\",\"lat\":28.61,\"lon\":77.21,\"tags\":{\"amenity\":\"police\"}},"
                + "{\"type\":\"node\",\"lat\":28.61,\"lon\":77.21}]}";
        List<Places.Place> places = Places.parse(json, 28.61, 77.20, false);
        assertEquals(2, places.size());
        assertEquals("", places.get(0).name);
        assertEquals("", places.get(0).phone);
        assertEquals("", places.get(0).changed);
        assertFalse(places.get(0).alwaysOpen);
        assertEquals(976, places.get(0).meters, 5);
        assertEquals("Far", places.get(1).name);
        assertEquals("+911125741234", places.get(1).phone);
        assertEquals("2025-02-18", places.get(1).changed);
        assertTrue(places.get(1).alwaysOpen);
        assertEquals("दूर", Places.parse(json, 28.61, 77.20, true).get(1).name);
    }

    @Test
    public void aServiceErrorIsNotShownAsNothingNearby() throws JSONException {
        assertThrows(JSONException.class, () -> Places.parse(
                "{\"elements\":[],\"remark\":\"runtime error: Query timed out\"}", 28, 77, false));
        assertTrue(Places.parse("{\"elements\":[]}", 28, 77, false).isEmpty());
    }

    @Test
    public void theSamePlaceMappedTwiceIsShownOnce() throws JSONException {
        String point = "{\"lat\":28.6100,\"lon\":77.2000,\"tags\":{\"name\":\"City Police\"}}";
        String building = "{\"center\":{\"lat\":28.6105,\"lon\":77.2000},\"tags\":{\"name\":\"City police\",\"phone\":\"112\"}}";
        String branch = "{\"lat\":28.6200,\"lon\":77.2000,\"tags\":{\"name\":\"City Police\"}}";
        String unnamed = "{\"lat\":28.6101,\"lon\":77.2000,\"tags\":{\"amenity\":\"police\"}}";
        List<Places.Place> places = Places.parse("{\"elements\":[" + String.join(",", point, building, branch, unnamed,
                unnamed) + "]}", 28.61, 77.20, false);
        assertEquals(4, places.size());
        assertEquals("the one that can be called, in its right place", "112", places.get(2).phone);
    }

    @Test
    public void aBrokenNumberIsLeftOut() {
        assertEquals("", Places.dialable("91+ 9999464828"));
        assertEquals("", Places.dialable("ask at the desk"));
        assertEquals("112", Places.dialable("n/a; 112"));
    }
}
