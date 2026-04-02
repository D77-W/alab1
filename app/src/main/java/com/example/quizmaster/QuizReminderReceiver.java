package com.example.quizmaster;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import androidx.core.app.NotificationCompat;

public class QuizReminderReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        String channelId = "quiz_reminder";

        // 1. Create Channel (Android 8.0+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    channelId,
                    "Quiz Master Daily Reminder",
                    NotificationManager.IMPORTANCE_HIGH // Set to High for Sound/Pop-up
            );
            channel.setDescription("Reminders for daily quiz sessions");
            nm.createNotificationChannel(channel);
        }

        // 2. Click Action: Open LoginActivity (which redirects to Main)
        Intent notifyIntent = new Intent(context, LoginActivity.class);
        notifyIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);

        PendingIntent pendingIntent = PendingIntent.getActivity(
                context,
                0,
                notifyIntent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
        );

        // 3. Build the Notification
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, channelId)
                .setSmallIcon(android.R.drawable.ic_dialog_info) // Make sure this icon exists
                .setContentTitle("Quiz Master 🏆")
                .setContentText("It's time! Challenge yourself with today's 7-question pack.")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL) // Sound and Vibration
                .setContentIntent(pendingIntent)
                .setAutoCancel(true);

        // 4. Fire!
        nm.notify(1001, builder.build());
    }
}