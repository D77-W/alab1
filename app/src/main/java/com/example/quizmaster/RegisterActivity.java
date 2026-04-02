package com.example.quizmaster;



import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

public class RegisterActivity extends AppCompatActivity {

    private DatabaseHelper db;
    private EditText etUser, etEmail, etPass, etConfirmPass;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.active_register);

        db = new DatabaseHelper(this);

        etUser = findViewById(R.id.et_reg_user);
        etEmail = findViewById(R.id.et_reg_email);
        etPass = findViewById(R.id.et_reg_pass);
        etConfirmPass = findViewById(R.id.et_reg_confirm_pass);

        findViewById(R.id.btn_register).setOnClickListener(v -> {
            String user = etUser.getText().toString().trim();
            String email = etEmail.getText().toString().trim();
            String pass = etPass.getText().toString().trim();
            String confirm = etConfirmPass.getText().toString().trim();

            // 1. Validation Checks
            if (user.isEmpty() || email.isEmpty() || pass.isEmpty()) {
                Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show();
                return;
            }

            if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                Toast.makeText(this, "Invalid email format", Toast.LENGTH_SHORT).show();
                return;
            }

            if (!pass.equals(confirm)) {
                Toast.makeText(this, "Passwords do not match", Toast.LENGTH_SHORT).show();
                return;
            }

            // 2. Insert into Database
            boolean success = db.registerUser(user, email, pass);

            if (success) {
                Toast.makeText(this, "Registration Successful!", Toast.LENGTH_SHORT).show();

                // Redirect to Login
                Intent intent = new Intent(this, LoginActivity.class);
                startActivity(intent);
                finish();
            } else {
                Toast.makeText(this, "Registration Failed (User/Email may already exist)", Toast.LENGTH_LONG).show();
            }
        });

        // Link back to Login page
        findViewById(R.id.tv_login_link).setOnClickListener(v -> {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
        });
    }
}