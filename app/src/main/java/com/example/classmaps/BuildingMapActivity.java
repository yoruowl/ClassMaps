package com.example.classmaps;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.classmaps.ui.FloorPlanView;
import com.google.android.material.tabs.TabLayout;

import java.util.Locale;


public class BuildingMapActivity extends BaseActivity {

    public static final String EXTRA_BUILDING = "com.example.classmaps.extra.BUILDING";
    public static final String EXTRA_ROOM = "com.example.classmaps.extra.ROOM";
    /** Set by RouteActivity: we're already routing, so hide the Directions button. */
    public static final String EXTRA_FROM_ROUTE = "com.example.classmaps.extra.FROM_ROUTE";
    private static final String STATE_FLOOR = "floor";
    private static final String TAG = "BuildingMap";

    public static Intent createIntent(Context context, String building, @Nullable String room) {
        return new Intent(context, BuildingMapActivity.class)
                .putExtra(EXTRA_BUILDING, building)
                .putExtra(EXTRA_ROOM, room);
    }

    private CampusBuildings.Building building;
    private FloorPlanView floorPlanView;
    private String room;
    private int currentFloor;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_building_map);

        String buildingName = getIntent().getStringExtra(EXTRA_BUILDING);
        building = CampusBuildings.find(buildingName);
        if (building == null) {
            Toast.makeText(this, getString(R.string.unknown_building, buildingName),
                    Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        room = RoomLocations.normalize(getIntent().getStringExtra(EXTRA_ROOM));

        ((TextView) findViewById(R.id.tv_screen_title)).setText(building.name);
        floorPlanView = findViewById(R.id.floor_plan_view);
        floorPlanView.setOnImageLongPressListener(this::copyRoomLine);

        View directions = findViewById(R.id.btn_directions);
        if (getIntent().getBooleanExtra(EXTRA_FROM_ROUTE, false)) {
            directions.setVisibility(View.GONE);
        } else {
            directions.setOnClickListener(v -> {
                startActivity(RouteActivity.createIntent(this, building.name, room));
                finish(); // the route opens a fresh floor plan when you arrive
            });
        }

        int roomFloor = floorIndexForRoom();
        int startFloor;
        if (savedInstanceState != null) {
            startFloor = savedInstanceState.getInt(STATE_FLOOR, 0);
        } else if (roomFloor >= 0) {
            startFloor = roomFloor;
        } else {
            startFloor = 0;
            int prefix = CampusBuildings.roomPrefix(room);
            if (prefix >= 0) {
                Toast.makeText(this, getString(R.string.floor_not_mapped, prefix, building.name,
                        building.floors.get(0).label), Toast.LENGTH_LONG).show();
            }
        }
        startFloor = Math.max(0, Math.min(startFloor, building.floors.size() - 1));

        TextView tvRoomFloor = findViewById(R.id.tv_room_floor);
        if (room.isEmpty()) {
            tvRoomFloor.setText(building.name);
        } else if (roomFloor >= 0) {
            tvRoomFloor.setText(getString(R.string.room_on_floor, room, building.floors.get(roomFloor).label));
        } else {
            tvRoomFloor.setText(getString(R.string.room_only, room));
        }

        setUpFloorTabs(startFloor);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_FLOOR, currentFloor);
    }

    private int floorIndexForRoom() {
        if (room.isEmpty()) return -1;
        for (int i = 0; i < building.floors.size(); i++) {
            if (RoomLocations.find(this, building.floors.get(i).imageRes, room) != null) return i;
        }
        return building.floorIndexForRoom(room);
    }

    private void setUpFloorTabs(int startFloor) {
        TabLayout tabs = findViewById(R.id.floor_tabs);
        for (CampusBuildings.Floor floor : building.floors) {
            tabs.addTab(tabs.newTab().setText(floor.label), false);
        }
        TabLayout.Tab start = tabs.getTabAt(startFloor);
        if (start != null) start.select();
        showFloor(startFloor);

        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                showFloor(tab.getPosition());
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
                floorPlanView.resetZoom();
            }
        });
    }

    private void showFloor(int index) {
        currentFloor = index;
        int imageRes = building.floors.get(index).imageRes;
        floorPlanView.setFloorPlan(imageRes);

        float[] pin = RoomLocations.find(this, imageRes, room);
        if (pin != null) {
            floorPlanView.setMarker(pin[0], pin[1]);
            floorPlanView.focusOn(pin[0], pin[1]);
        }
    }

    private void copyRoomLine(float x, float y) {
        String image = getResources().getResourceEntryName(building.floors.get(currentFloor).imageRes);
        String line = String.format(Locale.US, "\"%s\": [%.4f, %.4f]", room.isEmpty() ? "ROOM" : room, x, y);
        Log.i(TAG, image + " -> " + line);
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) clipboard.setPrimaryClip(ClipData.newPlainText("room", line));
        Toast.makeText(this, image + "\n" + line + "\n(copied)", Toast.LENGTH_LONG).show();
    }
}
