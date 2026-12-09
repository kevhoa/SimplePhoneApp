package com.example.basicphone;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.telecom.Call;

/** Handles the Decline / Hang up buttons on the call notification. */
public class CallActionReceiver extends BroadcastReceiver {

    static final String ACTION_DECLINE = "com.example.basicphone.DECLINE";
    static final String ACTION_HANGUP = "com.example.basicphone.HANGUP";

    @Override
    public void onReceive(Context context, Intent intent) {
        Call call = CallManager.primary();
        if (call == null) return;

        if (ACTION_DECLINE.equals(intent.getAction()) && call.getState() == Call.STATE_RINGING) {
            call.reject(false, null);
        } else {
            call.disconnect();
        }
    }
}
