# BasicPhone

A minimal Android phone app (Java, view binding, Material 3).

* **Home screen** - one big call button per entry in
  `app/src/main/java/com/example/basicphone/PhoneConfig.java` (add a line, get a button). Set `BUTTONS_FILL_SCREEN` to share the screen equally or to use a fixed
  height with scrolling.
  A small **Dialer** button opens the number pad.
* **Contacts** - A-Z list with search; tap to call. Hidden by default; set
  `SHOW_CONTACTS_BUTTON = true` in `PhoneConfig.java` to add its button as the last big button.
* **No call history** screen.
* **Call screen** - Answer / Decline when ringing; Mute, Speaker, Hold and End during a call.
  A second incoming call during a call is declined automatically (voicemail).

## Run it
1. Android Studio > **File > Open** > select this folder, let Gradle sync.
2. Run on a phone. minSdk 28 / Android 9+.
3. Allow the permissions when asked (Phone, Contacts, Notifications).

## Receiving calls
Android only sends calls to the **default phone app**: tap **Set default** on the banner,
then **Allow** on the next banner ("Display over other apps").
To undo: Settings > Apps > Default apps > Phone app.

Package: `com.example.basicphone`
