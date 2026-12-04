package com.example.classmaps;

import android.content.Context;
import android.util.Log;

import androidx.annotation.DrawableRes;
import androidx.annotation.Nullable;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;


public final class RoomLocations {

    private static final String TAG = "RoomLocations";
    private static JSONObject data;

    @Nullable
    public static float[] find(Context context, @DrawableRes int imageRes, @Nullable String room) {
        String key = normalize(room);
        if (key.isEmpty()) return null;
        String imageName = context.getResources().getResourceEntryName(imageRes);
        JSONObject floor = load(context).optJSONObject(imageName);
        if (floor == null) return null;
        JSONArray xy = floor.optJSONArray(key);
        if (xy == null || xy.length() < 2) return null;
        return new float[]{(float) xy.optDouble(0), (float) xy.optDouble(1)};
    }

    public static String normalize(@Nullable String room) {
        if (room == null) return "";
        return room.trim().replace(" ", "").toUpperCase(Locale.US);
    }

    private static synchronized JSONObject load(Context context) {
        if (data == null) {
            try (InputStream in = context.getAssets().open("room_locations.json")) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int n;
                while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
                data = new JSONObject(out.toString("UTF-8"));
            } catch (IOException | JSONException e) {
                Log.w(TAG, "Couldn't read room_locations.json", e);
                data = new JSONObject();
            }
        }
        return data;
    }

    private RoomLocations() {
    }
}
