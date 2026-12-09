package com.example.basicphone;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.basicphone.databinding.ItemEntryBinding;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Shows a filterable list of {@link PhoneEntry}; tapping a row reports it to the listener. */
final class EntryAdapter extends RecyclerView.Adapter<EntryAdapter.Holder> {

    interface OnEntryClick {
        void onClick(PhoneEntry entry);
    }

    private final OnEntryClick listener;
    private List<PhoneEntry> all = new ArrayList<>();
    private List<PhoneEntry> shown = new ArrayList<>();
    private String query = "";

    EntryAdapter(OnEntryClick listener) {
        this.listener = listener;
    }

    void submit(List<PhoneEntry> entries) {
        all = entries;
        applyFilter();
    }

    void filter(String newQuery) {
        query = newQuery == null ? "" : newQuery.trim();
        applyFilter();
    }

    boolean isFiltering() {
        return !query.isEmpty();
    }

    private void applyFilter() {
        if (query.isEmpty()) {
            shown = all;
        } else {
            String q = query.toLowerCase(Locale.getDefault());
            String qDigits = query.replaceAll("\\D", "");
            List<PhoneEntry> result = new ArrayList<>();
            for (PhoneEntry e : all) {
                boolean nameMatch = e.title.toLowerCase(Locale.getDefault()).contains(q);
                boolean numberMatch = !qDigits.isEmpty() && e.numberDigits.contains(qDigits);
                if (nameMatch || numberMatch) result.add(e);
            }
            shown = result;
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemEntryBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        PhoneEntry entry = shown.get(position);
        holder.binding.title.setText(entry.title);
        holder.binding.subtitle.setText(entry.subtitle);
        holder.binding.subtitle.setVisibility(entry.subtitle.isEmpty() ? android.view.View.GONE : android.view.View.VISIBLE);
        boolean startsWithLetter = !entry.title.isEmpty() && Character.isLetter(entry.title.codePointAt(0));
        holder.binding.avatar.setText(startsWithLetter
                ? entry.title.substring(0, Character.charCount(entry.title.codePointAt(0))).toUpperCase(Locale.getDefault())
                : "#");
        holder.binding.getRoot().setOnClickListener(v -> listener.onClick(entry));
    }

    @Override
    public int getItemCount() {
        return shown.size();
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ItemEntryBinding binding;

        Holder(ItemEntryBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
