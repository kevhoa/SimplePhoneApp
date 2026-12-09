# BasicPhone

A minimal Android phone app (Java, view binding, Material 3).

* **Dialer** - number pad, backspace (long-press clears), long-press `0` for `+`, green call button
* **Recents** - last 100 calls from the call log; tap to call back
* **Contacts** - A-Z list with search; tap to call
* **Call screen** - Answer / Decline when ringing; Mute, Speaker, Hold and End during a call.
  Shows over the lock screen. Also appears as a notification with Answer / Decline.

## Run it
1. Android Studio > **File > Open** > select this folder, let Gradle sync.
2. Run on a phone (or an emulator with telephony). minSdk 28 / Android 9+.
3. Allow the permissions when asked (Phone, Contacts, Call log, Notifications).

## Receiving calls
Android only sends calls to the **default phone app**, so tap **Set default** on the
banner at the top of the app. To undo: Settings > Apps > Default apps > Phone app.

Then tap **Allow** on the next banner ("Display over other apps"). With that, an incoming
call opens the full-screen ringing screen right on top of whatever app you are using,
with no pop-up banner. Without it, Android shows a heads-up banner instead.

Test on an emulator: Extended controls (...) > Phone > "Call device".

Package: `com.example.basicphone`
