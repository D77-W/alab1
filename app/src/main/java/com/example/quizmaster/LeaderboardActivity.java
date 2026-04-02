package com.example.quizmaster;

import android.database.Cursor;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.SimpleCursorAdapter;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

public class LeaderboardActivity extends AppCompatActivity {

    private DatabaseHelper db;
    private ListView lv;
    private LinearLayout chart;
    private Spinner spinnerCategory;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_leaderboard);

        db = new DatabaseHelper(this);
        lv = findViewById(R.id.lv_leaderboard);
        chart = findViewById(R.id.chart_layout);
        spinnerCategory = findViewById(R.id.spinner_category);

        // 1. Setup Spinner Options
        String[] categories = {"general", "current", "location"};
        ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, categories);
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerCategory.setAdapter(spinnerAdapter);

        // 2. Set Listener for Spinner Selection
        spinnerCategory.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                String selectedCategory = categories[position];
                refreshLeaderboard(selectedCategory);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private void refreshLeaderboard(String category) {
        Cursor cursor = db.getLeaderboardByCategory(category);

        // Safety Check
        if (cursor == null || cursor.getCount() == 0) {
            lv.setAdapter(null);
            if (chart != null) chart.removeAllViews();
            Toast.makeText(this, "No scores for " + category, Toast.LENGTH_SHORT).show();
            return;
        }

        // 3. Setup ListView Adapter with Rank Badges
        SimpleCursorAdapter adapter = new SimpleCursorAdapter(
                this,
                android.R.layout.simple_list_item_2,
                cursor,
                new String[]{"username", "score"},
                new int[]{android.R.id.text1, android.R.id.text2},
                0);

        // Add 🥇🥈🥉 to names programmatically
        adapter.setViewBinder((view, cursorData, columnIndex) -> {
            if (view.getId() == android.R.id.text1) {
                int position = cursorData.getPosition();
                String name = cursorData.getString(columnIndex);
                String badge = "";
                if (position == 0) badge = "🥇 ";
                else if (position == 1) badge = "🥈 ";
                else if (position == 2) badge = "🥉 ";
                ((TextView) view).setText(badge + name);
                return true;
            }
            return false;
        });

        lv.setAdapter(adapter);

        // 4. Update the Bar Chart
        updateChart(cursor);
    }

    private void updateChart(Cursor cursor) {
        if (chart == null) return;
        chart.removeAllViews();
        chart.setGravity(Gravity.BOTTOM);

        if (cursor.moveToFirst()) {
            int scoreIdx = cursor.getColumnIndexOrThrow("score");
            int nameIdx = cursor.getColumnIndexOrThrow("username");
            int count = 0;

            do {
                int scoreVal = cursor.getInt(scoreIdx);
                String uName = cursor.getString(nameIdx);

                LinearLayout barContainer = new LinearLayout(this);
                barContainer.setOrientation(LinearLayout.VERTICAL);
                barContainer.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);

                View bar = new View(this);
                // Adjust height scaling for max score of 70
                int barHeight = Math.max(10, scoreVal * 15);

                LinearLayout.LayoutParams barParams = new LinearLayout.LayoutParams(60, barHeight);
                barParams.setMargins(15, 0, 15, 0);
                bar.setLayoutParams(barParams);

                // Color top 3 bars
                if (count == 0) bar.setBackgroundColor(Color.parseColor("#FFD700"));
                else if (count == 1) bar.setBackgroundColor(Color.parseColor("#C0C0C0"));
                else if (count == 2) bar.setBackgroundColor(Color.parseColor("#CD7F32"));
                else bar.setBackgroundColor(Color.parseColor("#4CAF50"));

                TextView nameLabel = new TextView(this);
                nameLabel.setText(uName.substring(0, Math.min(uName.length(), 3)));
                nameLabel.setTextSize(10);

                barContainer.addView(bar);
                barContainer.addView(nameLabel);
                chart.addView(barContainer);

                count++;
            } while (cursor.moveToNext() && count < 5); // Limit chart to top 5
        }
    }
}