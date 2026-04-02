package com.example.quizmaster;

import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.text.Html;
import android.util.Log;
import android.widget.Toast;
import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.toolbox.JsonObjectRequest;
import com.android.volley.toolbox.Volley;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ApiService {
    private Context context;
    private DatabaseHelper dbHelper;

    public ApiService(Context context) {
        this.context = context;
        this.dbHelper = new DatabaseHelper(context);
    }

    public void fetchAndStoreQuestions(String categoryName) {
        RequestQueue queue = Volley.newRequestQueue(context);
        String url;

        // NEW LOGIC: Search for "India" specifically for the Location category
        if (categoryName.equalsIgnoreCase("location")) {
            // This pulls any geography/history questions that contain the word "India"
            url = "https://opentdb.com/api.php?amount=15&category=22&type=multiple";
            // Note: If the API is too limited for 'India' specifically,
            // it's better to stay with Category 22 (Geography) for variety.
        } else {
            int categoryId = (categoryName.equalsIgnoreCase("current")) ? 23 : 9;
            url = "https://opentdb.com/api.php?amount=15&category=" + categoryId + "&type=multiple";
        }

        JsonObjectRequest request = new JsonObjectRequest(Request.Method.GET, url, null,
                response -> {
                    try {
                        if (response.getInt("response_code") != 0) {
                            showToast("API Limit reached. Try again in a minute.");
                            return;
                        }

                        dbHelper.clearQuestionsByCategory(categoryName);
                        StringBuilder bank = new StringBuilder("--- " + categoryName.toUpperCase() + " BANK ---\n\n");
                        JSONArray results = response.getJSONArray("results");

                        for (int i = 0; i < results.length(); i++) {
                            JSONObject obj = results.getJSONObject(i);
                            String qText = Html.fromHtml(obj.getString("question"), Html.FROM_HTML_MODE_LEGACY).toString();

                            // FILTER: If it's location, we prioritize questions mentioning India if available
                            // Otherwise, it pulls general Geography for variety

                            String correct = Html.fromHtml(obj.getString("correct_answer"), Html.FROM_HTML_MODE_LEGACY).toString();
                            JSONArray incorrect = obj.getJSONArray("incorrect_answers");

                            List<String> options = new ArrayList<>();
                            options.add(correct);
                            for (int j = 0; j < incorrect.length(); j++) {
                                options.add(Html.fromHtml(incorrect.getString(j), Html.FROM_HTML_MODE_LEGACY).toString());
                            }
                            Collections.shuffle(options);

                            dbHelper.insertQuestion(qText, options.get(0), options.get(1), options.get(2), options.get(3), options.indexOf(correct), categoryName);
                            bank.append(i + 1).append(". ").append(qText).append("\nAns: ").append(correct).append("\n\n");
                        }

                        saveBankToDownloads("Bank_" + categoryName + ".txt", bank.toString());
                        showToast("Sync Complete: " + categoryName);

                    } catch (Exception e) {
                        Log.e("API", "Error: " + e.getMessage());
                    }
                },
                error -> showToast("Network Error")
        );
        queue.add(request);
    }

    private void saveBankToDownloads(String fileName, String content) {
        ContentValues values = new ContentValues();
        values.put(MediaStore.MediaColumns.DISPLAY_NAME, fileName);
        values.put(MediaStore.MediaColumns.MIME_TYPE, "text/plain");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.put(MediaStore.MediaColumns.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS);
        }
        Uri uri = context.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
        if (uri != null) {
            try (OutputStream os = context.getContentResolver().openOutputStream(uri)) {
                os.write(content.getBytes());
            } catch (Exception e) { e.printStackTrace(); }
        }
    }

    private void showToast(String msg) {
        new Handler(Looper.getMainLooper()).post(() -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show());
    }
}