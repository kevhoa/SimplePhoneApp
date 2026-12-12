package com.example.basicphone;

import android.os.Bundle;
import android.telephony.PhoneNumberUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.basicphone.databinding.FragmentDialerBinding;

import java.util.Locale;

/** Number pad: tap digits, backspace (long-press clears), call button. Long-press 0 types "+". */
public class DialerFragment extends Fragment {

    private static final String STATE_NUMBER = "number";
    private static final String ARG_NUMBER = "number";

    private FragmentDialerBinding binding;
    private final StringBuilder number = new StringBuilder();

    /** @param prefill a number to show already typed in, or null for an empty dialer */
    public static DialerFragment newInstance(@Nullable String prefill) {
        DialerFragment fragment = new DialerFragment();
        if (prefill != null) {
            Bundle args = new Bundle();
            args.putString(ARG_NUMBER, prefill.replaceAll("[^0-9+*#]", ""));
            fragment.setArguments(args);
        }
        return fragment;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentDialerBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        if (savedInstanceState != null) {
            String saved = savedInstanceState.getString(STATE_NUMBER);
            if (saved != null) number.append(saved);
        } else if (getArguments() != null) {
            String prefill = getArguments().getString(ARG_NUMBER);
            if (prefill != null) number.append(prefill);
        }

        binding.backButton.setOnClickListener(v ->
                requireActivity().getOnBackPressedDispatcher().onBackPressed());

        for (int i = 0; i < binding.keypad.getChildCount(); i++) {
            binding.keypad.getChildAt(i).setOnClickListener(v -> append((String) v.getTag()));
        }

        binding.key0.setOnLongClickListener(v -> {
            append("+");
            return true;
        });

        binding.backspace.setOnClickListener(v -> {
            if (number.length() > 0) {
                number.deleteCharAt(number.length() - 1);
                render();
            }
        });
        binding.backspace.setOnLongClickListener(v -> {
            number.setLength(0);
            render();
            return true;
        });

        binding.callButton.setOnClickListener(v ->
                ((MainActivity) requireActivity()).placeCall(number.toString()));

        render();
    }

    private void append(String key) {
        number.append(key);
        render();
    }

    private void render() {
        String raw = number.toString();
        String formatted = PhoneNumberUtils.formatNumber(raw, Locale.getDefault().getCountry());
        binding.display.setText(formatted != null ? formatted : raw);
        binding.backspace.setVisibility(raw.isEmpty() ? View.INVISIBLE : View.VISIBLE);
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_NUMBER, number.toString());
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
