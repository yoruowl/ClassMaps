package com.example.classmaps;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Bundle;
import android.os.Looper;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.Polyline;
import com.google.android.gms.maps.model.PolylineOptions;


public class RouteActivity extends BaseActivity implements OnMapReadyCallback {

    public static final String EXTRA_BUILDING = "com.example.classmaps.extra.ROUTE_BUILDING";
    public static final String EXTRA_ROOM = "com.example.classmaps.extra.ROUTE_ROOM";

    private static final float ARRIVED_METERS = 35f;
    private static final float TOO_FAR_METERS = 10_000f;

    public static Intent createIntent(Context context, String building, @Nullable String room) {
        return new Intent(context, RouteActivity.class)
                .putExtra(EXTRA_BUILDING, building)
                .putExtra(EXTRA_ROOM, room);
    }

    private CampusBuildings.Building building;
    private String room;

    private GoogleMap map;
    private Polyline routeLine;
    private TextView tvStatus;

    private FusedLocationProviderClient locationClient;
    private boolean routeRequested;
    private boolean arrived;

    private final LocationCallback locationCallback = new LocationCallback() {
        @Override
        public void onLocationResult(@NonNull LocationResult result) {
            Location location = result.getLastLocation();
            if (location != null) onLocation(location);
        }
    };

    private final ActivityResultLauncher<String[]> locationPermissionRequest =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                if (hasLocationPermission()) {
                    startLocationUpdates();
                } else {
                    tvStatus.setText(R.string.route_need_permission);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_route);

        String buildingName = getIntent().getStringExtra(EXTRA_BUILDING);
        building = CampusBuildings.find(buildingName);
        if (building == null) {
            Toast.makeText(this, getString(R.string.unknown_building, buildingName), Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        String roomExtra = getIntent().getStringExtra(EXTRA_ROOM);
        room = roomExtra == null ? "" : roomExtra.trim();

        ((TextView) findViewById(R.id.tv_screen_title)).setText(getString(R.string.route_title, building.name));
        ((TextView) findViewById(R.id.tv_route_destination)).setText(room.isEmpty()
                ? getString(R.string.route_destination_building, building.name)
                : getString(R.string.route_destination_room, building.name, room));
        tvStatus = findViewById(R.id.tv_route_status);
        tvStatus.setText(R.string.route_finding_location);
        findViewById(R.id.btn_im_here).setOnClickListener(v -> openFloorPlan());

        locationClient = LocationServices.getFusedLocationProviderClient(this);
        SupportMapFragment mapFragment =
                (SupportMapFragment) getSupportFragmentManager().findFragmentById(R.id.route_map_fragment);
        if (mapFragment != null) mapFragment.getMapAsync(this);
    }

    @Override
    public void onMapReady(@NonNull GoogleMap googleMap) {
        map = googleMap;
        map.getUiSettings().setMapToolbarEnabled(false);
        map.addMarker(new MarkerOptions().position(building.location).title(building.name));
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(building.location, 17f));

        if (hasLocationPermission()) {
            startLocationUpdates();
        } else {
            locationPermissionRequest.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION});
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (map != null && hasLocationPermission()) startLocationUpdates();
    }

    @Override
    protected void onPause() {
        super.onPause();
        locationClient.removeLocationUpdates(locationCallback);
    }


    private boolean hasLocationPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    @SuppressLint("MissingPermission") // only called after hasLocationPermission()
    private void startLocationUpdates() {
        if (map == null) return;
        map.setMyLocationEnabled(true);

        locationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnSuccessListener(this, location -> {
                    if (location != null) {
                        onLocation(location);
                    } else if (!routeRequested) {
                        tvStatus.setText(R.string.route_no_location);
                    }
                });
        LocationRequest request = new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5_000L)
                .setMinUpdateIntervalMillis(2_000L)
                .build();
        locationClient.requestLocationUpdates(request, locationCallback, Looper.getMainLooper());
    }

    private void onLocation(Location location) {
        float[] meters = new float[1];
        Location.distanceBetween(location.getLatitude(), location.getLongitude(),
                building.location.latitude, building.location.longitude, meters);
        float distance = meters[0];

        if (distance <= ARRIVED_METERS) {
            if (!arrived) {
                arrived = true;
                Toast.makeText(this, getString(R.string.route_arrived, building.name), Toast.LENGTH_SHORT).show();
                openFloorPlan();
            }
            return;
        }
        if (routeRequested) return;
        routeRequested = true;

        if (distance > TOO_FAR_METERS) {
            tvStatus.setText(getString(R.string.route_too_far, Math.round(distance / 1000f)));
            return;
        }

        tvStatus.setText(R.string.route_loading);
        LatLng from = new LatLng(location.getLatitude(), location.getLongitude());
        RoutesClient.walkingRoute(this, from, building.location, new RoutesClient.Callback() {
            @Override
            public void onRoute(RoutesClient.Route route) {
                if (isFinishing() || isDestroyed()) return;
                drawRoute(route);
            }

            @Override
            public void onError(String message) {
                if (isFinishing() || isDestroyed()) return;
                routeRequested = false; // try again on the next location update
                tvStatus.setText(getString(R.string.route_error, message));
            }
        });
    }



    private void drawRoute(RoutesClient.Route route) {
        if (map == null || route.points.isEmpty()) return;
        if (routeLine != null) routeLine.remove();
        float density = getResources().getDisplayMetrics().density;
        routeLine = map.addPolyline(new PolylineOptions()
                .addAll(route.points)
                .width(6 * density)
                .color(ContextCompat.getColor(this, R.color.route)));

        LatLngBounds.Builder bounds = new LatLngBounds.Builder();
        for (LatLng p : route.points) bounds.include(p);
        bounds.include(building.location);
        try {
            map.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds.build(), (int) (48 * density)));
        } catch (IllegalStateException notLaidOutYet) {
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(building.location, 17f));
        }

        int minutes = Math.max(1, Math.round(route.durationSeconds / 60f));
        tvStatus.setText(getString(R.string.route_summary, minutes, route.distanceMeters));
    }

    private void openFloorPlan() {
        startActivity(BuildingMapActivity.createIntent(this, building.name, room)
                .putExtra(BuildingMapActivity.EXTRA_FROM_ROUTE, true));
    }
}
