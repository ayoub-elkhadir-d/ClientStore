package com.client.mystore.utils;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.client.mystore.AuthGateActivity;
import com.client.mystore.R;
import com.client.mystore.database.DatabaseHelper;
import com.client.mystore.models.CreditRecord;

/**
 * BroadcastReceiver for handling due date alarm triggers and device reboot rescheduling.
 */
public class CreditReminderReceiver extends BroadcastReceiver {

    private static final String TAG = "CreditReminderReceiver";
    public static final String CHANNEL_ID = "credit_reminders_channel";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;

        String action = intent.getAction();
        Log.d(TAG, "Received broadcast action: " + action);

        if (Intent.ACTION_BOOT_COMPLETED.equals(action) ||
                Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            // Reschedule all active reminders after reboot
            CreditReminderHelper.rescheduleAllReminders(context);
            return;
        }

        if (CreditReminderHelper.ACTION_CREDIT_REMINDER.equals(action)) {
            long creditId = intent.getLongExtra(CreditReminderHelper.EXTRA_CREDIT_ID, -1);
            if (creditId == -1) return;

            DatabaseHelper db = DatabaseHelper.getInstance(context);
            CreditRecord credit = db.getCreditById(creditId);

            // Only show notification if credit exists and is still unpaid
            if (credit != null && !credit.isPaid()) {
                showDueNotification(context, credit);
            }
        }
    }

    private void showDueNotification(Context context, CreditRecord credit) {
        createNotificationChannel(context);

        Intent openAppIntent = new Intent(context, AuthGateActivity.class);
        openAppIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        openAppIntent.putExtra("extra_nav_tab", "credit");

        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent pendingIntent = PendingIntent.getActivity(
                context, (int) credit.getId(), openAppIntent, flags
        );

        String person = (credit.getPersonName() != null && !credit.getPersonName().trim().isEmpty())
                ? credit.getPersonName().trim()
                : context.getString(R.string.credit_management_title);

        String amountStr = credit.getFormattedAmount();
        String contentText = context.getString(R.string.reminder_notification_body, person, amountStr);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notifications)
                .setContentTitle(context.getString(R.string.reminder_notification_title))
                .setContentText(contentText)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(contentText))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent);

        try {
            NotificationManagerCompat manager = NotificationManagerCompat.from(context);
            manager.notify("credit_reminder", (int) credit.getId(), builder.build());
            Log.d(TAG, "Notification displayed for credit " + credit.getId());
        } catch (SecurityException e) {
            Log.w(TAG, "Missing notification permission: " + e.getMessage());
        }
    }

    private void createNotificationChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager != null && manager.getNotificationChannel(CHANNEL_ID) == null) {
                NotificationChannel channel = new NotificationChannel(
                        CHANNEL_ID,
                        context.getString(R.string.reminders_channel_name),
                        NotificationManager.IMPORTANCE_HIGH
                );
                channel.setDescription(context.getString(R.string.reminders_channel_desc));
                channel.enableVibration(true);
                manager.createNotificationChannel(channel);
            }
        }
    }
}
