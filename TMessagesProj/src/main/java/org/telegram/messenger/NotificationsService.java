/*
 * This is the source code of Telegram for Android v. 1.3.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.messenger;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

import org.telegram.mygram.ApiKeys;
import org.telegram.ui.LaunchActivity;

public class NotificationsService extends Service {

    private static final int NOTIFICATION_ID = 7000;
    private static final String CHANNEL_ID = "mygram_background_connection";

    @Override
    public void onCreate() {
        super.onCreate();
        startInForeground();
        if (!ApiKeys.isConfigured()) {
            stopSelf();
            return;
        }
        ApplicationLoader.postInitApplication();
    }

    /**
     * MyGram: without Firebase nothing wakes the app up, and since Android 8 a plain background service is
     * stopped in about a minute. A foreground service keeps the process and its connection alive.
     */
    private void startInForeground() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        try {
            final NotificationChannel channel = new NotificationChannel(CHANNEL_ID, LocaleController.getString(R.string.NotificationsServiceConnection), NotificationManager.IMPORTANCE_MIN);
            channel.setShowBadge(false);
            getSystemService(NotificationManager.class).createNotificationChannel(channel);

            final Intent intent = new Intent(this, LaunchActivity.class);
            intent.setAction(Intent.ACTION_MAIN);
            final Notification notification = new Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.notification)
                .setContentTitle(LocaleController.getString(R.string.AppName))
                .setContentText(LocaleController.getString(R.string.MyGramServiceNotification))
                .setContentIntent(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
                .setShowWhen(false)
                .setOngoing(true)
                .build();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            } else {
                startForeground(NOTIFICATION_ID, notification);
            }
        } catch (Throwable e) {
            FileLog.e(e);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return ApiKeys.isConfigured() ? START_STICKY : START_NOT_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    public void onDestroy() {
        super.onDestroy();
        if (!ApiKeys.isConfigured()) {
            return;
        }
        SharedPreferences preferences = MessagesController.getGlobalNotificationsSettings();
        if (preferences.getBoolean("pushService", true)) {
            Intent intent = new Intent("org.telegram.start");
            intent.setPackage(getPackageName());
            sendBroadcast(intent);
        }
    }
}
