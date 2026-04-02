package com.example.quizmaster;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.ContentValues;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.AsyncTask;
import android.os.Build;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.provider.MediaStore;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class QuizActivity extends AppCompatActivity {
    private static final int MAX_QUESTIONS = 7;
    private DatabaseHelper dbHelper;
    private TextView tvQuestion, tvScore, tvTimer;
    private RadioGroup rgOptions;
    private RadioButton[] rbs = new RadioButton[4];
    private int currentIndex = 0, score = 0, loggedInUserId;
    private String category;
    private CountDownTimer timer;
    private List<DatabaseHelper.Question> questions;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_quiz);

        dbHelper = new DatabaseHelper(this);
        category = getIntent().getStringExtra("category");
        SharedPreferences pref = getSharedPreferences("UserSession", MODE_PRIVATE);
        loggedInUserId = pref.getInt("userId", 1);

        tvQuestion = findViewById(R.id.tv_question);
        tvScore = findViewById(R.id.tv_score);
        tvTimer = findViewById(R.id.tv_timer);
        rgOptions = findViewById(R.id.rg_options);
        rbs[0] = findViewById(R.id.rb_option1);
        rbs[1] = findViewById(R.id.rb_option2);
        rbs[2] = findViewById(R.id.rb_option3);
        rbs[3] = findViewById(R.id.rb_option4);

        new LoadQuestionsTask().execute(category);
        findViewById(R.id.btn_next).setOnClickListener(v -> checkAnswerAndMoveOn());
    }

    private void loadNextQuestion() {
        if (timer != null) timer.cancel();
        if (currentIndex >= MAX_QUESTIONS || questions == null || currentIndex >= questions.size()) {
            endQuiz();
            return;
        }
        DatabaseHelper.Question q = questions.get(currentIndex);
        tvQuestion.setText("Q" + (currentIndex + 1) + ": " + q.question);
        for(int i=0; i<4; i++) rbs[i].setText(q.options[i]);
        rgOptions.clearCheck();
        tvScore.setText("Score: " + score);
        startTimer();
    }

    private void startTimer() {
        timer = new CountDownTimer(15000, 1000) {
            @Override public void onTick(long l) { tvTimer.setText("Time: " + (l/1000) + "s"); }
            @Override public void onFinish() { currentIndex++; loadNextQuestion(); }
        }.start();
    }

    private void checkAnswerAndMoveOn() {
        if (timer != null) timer.cancel();
        int selected = -1;
        if (rbs[0].isChecked()) selected = 0;
        else if (rbs[1].isChecked()) selected = 1;
        else if (rbs[2].isChecked()) selected = 2;
        else if (rbs[3].isChecked()) selected = 3;

        if (selected == -1) {
            Toast.makeText(this, "Select answer!", Toast.LENGTH_SHORT).show();
            startTimer();
            return;
        }

        if (selected == questions.get(currentIndex).correctIndex) score += 10;
        currentIndex++;
        loadNextQuestion();
    }

    private void endQuiz() {
        if (timer != null) timer.cancel();

        // 1. Save to SQLite Database
        String date = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(new Date());
        dbHelper.insertScore(loggedInUserId, score, date, category);

        // 2. Prepare Certificate Content
        String certificateContent = "--- QUIZ MASTER CERTIFICATE ---\n" +
                "User ID: " + loggedInUserId + "\n" +
                "Category: " + category + "\n" +
                "Final Score: " + score + "/70\n" +
                "Date: " + date + "\n" +
                "------------------------------";

        // 3. Save to Public Downloads Folder
        saveToPublicDownloads("Quiz_Certificate_" + category + ".txt", certificateContent);

        // 4. Final Dialog with Email Option
        new AlertDialog.Builder(this)
                .setTitle("Quiz Complete")
                .setMessage("Final Score: " + score + "/70\nCertificate saved to Downloads folder.")
                .setPositiveButton("Email Certificate", (d, w) -> prepareEmail())
                .setNegativeButton("Main Menu", (d, w) -> finish())
                .setCancelable(false)
                .show();
    }

    // NEW: Method to save files where you can actually see them on a real phone
    private void saveToPublicDownloads(String fileName, String content) {
        ContentValues values = new ContentValues();
        values.put(MediaStore.MediaColumns.DISPLAY_NAME, fileName);
        values.put(MediaStore.MediaColumns.MIME_TYPE, "text/plain");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.put(MediaStore.MediaColumns.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS);
        }

        Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);

        if (uri != null) {
            try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                if (os != null) {
                    os.write(content.getBytes());
                    Toast.makeText(this, "Saved to Downloads", Toast.LENGTH_SHORT).show();
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    private void prepareEmail() {
        Cursor cursor = dbHelper.getUserProfile(loggedInUserId);
        if (cursor != null && cursor.moveToFirst()) {
            @SuppressLint("Range") String recipient = cursor.getString(cursor.getColumnIndex("email"));
            @SuppressLint("Range") String name = cursor.getString(cursor.getColumnIndex("username"));
            cursor.close();

            // Check if variables are valid before starting the thread
            if (recipient == null || recipient.isEmpty()) return;

            // Show a progress dialog so the user doesn't click twice (prevents the bug)
            android.app.ProgressDialog pd = new android.app.ProgressDialog(QuizActivity.this);
            pd.setMessage("Connecting to Gmail...");
            pd.show();

            new Thread(() -> {
                try {
                    String sub = "Quiz Certificate: " + (category != null ? category : "Quiz");
                    String msg = "Hi " + name + ",\n\nYou scored " + score + "/70 in the " + category + " quiz.";

                    EmailSender.sendEmail(recipient, sub, msg);

                    runOnUiThread(() -> {
                        pd.dismiss();
                        Toast.makeText(QuizActivity.this, "Sent! Check Spam folder.", Toast.LENGTH_LONG).show();
                    });

                } catch (Exception e) {
                    runOnUiThread(() -> {
                        pd.dismiss();
                        // This will show you the EXACT error on your phone screen
                        new AlertDialog.Builder(QuizActivity.this)
                                .setTitle("Email Sync Error")
                                .setMessage(e.getMessage())
                                .setPositiveButton("OK", null)
                                .show();
                    });
                }
            }).start();
        }
    }

    private class LoadQuestionsTask extends AsyncTask<String, Void, List<DatabaseHelper.Question>> {
        @Override protected List<DatabaseHelper.Question> doInBackground(String... p) {
            return dbHelper.getQuestionsByCategory(p[0]);
        }
        @Override protected void onPostExecute(List<DatabaseHelper.Question> q) {
            questions = q;
            loadNextQuestion();
        }
    }
}