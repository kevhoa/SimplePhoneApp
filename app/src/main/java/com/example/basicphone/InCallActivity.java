package com.example.basicphone;

import android.app.KeyguardManager;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.telecom.Call;
import android.telecom.CallAudioState;
import android.telecom.VideoProfile;
import android.view.View;
import android.view.WindowManager;

import androidx.appcompat.app.AppCompatActivity;

import com.example.basicphone.databinding.ActivityInCallBinding;

import java.util.Locale;

/**
 * The call screen: Answer/Decline while ringing, then Mute / Speaker / Hold / End.
 * Shows over the lock screen and wakes the display.
 */
public class InCallActivity extends AppCompatActivity implements CallManager.Listener {

    static final String EXTRA_ANSWER = "answer";

    private ActivityInCallBinding binding;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean hadCall = false;
    private boolean finishScheduled = false;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            Call call = CallManager.primary();
            if (binding != null && call != null && call.getState() == Call.STATE_ACTIVE) {
                binding.status.setText(formatElapsed(call));
                handler.postDelayed(this, 1000);
            }
        }
    };

    @SuppressWarnings("deprecation")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setShowWhenLocked(true);
        setTurnScreenOn(true);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        // Swipe-only lock screens are dismissed; PIN/pattern locks stay, the call screen still shows over them.
        KeyguardManager keyguard = getSystemService(KeyguardManager.class);
        if (keyguard != null && keyguard.isKeyguardLocked() && !keyguard.isKeyguardSecure()) {
            keyguard.requestDismissKeyguard(this, null);
        }

        binding = ActivityInCallBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.answerButton.setOnClickListener(v -> {
            Call call = CallManager.primary();
            if (call != null) call.answer(VideoProfile.STATE_AUDIO_ONLY);
        });
        binding.declineButton.setOnClickListener(v -> {
            Call call = CallManager.primary();
            if (call != null) call.reject(false, null);
        });
        binding.endButton.setOnClickListener(v -> {
            Call call = CallManager.primary();
            if (call != null) call.disconnect();
        });

        binding.muteButton.setOnClickListener(v -> {
            CallService service = CallManager.getService();
            if (service == null) return;
            CallAudioState audio = service.getCallAudioState();
            if (audio != null) service.setMuted(!audio.isMuted());
        });
        binding.speakerButton.setOnClickListener(v -> {
            CallService service = CallManager.getService();
            if (service == null) return;
            CallAudioState audio = service.getCallAudioState();
            boolean onSpeaker = audio != null && audio.getRoute() == CallAudioState.ROUTE_SPEAKER;
            service.setAudioRoute(onSpeaker
                    ? CallAudioState.ROUTE_WIRED_OR_EARPIECE
                    : CallAudioState.ROUTE_SPEAKER);
        });
        binding.holdButton.setOnClickListener(v -> {
            Call call = CallManager.primary();
            if (call == null) return;
            if (call.getState() == Call.STATE_HOLDING) call.unhold(); else call.hold();
        });

        if (savedInstanceState == null) handleIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    /** The notification's "Answer" button opens this screen with EXTRA_ANSWER set. */
    private void handleIntent(Intent intent) {
        if (intent != null && intent.getBooleanExtra(EXTRA_ANSWER, false)) {
            intent.removeExtra(EXTRA_ANSWER);
            Call call = CallManager.primary();
            if (call != null && call.getState() == Call.STATE_RINGING) {
                call.answer(VideoProfile.STATE_AUDIO_ONLY);
            }
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        CallManager.addListener(this);
        render();
    }

    @Override
    protected void onStop() {
        super.onStop();
        CallManager.removeListener(this);
        handler.removeCallbacksAndMessages(null);
        finishScheduled = false;
    }

    @Override
    public void onCallsChanged() {
        render();
    }

    @SuppressWarnings("deprecation")
    private void render() {
        Call call = CallManager.primary();
        if (call == null) {
            showEnded();
            return;
        }
        hadCall = true;

        int state = call.getState();
        boolean ringing = state == Call.STATE_RINGING;
        boolean ended = state == Call.STATE_DISCONNECTED || state == Call.STATE_DISCONNECTING;

        String name = CallManager.displayName(this, call);
        binding.name.setText(name);
        binding.avatar.setText(initialOf(name));

        binding.incomingGroup.setVisibility(ringing ? View.VISIBLE : View.GONE);
        binding.controlsGroup.setVisibility(!ringing && !ended ? View.VISIBLE : View.GONE);
        binding.endButton.setVisibility(!ringing && !ended ? View.VISIBLE : View.GONE);

        handler.removeCallbacks(ticker);
        switch (state) {
            case Call.STATE_RINGING:
                binding.status.setText(R.string.incoming_call);
                break;
            case Call.STATE_ACTIVE:
                ticker.run();
                break;
            case Call.STATE_HOLDING:
                binding.status.setText(R.string.on_hold);
                break;
            case Call.STATE_DISCONNECTED:
            case Call.STATE_DISCONNECTING:
                binding.status.setText(R.string.call_ended);
                break;
            default:
                binding.status.setText(R.string.calling);
                break;
        }

        binding.holdButton.setChecked(state == Call.STATE_HOLDING);
        binding.holdButton.setEnabled(state == Call.STATE_HOLDING
                || call.getDetails().can(Call.Details.CAPABILITY_HOLD));

        CallService service = CallManager.getService();
        if (service != null) {
            CallAudioState audio = service.getCallAudioState();
            if (audio != null) {
                binding.muteButton.setChecked(audio.isMuted());
                binding.speakerButton.setChecked(audio.getRoute() == CallAudioState.ROUTE_SPEAKER);
            }
        }
    }

    private void showEnded() {
        if (!hadCall) {          // opened with no call (e.g. an old notification): nothing to show
            finish();
            return;
        }
        binding.status.setText(R.string.call_ended);
        binding.incomingGroup.setVisibility(View.GONE);
        binding.controlsGroup.setVisibility(View.GONE);
        binding.endButton.setVisibility(View.GONE);
        if (!finishScheduled) {
            finishScheduled = true;
            handler.postDelayed(this::finish, 800);
        }
    }

    private static String initialOf(String name) {
        if (name == null || name.isEmpty()) return "#";
        int cp = name.codePointAt(0);
        return Character.isLetter(cp)
                ? new String(Character.toChars(cp)).toUpperCase(Locale.getDefault())
                : "#";
    }

    private static String formatElapsed(Call call) {
        long connected = call.getDetails().getConnectTimeMillis();
        long seconds = connected > 0 ? Math.max(0, (System.currentTimeMillis() - connected) / 1000) : 0;
        long h = seconds / 3600;
        long m = (seconds % 3600) / 60;
        long s = seconds % 60;
        return h > 0
                ? String.format(Locale.getDefault(), "%d:%02d:%02d", h, m, s)
                : String.format(Locale.getDefault(), "%d:%02d", m, s);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        binding = null;
    }
}
