package com.example.app1;

import android.database.Cursor;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.app1.databinding.FragmentHistoryBinding;
import com.example.app1.databinding.ItemSessionBinding;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class SessionHistoryFragment extends Fragment {

    private FragmentHistoryBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentHistoryBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding.recyclerHistory.setLayoutManager(new LinearLayoutManager(requireContext()));
        
        String filterId = null;
        String filterType = null;
        if (getArguments() != null) {
            filterId = getArguments().getString("filterId");
            filterType = getArguments().getString("filterType");
        }
        
        loadHistory(filterType, filterId);
    }

    private void loadHistory(String filterType, String filterId) {
        List<Session> sessions = new ArrayList<>();
        try (DatabaseHelper dbHelper = DatabaseHelper.getInstance(requireContext())) {
            Cursor cursor;
            if (filterId != null && filterType != null) {
                cursor = dbHelper.getHistoryForId(filterType, filterId);
            } else {
                cursor = dbHelper.getAllSessionsGroupedById();
            }

            if (cursor != null) {
                if (cursor.moveToFirst()) {
                    do {
                        sessions.add(new Session(
                                cursor.getLong(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_ID)),
                                cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_NAME)),
                                cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_ID_TYPE)),
                                cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_ID_VALUE)),
                                cursor.getLong(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_START_TIME)),
                                cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_PHOTO_PATH)),
                                cursor.getInt(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_STATUS)),
                                cursor.getDouble(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_LATITUDE)),
                                cursor.getDouble(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_LONGITUDE))
                        ));
                    } while (cursor.moveToNext());
                }
                cursor.close();
            }
        }

        if (sessions.isEmpty()) {
            binding.txtNoHistory.setVisibility(View.VISIBLE);
        } else {
            binding.recyclerHistory.setAdapter(new SessionAdapter(sessions));
        }
    }

    private static class Session {
        long id;
        String name, idType, idValue, photoPath;
        long startTime;
        int status;
        double lat, lon;

        Session(long id, String name, String idType, String idValue, long startTime, String photoPath, int status, double lat, double lon) {
            this.id = id;
            this.name = name;
            this.idType = idType;
            this.idValue = idValue;
            this.startTime = startTime;
            this.photoPath = photoPath;
            this.status = status;
            this.lat = lat;
            this.lon = lon;
        }
    }

    private class SessionAdapter extends RecyclerView.Adapter<SessionAdapter.ViewHolder> {
        private final List<Session> sessions;

        SessionAdapter(List<Session> sessions) {
            this.sessions = sessions;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new ViewHolder(ItemSessionBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            Session session = sessions.get(position);
            holder.binding.txtSessionName.setText(session.name);
            
            String idInfo = String.format("%s: %s", session.idType, session.idValue);
            if (session.lat != 0 || session.lon != 0) {
                idInfo += String.format(Locale.getDefault(), "\nLoc: %.4f, %.4f", session.lat, session.lon);
            }
            holder.binding.txtSessionId.setText(idInfo);
            
            SimpleDateFormat sdf = new SimpleDateFormat("MMM dd, hh:mm a", Locale.getDefault());
            holder.binding.txtSessionTime.setText(sdf.format(new Date(session.startTime)));

            if (session.photoPath != null) {
                holder.binding.imgSessionProfile.setImageBitmap(BitmapFactory.decodeFile(session.photoPath));
            }

            String statusStr = "Unknown";
            int color = 0xFF888888;
            switch (session.status) {
                case 0: statusStr = "ACTIVE"; color = 0xFF4CAF50; break;
                case 1: statusStr = "CHECKED OUT"; color = 0xFF2196F3; break;
                case 2: statusStr = "EXPIRED"; color = 0xFFF44336; break;
                case 3: statusStr = "AUTO CHECKED-OUT"; color = 0xFFFF9800; break;
            }
            holder.binding.txtSessionStatus.setText(statusStr);
            holder.binding.txtSessionStatus.setTextColor(color);
        }

        @Override
        public int getItemCount() {
            return sessions.size();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            ItemSessionBinding binding;
            ViewHolder(ItemSessionBinding binding) {
                super(binding.getRoot());
                this.binding = binding;
            }
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}