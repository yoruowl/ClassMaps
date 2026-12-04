package com.example.classmaps;

import androidx.annotation.DrawableRes;
import androidx.annotation.Nullable;

import com.google.android.gms.maps.model.LatLng;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class CampusBuildings {

    public static final LatLng CAMPUS_CENTER = new LatLng(44.7983, -91.4988);
    public static final float CAMPUS_ZOOM = 17.2f;

    public static final class Floor {
        public final String label;
        public final int roomPrefix;
        @DrawableRes public final int imageRes;

        Floor(String label, int roomPrefix, @DrawableRes int imageRes) {
            this.label = label;
            this.roomPrefix = roomPrefix;
            this.imageRes = imageRes;
        }
    }

    public static final class Building {
        public final String name;
        public final String key;
        public final LatLng location;
        public final List<Floor> floors;

        Building(String name, String key, LatLng location, Floor... floors) {
            this.name = name;
            this.key = key;
            this.location = location;
            this.floors = Collections.unmodifiableList(Arrays.asList(floors));
        }

        public int floorIndexForRoom(@Nullable String room) {
            int prefix = roomPrefix(room);
            if (prefix < 0) return -1;
            for (int i = 0; i < floors.size(); i++) {
                if (floors.get(i).roomPrefix == prefix) return i;
            }
            return -1;
        }
    }

    public static final Building SCHNEIDER = new Building(
            "Schneider Hall", "schneider", new LatLng(44.7978365, -91.4979950),
            new Floor("Floor 1", 1, R.drawable.floor_schneider_1),
            new Floor("Floor 2", 2, R.drawable.floor_schneider_2),
            new Floor("Floor 3", 3, R.drawable.floor_schneider_3),
            new Floor("Floor 4", 4, R.drawable.floor_schneider_4),
            new Floor("Penthouse", 5, R.drawable.floor_schneider_penthouse));

    public static final Building CENTENNIAL = new Building(
            "Centennial Hall", "centennial", new LatLng(44.7983928, -91.4984848),
            new Floor("Floor 1", 1, R.drawable.floor_centennial_1),
            new Floor("Floor 2", 2, R.drawable.floor_centennial_2),
            new Floor("Floor 3", 3, R.drawable.floor_centennial_3),
            new Floor("Floor 4", 4, R.drawable.floor_centennial_4),
            new Floor("Floor 5", 5, R.drawable.floor_centennial_5));

    public static final Building PHILLIPS = new Building(
            "Phillips Hall", "phillips", new LatLng(44.7974239, -91.4994356),
            new Floor("Floor 1", 1, R.drawable.floor_phillips_1),
            new Floor("Floor 1 North", 1, R.drawable.floor_phillips_1_north),
            new Floor("Floor 2", 2, R.drawable.floor_phillips_2),
            new Floor("Floor 3", 3, R.drawable.floor_phillips_3),
            new Floor("Floor 4", 4, R.drawable.floor_phillips_4),
            new Floor("Floor 5", 5, R.drawable.floor_phillips_5));


    public static final List<Building> ALL =
            Collections.unmodifiableList(Arrays.asList(SCHNEIDER, CENTENNIAL, PHILLIPS));

    @Nullable
    public static Building find(@Nullable String name) {
        if (name == null) return null;
        String lower = name.toLowerCase(Locale.US);
        for (Building b : ALL) {
            if (lower.contains(b.key)) return b;
        }
        return null;
    }

    static int roomPrefix(@Nullable String room) {
        if (room == null) return -1;
        for (int i = 0; i < room.length(); i++) {
            char c = room.charAt(i);
            if (Character.isDigit(c)) return c - '0';
        }
        return -1;
    }

    private CampusBuildings() {
    }
}
