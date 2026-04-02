package com.example.quizmaster;

import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

public class LoginActivity extends AppCompatActivity {

    private DatabaseHelper db;
    private EditText etUser, etPass;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.active_login);

        db = new DatabaseHelper(this);
        etUser = findViewById(R.id.et_login_user);
        etPass = findViewById(R.id.et_login_pass);

        // Check if user is already logged in
        SharedPreferences pref = getSharedPreferences("UserSession", MODE_PRIVATE);
        if (pref.contains("userId")) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
        }

        findViewById(R.id.btn_login).setOnClickListener(v -> {
            String identifier = etUser.getText().toString().trim();
            String password = etPass.getText().toString().trim();

            if (identifier.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show();
                return;
            }

            Cursor cursor = db.checkLogin(identifier, password);

            if (cursor != null && cursor.moveToFirst()) {
                // Get User Data from Cursor
                int userId = cursor.getInt(cursor.getColumnIndexOrThrow("id"));
                String username = cursor.getString(cursor.getColumnIndexOrThrow("username"));
                String email = cursor.getString(cursor.getColumnIndexOrThrow("email"));

                // SAVE SESSION: This is critical for QuizActivity and Leaderboard
                SharedPreferences.Editor editor = pref.edit();
                editor.putInt("userId", userId);
                editor.putString("username", username);
                editor.putString("email", email);
                editor.apply();

                Toast.makeText(this, "Welcome back, " + username, Toast.LENGTH_SHORT).show();

                Intent intent = new Intent(this, MainActivity.class);
                startActivity(intent);
                finish();
                cursor.close();
            } else {
                Toast.makeText(this, "Invalid Username/Email or Password", Toast.LENGTH_SHORT).show();
            }
        });

        findViewById(R.id.tv_register_link).setOnClickListener(v ->
                startActivity(new Intent(this, RegisterActivity.class)));
    }
}