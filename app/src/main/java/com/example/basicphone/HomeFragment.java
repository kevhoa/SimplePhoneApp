package com.example.basicphone;

import android.content.Intent;
import android.graphics.Color;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.basicphone.databinding.FragmentHomeBinding;
import com.google.android.material.button.MaterialButton;

/**
 * Main screen. One big green button is created for every entry in
 * {@link PhoneConfig#QUICK_DIAL}, then (optionally) a Contacts button as the last big one,
 * and a small Dialer button at the very bottom.
 */
public class HomeFragment extends Fragment {

    private static final float CALL_TEXT_SP = 30f;

    private FragmentHomeBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentHomeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        MainActivity activity = (MainActivity) requireActivity();

        binding.quickContainer.removeAllViews();

        for (PhoneConfig.QuickDial entry : PhoneConfig.QUICK_DIAL) {
            if (entry.number == null || entry.number.isEmpty()) continue;
            addBigButton(entry.label, R.drawable.ic_call, CALL_TEXT_SP,
                    PhoneConfig.BUTTONS_FILL_SCREEN ? 0 : PhoneConfig.BUTTON_HEIGHT_DP,
                    v -> activity.placeCall(entry.number));
        }

        if (PhoneConfig.SHOW_CONTACTS_BUTTON) {
            addBigButton(getString(R.string.tab_contacts), R.drawable.ic_person,
                    PhoneConfig.CONTACTS_TEXT_SP, PhoneConfig.CONTACTS_BUTTON_HEIGHT_DP,
                    v -> activity.openContacts());
        }

        binding.dialerButton.setOnClickListener(v -> activity.openDialer(null));

        // "Retour" on the main screen: leave the app and show the phone's launcher.
        binding.retourButton.setOnClickListener(v -> startActivity(
                new Intent(Intent.ACTION_MAIN)
                        .addCategory(Intent.CATEGORY_HOME)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)));
    }

    /** @param heightDp fixed height in dp, or 0 to share the free space equally with the other big buttons */
    private void addBigButton(String label, @DrawableRes int icon, float textSizeSp, int heightDp,
                              View.OnClickListener onClick) {
        MaterialButton button = new MaterialButton(requireContext());
        button.setText(label);
        button.setAllCaps(false);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp);
        button.setTextColor(Color.WHITE);
        button.setBackgroundTintList(ColorStateList.valueOf(
                ContextCompat.getColor(requireContext(), R.color.call_green)));
        button.setCornerRadius(dp(24));
        button.setIconResource(icon);
        button.setIconTint(ColorStateList.valueOf(Color.WHITE));
        button.setIconSize(dp(textSizeSp > 25 ? 36 : 28));
        button.setIconPadding(dp(16));
        button.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
        button.setOnClickListener(onClick);

        LinearLayout.LayoutParams params;
        if (heightDp > 0) {
            button.setMinimumHeight(dp(heightDp));
            params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(heightDp));
        } else {
            button.setMinimumHeight(dp(56));
            params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        }
        params.bottomMargin = dp(12);
        binding.quickContainer.addView(button, params);
    }

    private int dp(float value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                getResources().getDisplayMetrics()));
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
