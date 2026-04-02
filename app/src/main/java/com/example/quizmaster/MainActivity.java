package com.example.quizmaster;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.AlarmManager;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.ContentValues;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Log;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {
    private DatabaseHelper dbHelper;
    private SharedPreferences pref;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        dbHelper = new DatabaseHelper(this);
        pref = getSharedPreferences("UserSession", MODE_PRIVATE);

        // 1. Session Security Check
        if (!pref.contains("userId")) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        // 2. NEW: Request Notification Permission for Reminders (Android 13+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.POST_NOTIFICATIONS}, 102);
            }
        }

        // Welcome Message
        String username = pref.getString("username", "User");
        Toast.makeText(this, "Welcome " + username, Toast.LENGTH_SHORT).show();

        // 3. Button Listeners
        findViewById(R.id.btn_start_quiz).setOnClickListener(v -> startQuiz("general"));
        findViewById(R.id.btn_location_quiz).setOnClickListener(v -> checkLocationAndStart());
        findViewById(R.id.btn_current_affairs).setOnClickListener(v -> startQuiz("current"));
        findViewById(R.id.btn_leaderboard).setOnClickListener(v ->
                startActivity(new Intent(this, LeaderboardActivity.class)));

        // Sync from API
        findViewById(R.id.btn_download_packs).setOnClickListener(v -> downloadFromApi());

        // Reminder Logic
        findViewById(R.id.btn_set_reminder).setOnClickListener(v -> showReminderTimePicker());

        // NEW: View Reminder History
        findViewById(R.id.btn_view_reminders).setOnClickListener(v -> showReminderHistory());

        // Logout
        findViewById(R.id.btn_logout).setOnClickListener(v -> logout());
    }

    private void startQuiz(String category) {
        Intent i = new Intent(this, QuizActivity.class);
        i.putExtra("category", category);
        startActivity(i);
    }

    private void checkLocationAndStart() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, 101);
            return;
        }
        LocationManager lm = (LocationManager) getSystemService(LOCATION_SERVICE);
        try {
            Location loc = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER);
            if (loc != null) {
                Toast.makeText(this, "Lat: " + loc.getLatitude() + " Lon: " + loc.getLongitude(), Toast.LENGTH_SHORT).show();
            }
        } catch (SecurityException e) { e.printStackTrace(); }
        startQuiz("location");
    }

    private void downloadFromApi() {
        String[] categories = {"General Knowledge", "Current Affairs", "Geography (Location)"};
        new AlertDialog.Builder(this)
                .setTitle("Select Category to Sync")
                .setItems(categories, (dialog, which) -> {
                    ApiService api = new ApiService(this);
                    String categoryKey = (which == 0) ? "general" : (which == 1) ? "current" : "location";
                    api.fetchAndStoreQuestions(categoryKey);
                }).show();
    }

    private void showReminderTimePicker() {
        final Calendar calendar = Calendar.getInstance();
        new android.app.DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
            calendar.set(Calendar.YEAR, year);
            calendar.set(Calendar.MONTH, month);
            calendar.set(Calendar.DAY_OF_MONTH, dayOfMonth);

            new android.app.TimePickerDialog(this, (tView, hourOfDay, minute) -> {
                calendar.set(Calendar.HOUR_OF_DAY, hourOfDay);
                calendar.set(Calendar.MINUTE, minute);
                calendar.set(Calendar.SECOND, 0);

                scheduleAlarm(calendar.getTimeInMillis());

                SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault());
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("Reminder Set")
                        .setMessage("Alarm scheduled for: " + sdf.format(calendar.getTime()))
                        .setPositiveButton("OK", null)
                        .show();

            }, calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE), false).show();
        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show();
    }

    @SuppressLint("ScheduleExactAlarm")
    private void scheduleAlarm(long timeInMillis) {
        AlarmManager am = (AlarmManager) getSystemService(ALARM_SERVICE);

        // 1. CRITICAL PERMISSION CHECK (Fixes the Home Screen Jump)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (!am.canScheduleExactAlarms()) {
                Intent intent = new Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM);
                startActivity(intent);
                return; // Stop here so it doesn't crash
            }
        }

        Intent intent = new Intent(this, QuizReminderReceiver.class);
        PendingIntent pi = PendingIntent.getBroadcast(this, 0, intent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        // 2. Schedule the Alarm
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timeInMillis, pi);
        } else {
            am.setExact(AlarmManager.RTC_WAKEUP, timeInMillis, pi);
        }

        // 3. FORCE SAVE TO HISTORY (Using .commit() for real phones)
        SimpleDateFormat sdf = new SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault());
        String newEntry = "Scheduled: " + sdf.format(new Date(timeInMillis));
        String oldHistory = pref.getString("rem_history", "");

        // .commit() writes to the disk IMMEDIATELY
        pref.edit().putString("rem_history", newEntry + "\n" + oldHistory).commit();

        // 4. Success Toast (Confirms we are still in the app)
        Toast.makeText(this, "Reminder saved to history!", Toast.LENGTH_SHORT).show();
    }

    private void showReminderHistory() {
        // Read the "rem_history" key we saved above
        String data = pref.getString("rem_history", "No history found.");

        new AlertDialog.Builder(this)
                .setTitle("🔔 Reminder History")
                .setMessage(data)
                .setCancelable(true)
                .setPositiveButton("OK", (dialog, which) -> dialog.dismiss()) // Just close dialog
                .setNeutralButton("Clear All", (dialog, which) -> {
                    pref.edit().remove("rem_history").commit(); // Wipe history
                    Toast.makeText(this, "History Cleared", Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    public void saveBankToDownloads(String category, String data) {
        ContentValues values = new ContentValues();
        values.put(MediaStore.MediaColumns.DISPLAY_NAME, "Bank_" + category + ".txt");
        values.put(MediaStore.MediaColumns.MIME_TYPE, "text/plain");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.put(MediaStore.MediaColumns.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS);
        }

        Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
        if (uri != null) {
            try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                os.write(data.getBytes());
                Log.d("STORAGE", "Saved Bank to Downloads folder");
            } catch (Exception e) { e.printStackTrace(); }
        }
    }

    private void logout() {
        pref.edit().clear().apply();
        startActivity(new Intent(this, LoginActivity.class));
        finish();
    }
}