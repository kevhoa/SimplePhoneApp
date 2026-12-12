package com.example.basicphone;

import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.telecom.Call;
import android.telecom.CallAudioState;
import android.telecom.InCallService;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;

import androidx.core.app.NotificationCompat;

/**
 * Android starts this service when the app is the default phone app and a call
 * appears (incoming or outgoing). It feeds calls into {@link CallManager}, brings the
 * call screen to the front, and keeps the call notification up to date.
 *
 * Ringing while the phone is in use:  the call screen is launched straight on top of the
 * current app, and the notification is posted silently (no heads-up banner).
 * Ringing while locked / screen off:  the notification carries a full-screen intent.
 */
public class CallService extends InCallService implements CallManager.Listener {

    private static final String CHANNEL_INCOMING = "incoming_calls";            // loud: full-screen on lock screen
    private static final String CHANNEL_INCOMING_QUIET = "incoming_calls_quiet"; // no pop-up banner
    private static final String CHANNEL_ONGOING = "ongoing_calls";
    private static final int NOTIFICATION_ID = 1;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private NotificationManager notificationManager;
    private String lastNotificationKey = "";

    @Override
    public void onCreate() {
        super.onCreate();
        notificationManager = getSystemService(NotificationManager.class);
        createChannels();
        CallManager.setService(this);
        CallManager.addListener(this);
    }

    @Override
    public void onDestroy() {
        CallManager.removeListener(this);
        CallManager.setService(null);
        notificationManager.cancel(NOTIFICATION_ID);
        super.onDestroy();
    }

    @Override
    public void onCallAdded(Call call) {
        super.onCallAdded(call);

        // Already on a call? Turn a second incoming call away: the caller goes to voicemail
        // (or hears a busy tone, depending on the carrier) and this app never shows it.
        if (call.getState() == Call.STATE_RINGING && CallManager.hasLiveCall()) {
            call.reject(false, null);
            return;
        }

        CallManager.add(call); // also posts the notification

        boolean ringing = call.getState() == Call.STATE_RINGING;
        if (!ringing || showDirectly()) {
            // Outgoing call, or incoming call while the phone is in use: take over the screen now.
            launchCallScreen();
        }
        // Incoming call while locked: the notification's full-screen intent does it.
    }

