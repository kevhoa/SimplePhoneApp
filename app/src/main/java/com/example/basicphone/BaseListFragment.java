package com.example.basicphone;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.basicphone.databinding.FragmentListBinding;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Shared behaviour for the Contacts and Recents tabs: ask for a runtime permission,
 * load rows on a background thread, show them in a list, and call the number that is tapped.
 */
public abstract class BaseListFragment extends Fragment {

    private FragmentListBinding binding;
    private final EntryAdapter adapter =
            new EntryAdapter(entry -> ((MainActivity) requireActivity()).placeCall(entry.number));
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private boolean openSettingsNext = false;

    private final ActivityResultLauncher<String> permissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                // If the system won't show the dialog any more, send the user to Settings instead.
                openSettingsNext = !granted && !shouldShowRequestPermissionRationale(permission());
                refresh();
            });

    protected abstract String permission();

    /** Runs on a background thread. */
    protected abstract List<PhoneEntry> loadEntries(Context context);

    @StringRes
    protected abstract int emptyTextRes();

    @StringRes
    protected abstract int permissionTextRes();

    protected boolean hasSearch() {
        return false;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentListBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        View.OnClickListener goBack = v ->
                requireActivity().getOnBackPressedDispatcher().onBackPressed();
        binding.backButton.setOnClickListener(goBack);
        binding.retourButton.setOnClickListener(goBack);

        binding.list.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.list.setAdapter(adapter);

        binding.searchLayout.setVisibility(hasSearch() ? View.VISIBLE : View.GONE);
        binding.search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }

            @Override
            public void afterTextChanged(Editable s) {
                adapter.filter(s.toString());
                showEntries();
            }
        });

        binding.messageAction.setOnClickListener(v -> {
            if (openSettingsNext) {
                Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", requireContext().getPackageName(), null));
                startActivity(intent);
            } else {
                permissionLauncher.launch(permission());
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        refresh(); // also picks up a permission granted in Settings, and new calls in Recents
    }

    private void refresh() {
        if (binding == null) return;

        if (ContextCompat.checkSelfPermission(requireContext(), permission())
                != PackageManager.PERMISSION_GRANTED) {
            showPermissionNeeded();
            return;
        }

        final Context appContext = requireContext().getApplicationContext();
        executor.execute(() -> {
            List<PhoneEntry> entries;
            try {
                entries = loadEntries(appContext);
            } catch (RuntimeException e) {
                entries = new ArrayList<>();
            }
            final List<PhoneEntry> result = entries;
            mainHandler.post(() -> {
                if (binding == null) return;
                adapter.submit(result);
                showEntries();
            });
        });
    }

    private void showPermissionNeeded() {
        binding.list.setVisibility(View.GONE);
        binding.messageGroup.setVisibility(View.VISIBLE);
        binding.message.setText(permissionTextRes());
        binding.messageAction.setText(openSettingsNext ? R.string.open_settings : R.string.grant_permission);
        binding.messageAction.setVisibility(View.VISIBLE);
    }

    private void showEntries() {
        if (binding == null) return;
        boolean hasItems = adapter.getItemCount() > 0;
        binding.list.setVisibility(hasItems ? View.VISIBLE : View.GONE);
        binding.messageGroup.setVisibility(hasItems ? View.GONE : View.VISIBLE);
        binding.messageAction.setVisibility(View.GONE);
        binding.message.setText(adapter.isFiltering() ? R.string.no_results : emptyTextRes());
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}
