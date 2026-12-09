package com.example.basicphone;

import android.Manifest;
import android.content.Context;
import android.database.Cursor;
import android.provider.ContactsContract.CommonDataKinds.Phone;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Lists every contact phone number, A–Z, with search. Tap a row to call. */
public class ContactsFragment extends BaseListFragment {

    @Override
    protected String permission() {
        return Manifest.permission.READ_CONTACTS;
    }

    @Override
    protected int emptyTextRes() {
        return R.string.contacts_empty;
    }

    @Override
    protected int permissionTextRes() {
        return R.string.contacts_permission;
    }

    @Override
    protected boolean hasSearch() {
        return true;
    }

    @Override
    protected List<PhoneEntry> loadEntries(Context context) {
        List<PhoneEntry> entries = new ArrayList<>();
        Set<String> seen = new HashSet<>();

        String[] projection = {Phone.DISPLAY_NAME, Phone.NUMBER, Phone.TYPE, Phone.LABEL};
        try (Cursor c = context.getContentResolver().query(
                Phone.CONTENT_URI, projection, null, null,
                Phone.DISPLAY_NAME + " COLLATE LOCALIZED ASC")) {
            if (c == null) return entries;

            int nameCol = c.getColumnIndexOrThrow(Phone.DISPLAY_NAME);
            int numberCol = c.getColumnIndexOrThrow(Phone.NUMBER);
            int typeCol = c.getColumnIndexOrThrow(Phone.TYPE);
            int labelCol = c.getColumnIndexOrThrow(Phone.LABEL);

            while (c.moveToNext()) {
                String name = c.getString(nameCol);
                String number = c.getString(numberCol);
                if (number == null || number.trim().isEmpty()) continue;
                if (name == null || name.trim().isEmpty()) name = number;

                // Skip exact duplicates (the same contact synced from several accounts).
                if (!seen.add(name + "|" + number.replaceAll("\\D", ""))) continue;

                CharSequence type = Phone.getTypeLabel(context.getResources(),
                        c.getInt(typeCol), c.getString(labelCol));
                entries.add(new PhoneEntry(name, type + " · " + number, number));
            }
        }
        return entries;
    }
}
