package com.example.basicphone;

import android.Manifest;
import android.content.Context;
import android.database.Cursor;
import android.provider.CallLog;
import android.telephony.PhoneNumberUtils;
import android.text.format.DateUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Latest 100 calls, newest first. Tap a row to call that number back. */
public class RecentsFragment extends BaseListFragment {

    private static final int MAX_ROWS = 100;

    @Override
    protected String permission() {
        return Manifest.permission.READ_CALL_LOG;
    }

    @Override
    protected int emptyTextRes() {
        return R.string.recents_empty;
    }

    @Override
    protected int permissionTextRes() {
        return R.string.recents_permission;
    }

    @Override
    protected List<PhoneEntry> loadEntries(Context context) {
        List<PhoneEntry> entries = new ArrayList<>();

        String[] projection = {
                CallLog.Calls.NUMBER, CallLog.Calls.CACHED_NAME,
                CallLog.Calls.TYPE, CallLog.Calls.DATE
        };
        try (Cursor c = context.getContentResolver().query(
                CallLog.Calls.CONTENT_URI, projection, null, null,
                CallLog.Calls.DATE + " DESC")) {
            if (c == null) return entries;

            int numberCol = c.getColumnIndexOrThrow(CallLog.Calls.NUMBER);
            int nameCol = c.getColumnIndexOrThrow(CallLog.Calls.CACHED_NAME);
            int typeCol = c.getColumnIndexOrThrow(CallLog.Calls.TYPE);
            int dateCol = c.getColumnIndexOrThrow(CallLog.Calls.DATE);

            while (c.moveToNext() && entries.size() < MAX_ROWS) {
                String number = c.getString(numberCol);
                String name = c.getString(nameCol);
                boolean hasNumber = number != null && !number.isEmpty();

                String formattedNumber = hasNumber
                        ? PhoneNumberUtils.formatNumber(number, Locale.getDefault().getCountry())
                        : null;
                if (formattedNumber == null && hasNumber) formattedNumber = number;

                String title;
                if (name != null && !name.isEmpty()) {
                    title = name;
                } else if (hasNumber) {
                    title = formattedNumber;
                } else {
                    title = context.getString(R.string.unknown_number);
                }

                String when = DateUtils.formatDateTime(context, c.getLong(dateCol),
                        DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_TIME
                                | DateUtils.FORMAT_ABBREV_ALL);
                String subtitle = context.getString(typeLabel(c.getInt(typeCol))) + " · " + when;

                entries.add(new PhoneEntry(title, subtitle, hasNumber ? number : ""));
            }
        }
        return entries;
    }

    private static int typeLabel(int type) {
        switch (type) {
            case CallLog.Calls.INCOMING_TYPE:
                return R.string.call_incoming;
            case CallLog.Calls.OUTGOING_TYPE:
                return R.string.call_outgoing;
            case CallLog.Calls.MISSED_TYPE:
                return R.string.call_missed;
            case CallLog.Calls.REJECTED_TYPE:
                return R.string.call_rejected;
            case CallLog.Calls.BLOCKED_TYPE:
                return R.string.call_blocked;
            case CallLog.Calls.VOICEMAIL_TYPE:
                return R.string.call_voicemail;
            default:
                return R.string.call_other;
        }
    }
}
