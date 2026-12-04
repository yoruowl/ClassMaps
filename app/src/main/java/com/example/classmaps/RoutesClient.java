package com.example.classmaps;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.Nullable;

import com.google.android.gms.maps.model.LatLng;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class RoutesClient {

    public interface Callback {
        void onRoute(Route route);

        void onError(String message);
    }

    public static final class Route {
        public final List<LatLng> points;
        public final int distanceMeters;
        public final int durationSeconds;

        Route(List<LatLng> points, int distanceMeters, int durationSeconds) {
            this.points = Collections.unmodifiableList(points);
            this.distanceMeters = distanceMeters;
            this.durationSeconds = durationSeconds;
        }
    }

    private static final String ENDPOINT = "https://routes.googleapis.com/directions/v2:computeRoutes";
    private static final String FIELD_MASK =
            "routes.distanceMeters,routes.duration,routes.polyline.encodedPolyline";

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public static void walkingRoute(Context context, LatLng from, LatLng to, Callback callback) {
        Context app = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            try {
                Route route = request(app, from, to);
                MAIN.post(() -> callback.onRoute(route));
            } catch (IOException | JSONException e) {
                String message = e.getMessage() == null ? e.toString() : e.getMessage();
                MAIN.post(() -> callback.onError(message));
            }
        });
    }

    private static Route request(Context context, LatLng from, LatLng to) throws IOException, JSONException {
        String key = apiKey(context);
        if (key.isEmpty()) throw new IOException("No MAPS_API_KEY in local.properties");

        JSONObject body = new JSONObject()
                .put("origin", waypoint(from))
                .put("destination", waypoint(to))
                .put("travelMode", "WALK");

        HttpURLConnection conn = (HttpURLConnection) new URL(ENDPOINT).openConnection();
        try {
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(10_000);
            conn.setReadTimeout(15_000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            conn.setRequestProperty("X-Goog-Api-Key", key);
            conn.setRequestProperty("X-Goog-FieldMask", FIELD_MASK);
            // Needed when the key is restricted to Android apps.
            conn.setRequestProperty("X-Android-Package", context.getPackageName());
            String cert = signingCertSha1(context);
            if (cert != null) conn.setRequestProperty("X-Android-Cert", cert);

            try (OutputStream out = conn.getOutputStream()) {
                out.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }

            int code = conn.getResponseCode();
            String text = readAll(code >= 400 ? conn.getErrorStream() : conn.getInputStream());
            if (code >= 400) {
                String message = text;
                try {
                    message = new JSONObject(text).getJSONObject("error").getString("message");
                } catch (JSONException ignored) {
                    // Not JSON; show the raw text.
                }
                throw new IOException("Routes API error " + code + ": " + message);
            }

            JSONArray routes = new JSONObject(text).optJSONArray("routes");
            if (routes == null || routes.length() == 0) throw new IOException("No walking route found");
            JSONObject route = routes.getJSONObject(0);
            List<LatLng> points = decodePolyline(route.getJSONObject("polyline").getString("encodedPolyline"));
            int meters = route.optInt("distanceMeters", 0);
            int seconds = parseDuration(route.optString("duration", "0s"));
            return new Route(points, meters, seconds);
        } finally {
            conn.disconnect();
        }
    }

    private static JSONObject waypoint(LatLng p) throws JSONException {
        JSONObject latLng = new JSONObject().put("latitude", p.latitude).put("longitude", p.longitude);
        return new JSONObject().put("location", new JSONObject().put("latLng", latLng));
    }

    private static int parseDuration(String value) {
        try {
            return (int) Math.round(Double.parseDouble(value.replace("s", "")));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    static List<LatLng> decodePolyline(String encoded) {
        List<LatLng> points = new ArrayList<>();
        int index = 0;
        int lat = 0;
        int lng = 0;
        while (index < encoded.length()) {
            int[] result = new int[2];
            for (int i = 0; i < 2; i++) {
                int shift = 0;
                int value = 0;
                int b;
                do {
                    b = encoded.charAt(index++) - 63;
                    value |= (b & 0x1f) << shift;
                    shift += 5;
                } while (b >= 0x20 && index < encoded.length());
                result[i] = (value & 1) != 0 ? ~(value >> 1) : (value >> 1);
            }
            lat += result[0];
            lng += result[1];
            points.add(new LatLng(lat / 1e5, lng / 1e5));
        }
        return points;
    }

    private static String readAll(@Nullable InputStream in) throws IOException {
        if (in == null) return "";
        try (InputStream stream = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int n;
            while ((n = stream.read(buffer)) > 0) out.write(buffer, 0, n);
            return out.toString("UTF-8");
        }
    }

    /** The key from the manifest (filled in from local.properties). */
    static String apiKey(Context context) {
        try {
            ApplicationInfo info = context.getPackageManager()
                    .getApplicationInfo(context.getPackageName(), PackageManager.GET_META_DATA);
            String key = info.metaData == null ? null : info.metaData.getString("com.google.android.geo.API_KEY");
            return key == null ? "" : key.trim();
        } catch (PackageManager.NameNotFoundException e) {
            return "";
        }
    }

    /** SHA-1 of this app's certificate (used for google Api permissions) */
    @SuppressWarnings("deprecation")
    @Nullable
    private static String signingCertSha1(Context context) {
        try {
            PackageManager pm = context.getPackageManager();
            Signature[] signatures;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageInfo info = pm.getPackageInfo(context.getPackageName(),
                        PackageManager.GET_SIGNING_CERTIFICATES);
                signatures = info.signingInfo == null ? null : info.signingInfo.getApkContentsSigners();
            } else {
                signatures = pm.getPackageInfo(context.getPackageName(),
                        PackageManager.GET_SIGNATURES).signatures;
            }
            if (signatures == null || signatures.length == 0) return null;
            byte[] digest = MessageDigest.getInstance("SHA-1").digest(signatures[0].toByteArray());
            StringBuilder hex = new StringBuilder();
            for (byte b : digest) hex.append(String.format(Locale.US, "%02X", b));
            return hex.toString();
        } catch (PackageManager.NameNotFoundException | NoSuchAlgorithmException e) {
            return null;
        }
    }

    private RoutesClient() {
    }
}
