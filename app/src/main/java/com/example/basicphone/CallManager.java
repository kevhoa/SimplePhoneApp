package com.example.basicphone;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.ContactsContract;
import android.telecom.Call;
import android.telephony.PhoneNumberUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Process-wide holder for the calls Android has handed us (via {@link CallService}).
 * The in-call screen and the notification both read from here. Everything runs on the main thread.
 */
final class CallManager {

    interface Listener {
        void onCallsChanged();
    }

    private static final List<Call> calls = new ArrayList<>();
    private static final List<Listener> listeners = new ArrayList<>();
    private static CallService service;

    private static final Map<String, String> nameCache = new HashMap<>();
    private static final Set<String> lookupsInFlight = new HashSet<>();
    private static final ExecutorService executor = Executors.newSingleThreadExecutor();
    private static final Handler main = new Handler(Looper.getMainLooper());

    private static final Call.Callback callback = new Call.Callback() {
        @Override
        public void onStateChanged(Call call, int state) {
            notifyChanged();
        }

        @Override
        public void onDetailsChanged(Call call, Call.Details details) {
            notifyChanged();
        }
    };

    private CallManager() { }

    static void setService(CallService s) {
        service = s;
    }

    static CallService getService() {
        return service;
    }

    static void add(Call call) {
        calls.add(call);
        call.registerCallback(callback);
        notifyChanged();
    }

    static void remove(Call call) {
        calls.remove(call);
        call.unregisterCallback(callback);
        notifyChanged();
    }

    /** True if this call is one we are tracking (i.e. not one we turned away). */
    static boolean contains(Call call) {
        return calls.contains(call);
    }

    /** True if there is already a call that has not ended yet. */
    static boolean hasLiveCall() {
        for (Call c : calls) {
            int state = c.getState();
            if (state != Call.STATE_DISCONNECTED && state != Call.STATE_DISCONNECTING) return true;
        }
        return false;
    }

    /** The call to show: a ringing one first, otherwise the oldest. Null when there are no calls. */
    static Call primary() {
        for (Call c : calls) {
            if (c.getState() == Call.STATE_RINGING) return c;
        }
        return calls.isEmpty() ? null : calls.get(0);
    }

    static void addListener(Listener l) {
        if (!listeners.contains(l)) listeners.add(l);
    }

    static void removeListener(Listener l) {
        listeners.remove(l);
    }

    static void notifyChanged() {
        for (Listener l : new ArrayList<>(listeners)) l.onCallsChanged();
    }

    static String numberOf(Call call) {
        Uri handle = call.getDetails().getHandle();
        return handle == null ? "" : handle.getSchemeSpecificPart();
    }

    /** Contact name if known, otherwise the formatted number. Looks names up in the background. */
    static String displayName(Context context, Call call) {
        String number = numberOf(call);
        if (number.isEmpty()) {
            CharSequence name = call.getDetails().getCallerDisplayName();
            return name != null && name.length() > 0
                    ? name.toString()
                    : context.getString(R.string.unknown_number);
        }
        String cached = nameCache.get(number);
        if (cached != null && !cached.isEmpty()) return cached;
        if (cached == null) lookUpName(context.getApplicationContext(), number);
        return pretty(number);
    }

    private static String pretty(String number) {
        String formatted = PhoneNumberUtils.formatNumber(number, Locale.getDefault().getCountry());
        return formatted != null ? formatted : number;
    }

    private static void lookUpName(Context appContext, String number) {
        if (lookupsInFlight.contains(number)) return;

        if (appContext.checkSelfPermission(Manifest.permission.READ_CONTACTS)
                != PackageManager.PERMISSION_GRANTED) {
            nameCache.put(number, "");
            return;
        }

        lookupsInFlight.add(number);
        executor.execute(() -> {
            String found = "";
            Uri uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                    Uri.encode(number));
            try (Cursor c = appContext.getContentResolver().query(uri,
                    new String[]{ContactsContract.PhoneLookup.DISPLAY_NAME}, null, null, null)) {
                if (c != null && c.moveToFirst() && c.getString(0) != null) found = c.getString(0);
            } catch (RuntimeException ignored) {
                // leave the number as the display name
            }
            final String result = found;
            main.post(() -> {
                lookupsInFlight.remove(number);
                nameCache.put(number, result);
                notifyChanged();
            });
        });
    }
}
