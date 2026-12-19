package com.client.mystore.utils;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

import com.client.mystore.database.DatabaseHelper;
import com.client.mystore.models.CreditRecord;

import java.util.Calendar;
import java.util.List;

/**
 * Helper for scheduling and cancelling local alarms for Credit due date reminders.
 */
public class CreditReminderHelper {

    private static final String TAG = "CreditReminderHelper";
    public static final String ACTION_CREDIT_REMINDER = "com.client.mystore.ACTION_CREDIT_REMINDER";
    public static final String EXTRA_CREDIT_ID = "extra_credit_id";
    public static final String EXTRA_PERSON_NAME = "extra_person_name";
    public static final String EXTRA_AMOUNT = "extra_amount";
    public static final String EXTRA_CURRENCY = "extra_currency";

    public static void scheduleReminder(Context context, CreditRecord credit) {
        if (credit == null || !credit.hasDueDate() || credit.isPaid() || credit.getDueDateMillis() <= 0) {
            if (credit != null) {
                cancelReminder(context, credit.getId());
            }
            return;
        }

        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) return;

        Intent intent = new Intent(context, CreditReminderReceiver.class);
        intent.setAction(ACTION_CREDIT_REMINDER);
        intent.putExtra(EXTRA_CREDIT_ID, credit.getId());
        intent.putExtra(EXTRA_PERSON_NAME, credit.getPersonName());
        intent.putExtra(EXTRA_AMOUNT, credit.getAmount());
        intent.putExtra(EXTRA_CURRENCY, credit.getCurrency());

        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context, (int) credit.getId(), intent, flags
        );

        // Schedule for 9:00 AM on the due date
        Calendar dueCalendar = Calendar.getInstance();
        dueCalendar.setTimeInMillis(credit.getDueDateMillis());
        dueCalendar.set(Calendar.HOUR_OF_DAY, 9);
        dueCalendar.set(Calendar.MINUTE, 0);
        dueCalendar.set(Calendar.SECOND, 0);
        dueCalendar.set(Calendar.MILLISECOND, 0);

        long triggerTime = dueCalendar.getTimeInMillis();
        long now = System.currentTimeMillis();

        // If today is due date and 9:00 AM passed today, trigger in 1 minute
        if (credit.isDueToday() && triggerTime <= now) {
            triggerTime = now + 60_000L;
        } else if (triggerTime < now) {
            // Overdue in the past, no future alarm to set
            return;
        }

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent);
            } else {
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent);
            }
            Log.d(TAG, "Scheduled reminder for credit " + credit.getId() + " at " + triggerTime);
        } catch (Exception e) {
            Log.e(TAG, "Failed to schedule alarm: " + e.getMessage());
        }
    }

    public static void cancelReminder(Context context, long creditId) {
        try {
            AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            if (alarmManager == null) return;

            Intent intent = new Intent(context, CreditReminderReceiver.class);
            intent.setAction(ACTION_CREDIT_REMINDER);

            int flags = PendingIntent.FLAG_NO_CREATE;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                flags |= PendingIntent.FLAG_IMMUTABLE;
            }
            PendingIntent pendingIntent = PendingIntent.getBroadcast(
                    context, (int) creditId, intent, flags
            );

            if (pendingIntent != null) {
                alarmManager.cancel(pendingIntent);
                pendingIntent.cancel();
                Log.d(TAG, "Cancelled reminder for credit " + creditId);
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to cancel alarm: " + e.getMessage());
        }
    }

    public static void rescheduleAllReminders(Context context) {
        DatabaseHelper db = DatabaseHelper.getInstance(context);
        List<CreditRecord> dueCredits = db.getPendingDueReminders();
        for (CreditRecord record : dueCredits) {
            scheduleReminder(context, record);
        }
        Log.d(TAG, "Rescheduled " + dueCredits.size() + " credit reminders");
    }
}
