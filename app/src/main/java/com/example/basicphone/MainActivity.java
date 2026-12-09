package com.example.basicphone;

import android.Manifest;
import android.app.NotificationManager;
import android.app.role.RoleManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.telecom.TelecomManager;
import android.view.View;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.example.basicphone.databinding.ActivityMainBinding;

/**
 * Hosts the Dialer / Recents / Contacts tabs, asks to become the default phone app
 * (needed to receive calls), and owns the "place a call" logic for every screen.
 */
public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;
    private String pendingNumber;
    private boolean askedForNotifications = false;

    private final ActivityResultLauncher<String> callPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                String number = pendingNumber;
                pendingNumber = null;
                if (number == null) return;
                if (granted) {
                    startCall(number);
                } else {
                    // No direct-call permission: fall back to the system dialer with the number filled in.
                    openSystemDialer(number);
                }
            });

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> { });

    private final ActivityResultLauncher<Intent> defaultDialerLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                updateDefaultBanner();
                requestNotificationPermissionIfNeeded();
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            Fragment fragment;
            if (id == R.id.nav_dialer) {
                fragment = DialerFragment.newInstance(null);
            } else if (id == R.id.nav_recents) {
                fragment = new RecentsFragment();
            } else {
                fragment = new ContactsFragment();
            }
            show(fragment);
            return true;
        });

        binding.setDefault.setOnClickListener(v -> {
            if (!isDefaultDialer()) {
                requestDefaultDialer();
            } else if (!Settings.canDrawOverlays(this)) {
                requestOverlayPermission();
            } else {
                requestFullScreenIntentPermission();
            }
        });

        if (savedInstanceState == null) {
            showDialer(numberFrom(getIntent()));
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        String number = numberFrom(intent);
        if (number != null) showDialer(number);
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateDefaultBanner();
        if (isDefaultDialer()) requestNotificationPermissionIfNeeded();
    }

    // ---- navigation ---------------------------------------------------------

    private void show(Fragment fragment) {
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, fragment)
                .commit();
    }

    /** Opens the Dialer tab, optionally pre-filled (e.g. when the user taps a phone number elsewhere). */
    private void showDialer(String number) {
        binding.bottomNav.getMenu().findItem(R.id.nav_dialer).setChecked(true);
        show(DialerFragment.newInstance(number));
    }

    /** Extracts the number from a dial / tel: link intent, or null. */
    private static String numberFrom(Intent intent) {
        if (intent == null) return null;
        String action = intent.getAction();
        Uri data = intent.getData();
        boolean dialLink = Intent.ACTION_DIAL.equals(action) || Intent.ACTION_VIEW.equals(action);
        if (dialLink && data != null && "tel".equals(data.getScheme())) {
            return data.getSchemeSpecificPart();
        }
        return null;
    }

    // ---- default phone app --------------------------------------------------

    private boolean isDefaultDialer() {
        TelecomManager telecom = getSystemService(TelecomManager.class);
        return telecom != null && getPackageName().equals(telecom.getDefaultDialerPackage());
    }

    /** Shows one banner at a time: first "make me the default phone app", then "allow display over other apps". */
    private void updateDefaultBanner() {
        if (!isDefaultDialer()) {
            binding.bannerText.setText(R.string.default_banner_text);
            binding.setDefault.setText(R.string.set_default);
            binding.defaultBanner.setVisibility(View.VISIBLE);
        } else if (!Settings.canDrawOverlays(this)) {
            binding.bannerText.setText(R.string.overlay_banner_text);
            binding.setDefault.setText(R.string.allow);
            binding.defaultBanner.setVisibility(View.VISIBLE);
        } else if (!canUseFullScreenIntent()) {
            binding.bannerText.setText(R.string.fullscreen_banner_text);
            binding.setDefault.setText(R.string.allow);
            binding.defaultBanner.setVisibility(View.VISIBLE);
        } else {
            binding.defaultBanner.setVisibility(View.GONE);
        }
    }

    /** Android 14+ can revoke full-screen intents; without it the ringing screen won't show on the lock screen. */
    private boolean canUseFullScreenIntent() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return true;
        NotificationManager nm = getSystemService(NotificationManager.class);
        return nm == null || nm.canUseFullScreenIntent();
    }

    private void requestFullScreenIntentPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return;
        startActivity(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                Uri.fromParts("package", getPackageName(), null)));
    }

    /** Opens the "Display over other apps" settings page for this app. */
    private void requestOverlayPermission() {
        startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.fromParts("package", getPackageName(), null)));
    }

    private void requestDefaultDialer() {
        Intent intent;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            RoleManager roleManager = getSystemService(RoleManager.class);
            if (roleManager == null || !roleManager.isRoleAvailable(RoleManager.ROLE_DIALER)) {
                Toast.makeText(this, R.string.default_unavailable, Toast.LENGTH_LONG).show();
                return;
            }
            intent = roleManager.createRequestRoleIntent(RoleManager.ROLE_DIALER);
        } else {
            intent = new Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER)
                    .putExtra(TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME, getPackageName());
        }
        defaultDialerLauncher.launch(intent);
    }

    /** Android 13+ needs this for the incoming-call notification to show. Asked once per launch. */
    private void requestNotificationPermissionIfNeeded() {
        if (askedForNotifications || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return;
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            askedForNotifications = true;
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    // ---- placing calls ------------------------------------------------------

    /** Calls the number directly if permitted, otherwise asks for permission first. */
    public void placeCall(String number) {
        if (number == null || number.trim().isEmpty()) return;

        if (checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED) {
            startCall(number);
        } else {
            pendingNumber = number;
            callPermissionLauncher.launch(Manifest.permission.CALL_PHONE);
        }
    }

    private void startCall(String number) {
        try {
            startActivity(new Intent(Intent.ACTION_CALL, Uri.fromParts("tel", number, null)));
        } catch (SecurityException e) {
            openSystemDialer(number);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.call_failed, Toast.LENGTH_SHORT).show();
        }
    }

    private void openSystemDialer(String number) {
        try {
            startActivity(new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.call_failed, Toast.LENGTH_SHORT).show();
        }
    }
}
