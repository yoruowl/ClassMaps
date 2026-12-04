package com.example.classmaps;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.ImageButton;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;

public class MainActivity extends BaseActivity implements OnMapReadyCallback {

    private static final String STATE_AVOID_STAIRS = "avoid_stairs";

    private ImageButton btnStairs;
    private boolean avoidStairs;

    private GoogleMap map;
    private boolean askForLocation;

    private final ActivityResultLauncher<String[]> locationPermissionRequest =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(),
                    result -> enableMyLocation());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        if (savedInstanceState != null) {
            avoidStairs = savedInstanceState.getBoolean(STATE_AVOID_STAIRS, false);
        }
        // Only ask for location the first time the screen opens, not on every rotation.
        askForLocation = savedInstanceState == null;

        SupportMapFragment mapFragment =
                (SupportMapFragment) getSupportFragmentManager().findFragmentById(R.id.map_fragment);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        }
        warnIfApiKeyMissing();

        btnStairs = findViewById(R.id.btn_accessibility);
        btnStairs.setSelected(avoidStairs);
        btnStairs.setOnClickListener(v -> toggleStairs());

        findViewById(R.id.btn_report_hazard).setOnClickListener(
                v -> startActivity(new Intent(this, HazardReportActivity.class)));
        findViewById(R.id.btn_find_room).setOnClickListener(
                v -> startActivity(new Intent(this, RoomFinderActivity.class)));
        findViewById(R.id.btn_schedule).setOnClickListener(
                v -> startActivity(new Intent(this, ScheduleActivity.class)));
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(STATE_AVOID_STAIRS, avoidStairs);
    }


    @Override
    public void onMapReady(@NonNull GoogleMap googleMap) {
        map = googleMap;

        int topPadding = getResources().getDimensionPixelSize(R.dimen.map_button_size)
                + 2 * getResources().getDimensionPixelSize(R.dimen.field_spacing);
        map.setPadding(0, topPadding, 0, 0);
        map.getUiSettings().setMapToolbarEnabled(false);
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(
                CampusBuildings.CAMPUS_CENTER, CampusBuildings.CAMPUS_ZOOM));

        for (CampusBuildings.Building building : CampusBuildings.ALL) {
            Marker marker = map.addMarker(new MarkerOptions()
                    .position(building.location)
                    .title(building.name)
                    .snippet(getString(R.string.map_marker_snippet)));
            if (marker != null) marker.setTag(building);
        }

        // Tap a marker to see its name, then tap the label to open the floor plans.
        map.setOnInfoWindowClickListener(marker -> {
            Object tag = marker.getTag();
            if (tag instanceof CampusBuildings.Building) {
                CampusBuildings.Building building = (CampusBuildings.Building) tag;
                startActivity(BuildingMapActivity.createIntent(this, building.name, null));
            }
        });

        if (hasLocationPermission()) {
            enableMyLocation();
        } else if (askForLocation) {
            askForLocation = false;
            locationPermissionRequest.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION});
        }
    }

    private boolean hasLocationPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }


    @SuppressLint("MissingPermission") // checked by hasLocationPermission()
    private void enableMyLocation() {
        if (map == null || !hasLocationPermission()) return;
        map.setMyLocationEnabled(true);
    }

    private void warnIfApiKeyMissing() {
        try {
            ApplicationInfo info = getPackageManager()
                    .getApplicationInfo(getPackageName(), PackageManager.GET_META_DATA);
            String key = info.metaData == null
                    ? null : info.metaData.getString("com.google.android.geo.API_KEY");
            if (key == null || key.trim().isEmpty()) {
                Toast.makeText(this, R.string.map_missing_key, Toast.LENGTH_LONG).show();
            }
        } catch (PackageManager.NameNotFoundException ignored) {
            // Can't happen for our own package.
        }
    }

    private void toggleStairs() {
        avoidStairs = !avoidStairs;
        btnStairs.setSelected(avoidStairs);
        Toast.makeText(this,
                avoidStairs ? R.string.toast_accessibility_on : R.string.toast_accessibility_off,
                Toast.LENGTH_SHORT).show();
    }
}