    @Override
    public void onCallRemoved(Call call) {
        super.onCallRemoved(call);
        if (CallManager.contains(call)) CallManager.remove(call);
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onCallAudioStateChanged(CallAudioState audioState) {
        super.onCallAudioStateChanged(audioState);
        CallManager.notifyChanged(); // mute / speaker changed
    }

    // ---- showing the call screen over the current app ------------------------

    /** True when the phone is unlocked and in use AND we may draw over other apps. */
    private boolean showDirectly() {
        PowerManager power = getSystemService(PowerManager.class);
        KeyguardManager keyguard = getSystemService(KeyguardManager.class);
        boolean inUse = power != null && power.isInteractive()
                && keyguard != null && !keyguard.isKeyguardLocked();
        return inUse && Settings.canDrawOverlays(this);
    }

    /**
     * Android blocks apps from opening screens out of the blue, unless the app currently has a
     * window on screen. So we briefly add an invisible 1-pixel "overlay" window (allowed by the
     * "Display over other apps" permission), then start the call screen from it.
     */
    private void launchCallScreen() {
        final Intent intent = new Intent(this, InCallActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

        if (!Settings.canDrawOverlays(this)) {
            tryStart(intent);
            return;
        }

        final WindowManager windowManager = getSystemService(WindowManager.class);
        final View dot = new View(this);
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                1, 1,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;

        try {
            windowManager.addView(dot, params);
        } catch (RuntimeException e) {
            tryStart(intent);
            return;
        }

        handler.postDelayed(() -> tryStart(intent), 150);   // give the window a moment to appear
        handler.postDelayed(() -> {
            try {
                windowManager.removeView(dot);
            } catch (RuntimeException ignored) {
                // already gone
            }
        }, 2000);
    }

    private void tryStart(Intent intent) {
        try {
            startActivity(intent);
        } catch (RuntimeException ignored) {
            // The notification still lets the user open the screen.
        }
    }

    // ---- notification -------------------------------------------------------

    @Override
    public void onCallsChanged() {
        Call call = CallManager.primary();
        if (call == null || call.getState() == Call.STATE_DISCONNECTED
                || call.getState() == Call.STATE_DISCONNECTING) {
            notificationManager.cancel(NOTIFICATION_ID);
            lastNotificationKey = "";
            return;
        }

        String name = CallManager.displayName(this, call);
        int state = call.getState();
        boolean quiet = state == Call.STATE_RINGING && showDirectly();
        String key = state + "|" + name + "|" + quiet;
        if (key.equals(lastNotificationKey)) return; // nothing visible changed
        lastNotificationKey = key;

        notificationManager.notify(NOTIFICATION_ID,
                state == Call.STATE_RINGING
                        ? incomingNotification(name, quiet)
                        : ongoingNotification(name, call));
    }

    private Notification incomingNotification(String name, boolean quiet) {
        PendingIntent open = openCallScreen(false, 1);
        NotificationCompat.Builder b = new NotificationCompat.Builder(this,
                quiet ? CHANNEL_INCOMING_QUIET : CHANNEL_INCOMING)
                .setSmallIcon(R.drawable.ic_call)
                .setContentTitle(name)
                .setContentText(getString(R.string.incoming_call))
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(open)
                .addAction(0, getString(R.string.decline),
                        action(CallActionReceiver.ACTION_DECLINE, 2))
                .addAction(0, getString(R.string.answer), openCallScreen(true, 3));

        if (quiet) {
            b.setPriority(NotificationCompat.PRIORITY_LOW);
        } else {
            b.setPriority(NotificationCompat.PRIORITY_HIGH).setFullScreenIntent(open, true);
        }
        return b.build();
    }

    private Notification ongoingNotification(String name, Call call) {
        NotificationCompat.Builder b = new NotificationCompat.Builder(this, CHANNEL_ONGOING)
                .setSmallIcon(R.drawable.ic_call)
                .setContentTitle(name)
                .setContentText(getString(R.string.ongoing_call))
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(openCallScreen(false, 1))
                .addAction(0, getString(R.string.hang_up),
                        action(CallActionReceiver.ACTION_HANGUP, 4));

        long connected = call.getDetails().getConnectTimeMillis();
        if (call.getState() == Call.STATE_ACTIVE && connected > 0) {
            b.setUsesChronometer(true).setWhen(connected).setShowWhen(true);
        }
        return b.build();
    }

    private PendingIntent openCallScreen(boolean answer, int requestCode) {
        Intent intent = new Intent(this, InCallActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(InCallActivity.EXTRA_ANSWER, answer);
        return PendingIntent.getActivity(this, requestCode, intent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private PendingIntent action(String action, int requestCode) {
        Intent intent = new Intent(this, CallActionReceiver.class).setAction(action);
        return PendingIntent.getBroadcast(this, requestCode, intent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private void createChannels() {
        NotificationChannel incoming = new NotificationChannel(CHANNEL_INCOMING,
                getString(R.string.channel_incoming), NotificationManager.IMPORTANCE_HIGH);
        incoming.setSound(null, null);   // Android itself plays the ringtone
        incoming.enableVibration(false);

        NotificationChannel quiet = new NotificationChannel(CHANNEL_INCOMING_QUIET,
                getString(R.string.channel_incoming_quiet), NotificationManager.IMPORTANCE_LOW);

        NotificationChannel ongoing = new NotificationChannel(CHANNEL_ONGOING,
                getString(R.string.channel_ongoing), NotificationManager.IMPORTANCE_LOW);

        notificationManager.createNotificationChannel(incoming);
        notificationManager.createNotificationChannel(quiet);
        notificationManager.createNotificationChannel(ongoing);
    }
}
