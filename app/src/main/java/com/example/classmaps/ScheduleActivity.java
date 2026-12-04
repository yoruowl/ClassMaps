package com.example.classmaps;

import android.app.Dialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.Calendar;

public class ScheduleActivity extends AppCompatActivity {

    private static final int NOT_PICKED = -1;

    // Labels for M T W Th F, in the same order as ScheduledClass.days
    private static final int[] DAY_LABELS = {
            R.string.day_mon, R.string.day_tue, R.string.day_wed, R.string.day_thu, R.string.day_fri
    };

    private static class ScheduledClass {
        final String name;
        final String lectureHall;
        final String room;
        final boolean[] days;
        final int startMinutes;
        final int endMinutes;

        ScheduledClass(String name, String lectureHall, String room, boolean[] days,
                       int startMinutes, int endMinutes) {
            this.name = name;
            this.lectureHall = lectureHall;
            this.room = room;
            this.days = days;
            this.startMinutes = startMinutes;
            this.endMinutes = endMinutes;
        }
    }

    private final ArrayList<ScheduledClass> classes = new ArrayList<>();
    private LinearLayout classListContainer;
    private TextView emptyScheduleText;

    private int startMinutes = NOT_PICKED;
    private int endMinutes = NOT_PICKED;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_schedule);

        classListContainer = (LinearLayout) findViewById(R.id.class_list_container);
        emptyScheduleText = (TextView) findViewById(R.id.empty_schedule_text);

        Button addClassButton = (Button) findViewById(R.id.add_class_button);
        addClassButton.setOnClickListener(v -> showClassDialog(null));
    }

    /** Opens the class pop-up. Pass null to add a new class, or an existing class to edit it. */
    private void showClassDialog(@Nullable final ScheduledClass existing) {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_add_class);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        final EditText nameInput = (EditText) dialog.findViewById(R.id.class_name_input);
        final EditText roomInput = (EditText) dialog.findViewById(R.id.room_number_input);
        final Spinner hallSpinner = (Spinner) dialog.findViewById(R.id.lecture_hall_spinner);
        final Button startButton = (Button) dialog.findViewById(R.id.start_time_button);
        final Button endButton = (Button) dialog.findViewById(R.id.end_time_button);
        Button saveButton = (Button) dialog.findViewById(R.id.save_class_button);
        Button cancelButton = (Button) dialog.findViewById(R.id.cancel_class_button);

        final CheckBox[] dayBoxes = new CheckBox[] {
                (CheckBox) dialog.findViewById(R.id.day_mon),
                (CheckBox) dialog.findViewById(R.id.day_tue),
                (CheckBox) dialog.findViewById(R.id.day_wed),
                (CheckBox) dialog.findViewById(R.id.day_thu),
                (CheckBox) dialog.findViewById(R.id.day_fri)
        };

        ArrayAdapter<CharSequence> hallAdapter = ArrayAdapter.createFromResource(
                this, R.array.lecture_halls, R.layout.item_spinner_text);
        hallAdapter.setDropDownViewResource(R.layout.item_spinner_text);
        hallSpinner.setAdapter(hallAdapter);

        if (existing == null) {
            startMinutes = NOT_PICKED;
            endMinutes = NOT_PICKED;
        } else {
            // Fill the pop-up with the class being edited
            ((TextView) dialog.findViewById(R.id.class_dialog_title)).setText(R.string.edit_class_title);
            saveButton.setText(R.string.save_changes_button);
            nameInput.setText(existing.name);
            roomInput.setText(existing.room);
            int hallPosition = hallAdapter.getPosition(existing.lectureHall);
            if (hallPosition >= 0) {
                hallSpinner.setSelection(hallPosition);
            }
            startMinutes = existing.startMinutes;
            endMinutes = existing.endMinutes;
            startButton.setText(formatTime(startMinutes));
            endButton.setText(formatTime(endMinutes));
            for (int i = 0; i < dayBoxes.length; i++) {
                dayBoxes[i].setChecked(existing.days[i]);
            }
        }

        startButton.setOnClickListener(v -> pickTime(startButton, true));
        endButton.setOnClickListener(v -> pickTime(endButton, false));
        cancelButton.setOnClickListener(v -> dialog.dismiss());

        saveButton.setOnClickListener(v -> {
            String name = nameInput.getText().toString().trim();
            String room = roomInput.getText().toString().trim();
            boolean[] days = new boolean[dayBoxes.length];
            boolean anyDay = false;
            for (int i = 0; i < dayBoxes.length; i++) {
                days[i] = dayBoxes[i].isChecked();
                anyDay |= days[i];
            }

            boolean valid = true;
            if (name.isEmpty()) {
                nameInput.setError(getString(R.string.error_required));
                valid = false;
            }
            if (room.isEmpty()) {
                roomInput.setError(getString(R.string.error_required));
                valid = false;
            }
            if (!valid) {
                return;
            }
            if (startMinutes == NOT_PICKED || endMinutes == NOT_PICKED) {
                Toast.makeText(this, getString(R.string.error_pick_times), Toast.LENGTH_SHORT).show();
                return;
            }
            if (endMinutes <= startMinutes) {
                Toast.makeText(this, getString(R.string.error_end_before_start), Toast.LENGTH_SHORT).show();
                return;
            }
            if (!anyDay) {
                Toast.makeText(this, getString(R.string.error_pick_day), Toast.LENGTH_SHORT).show();
                return;
            }

            ScheduledClass saved = new ScheduledClass(name,
                    hallSpinner.getSelectedItem().toString(), room, days, startMinutes, endMinutes);
            int index = existing == null ? -1 : classes.indexOf(existing);
            if (index >= 0) {
                classes.set(index, saved);
                Toast.makeText(this, getString(R.string.class_updated_msg), Toast.LENGTH_SHORT).show();
            } else {
                classes.add(saved);
                Toast.makeText(this, getString(R.string.class_added_msg), Toast.LENGTH_SHORT).show();
            }
            refreshClassList();
            dialog.dismiss();
        });

        dialog.show();
    }

    private void confirmDelete(final ScheduledClass scheduledClass) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.delete_class_title)
                .setMessage(getString(R.string.delete_class_message, scheduledClass.name))
                .setPositiveButton(R.string.delete_button, (d, which) -> {
                    classes.remove(scheduledClass);
                    refreshClassList();
                    Toast.makeText(this, getString(R.string.class_deleted_msg), Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(R.string.cancel_button, null)
                .show();
    }

    /** Called when a class row is tapped. TODO: route the user from where they are to this class. */
    private void openRouteTo(ScheduledClass scheduledClass) {
        String destination = scheduledClass.lectureHall + " " + scheduledClass.room;
        Toast.makeText(this, getString(R.string.route_to_class_placeholder, destination),
                Toast.LENGTH_SHORT).show();
    }

    private void pickTime(final Button target, final boolean isStart) {
        int current = isStart ? startMinutes : endMinutes;
        int hour = current == NOT_PICKED ? 9 : current / 60;
        int minute = current == NOT_PICKED ? 0 : current % 60;

        new TimePickerDialog(this, (picker, pickedHour, pickedMinute) -> {
            int minutes = pickedHour * 60 + pickedMinute;
            if (isStart) {
                startMinutes = minutes;
            } else {
                endMinutes = minutes;
            }
            target.setText(formatTime(minutes));
        }, hour, minute, DateFormat.is24HourFormat(this)).show();
    }

    private String daysText(boolean[] days) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < days.length; i++) {
            if (days[i]) {
                if (text.length() > 0) {
                    text.append(" ");
                }
                text.append(getString(DAY_LABELS[i]));
            }
        }
        return text.toString();
    }

    private void refreshClassList() {
        classListContainer.removeAllViews();
        for (ScheduledClass scheduledClass : classes) {
            addClassRow(scheduledClass);
        }
        emptyScheduleText.setVisibility(classes.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void addClassRow(final ScheduledClass scheduledClass) {
        View row = getLayoutInflater().inflate(R.layout.item_scheduled_class, classListContainer, false);
        ((TextView) row.findViewById(R.id.class_row_name)).setText(scheduledClass.name);
        ((TextView) row.findViewById(R.id.class_row_location))
                .setText(scheduledClass.lectureHall + " " + scheduledClass.room);
        ((TextView) row.findViewById(R.id.class_row_when))
                .setText(daysText(scheduledClass.days) + "  |  " + formatTime(scheduledClass.startMinutes)
                        + " - " + formatTime(scheduledClass.endMinutes));

        ImageButton editButton = (ImageButton) row.findViewById(R.id.class_row_edit);
        ImageButton deleteButton = (ImageButton) row.findViewById(R.id.class_row_delete);
        editButton.setContentDescription(getString(R.string.cd_edit_class, scheduledClass.name));
        deleteButton.setContentDescription(getString(R.string.cd_delete_class, scheduledClass.name));

        editButton.setOnClickListener(v -> showClassDialog(scheduledClass));
        deleteButton.setOnClickListener(v -> confirmDelete(scheduledClass));
        row.setOnClickListener(v -> openRouteTo(scheduledClass));

        classListContainer.addView(row);
    }

    private String formatTime(int minutes) {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, minutes / 60);
        calendar.set(Calendar.MINUTE, minutes % 60);
        return DateFormat.getTimeFormat(this).format(calendar.getTime());
    }
}
