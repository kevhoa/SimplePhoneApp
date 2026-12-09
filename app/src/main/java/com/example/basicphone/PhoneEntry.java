package com.example.basicphone;

/** One row in the Contacts or Recents list. */
final class PhoneEntry {
    final String title;       // contact name, or the number when there is no name
    final String subtitle;    // number / call type + date
    final String number;      // what gets dialed (may be empty for private numbers)
    final String numberDigits; // digits only, used for searching

    PhoneEntry(String title, String subtitle, String number) {
        this.title = title;
        this.subtitle = subtitle;
        this.number = number == null ? "" : number;
        this.numberDigits = this.number.replaceAll("\\D", "");
    }
}
