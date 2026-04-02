package com.example.quizmaster;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.util.ArrayList;
import java.util.List;

public class DatabaseHelper extends SQLiteOpenHelper {
    private static final String DB_NAME = "quizmaster.db";
    private static final int DB_VERSION = 4; // Incremented version to ensure fresh tables

    public DatabaseHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    public static class Question {
        public String question;
        public String[] options;
        public int correctIndex;
        public Question(String q, String[] opts, int ans) {
            this.question = q; this.options = opts; this.correctIndex = ans;
        }
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        // 1. User Table
        db.execSQL("CREATE TABLE users (id INTEGER PRIMARY KEY AUTOINCREMENT, username TEXT UNIQUE, email TEXT UNIQUE, password TEXT)");

        // 2. Question Table
        db.execSQL("CREATE TABLE questions (id INTEGER PRIMARY KEY AUTOINCREMENT, question TEXT, option1 TEXT, option2 TEXT, option3 TEXT, option4 TEXT, answer INTEGER, category TEXT)");

        // 3. Score Table
        db.execSQL("CREATE TABLE scores (id INTEGER PRIMARY KEY AUTOINCREMENT, user_id INTEGER, score INTEGER, date TEXT, category TEXT, FOREIGN KEY(user_id) REFERENCES users(id))");

        seedDefaultQuestions(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS questions");
        db.execSQL("DROP TABLE IF EXISTS scores");
        db.execSQL("DROP TABLE IF EXISTS users");
        onCreate(db);
    }

    // --- AUTHENTICATION METHODS (Fixes your LoginActivity Error) ---
    public boolean registerUser(String user, String email, String pass) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("username", user);
        values.put("email", email);
        values.put("password", pass);
        return db.insert("users", null, values) != -1;
    }

    public Cursor checkLogin(String identifier, String pass) {
        SQLiteDatabase db = this.getReadableDatabase();
        // Allows login with Username OR Email
        return db.rawQuery("SELECT * FROM users WHERE (username=? OR email=?) AND password=?",
                new String[]{identifier, identifier, pass});
    }

    public Cursor getUserProfile(int userId) {
        SQLiteDatabase db = this.getReadableDatabase();
        return db.rawQuery("SELECT * FROM users WHERE id=?", new String[]{String.valueOf(userId)});
    }

    // --- QUESTION MANAGEMENT ---
    public void clearQuestionsByCategory(String category) {
        SQLiteDatabase db = this.getWritableDatabase();
        db.delete("questions", "category=?", new String[]{category});
    }

    public void insertQuestion(String q, String o1, String o2, String o3, String o4, int ans, String cat) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put("question", q); v.put("option1", o1); v.put("option2", o2);
        v.put("option3", o3); v.put("option4", o4); v.put("answer", ans);
        v.put("category", cat);
        db.insert("questions", null, v);
    }

    public List<Question> getQuestionsByCategory(String category) {
        List<Question> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        // Randomization logic for variety
        Cursor c = db.rawQuery("SELECT * FROM questions WHERE category=? ORDER BY RANDOM() LIMIT 7", new String[]{category});
        if (c.moveToFirst()) {
            do {
                String q = c.getString(1);
                String[] opts = {c.getString(2), c.getString(3), c.getString(4), c.getString(5)};
                int ans = c.getInt(6);
                list.add(new Question(q, opts, ans));
            } while (c.moveToNext());
        }
        c.close();
        return list;
    }

    public int getQuestionCountByCategory(String category) {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT COUNT(*) FROM questions WHERE category=?", new String[]{category});
        int count = 0;
        if (cursor.moveToFirst()) count = cursor.getInt(0);
        cursor.close();
        return count;
    }

    // --- LEADERBOARD & SCORES ---
    public void insertScore(int userId, int score, String date, String category) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("user_id", userId);
        values.put("score", score);
        values.put("date", date);
        values.put("category", category);
        db.insert("scores", null, values);
    }

    public Cursor getLeaderboardByCategory(String category) {
        SQLiteDatabase db = this.getReadableDatabase();
        return db.rawQuery("SELECT s.id AS _id, u.username, s.score, s.date FROM scores s JOIN users u ON s.user_id = u.id WHERE s.category = ? ORDER BY s.score DESC LIMIT 10", new String[]{category});
    }

    private void seedDefaultQuestions(SQLiteDatabase db) {
        // Minimum 1 question to prevent empty DB crashes on first run
        db.execSQL("INSERT INTO questions (question, option1, option2, option3, option4, answer, category) VALUES ('Capital of India?','Delhi','Mumbai','Chennai','Kolkata',0,'general')");
    }
}