package com.example.app1;

import android.Manifest;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.BitmapFactory;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;

import com.example.app1.databinding.FragmentSecondBinding;
import com.google.android.material.snackbar.Snackbar;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class SecondFragment extends Fragment {

    private FragmentSecondBinding binding;
    private CountDownTimer countDownTimer;
    private long expiryTimeMillis;
    private boolean enableAlarm = false;
    private int reminderOffsetMinutes = 0;
    private Ringtone ringtone;
    private boolean alarmTriggered = false;
    private long activeSessionId = -1;

    private final ActivityResultLauncher<String> requestPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    sendNotification();
                }
            });

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentSecondBinding.inflate(inflater, container, false);
        
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(), new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                // Back button disabled for active session
            }
        });

        return binding.getRoot();
    }

    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        setupPassData();
    }

    private void setupPassData() {
        Bundle args = getArguments();
        if (args == null) return;

        String visitorName = args.getString("visitorName", "Guest");
        String idType = args.getString("idType", "N/A");
        String idValue = args.getString("idValue", "N/A");
        int durationMinutes = args.getInt("duration", 0);
        long startTime = args.getLong("startTime", System.currentTimeMillis());
        enableAlarm = args.getBoolean("enableAlarm", false);
        reminderOffsetMinutes = args.getInt("reminderOffset", 0);
        String profilePath = args.getString("profilePath");
        activeSessionId = args.getLong("activeSessionId", -1);

        binding.textviewVisitorName.setText(visitorName);
        binding.textviewIdDisplay.setText(String.format("%s: %s", idType, idValue));
        
        if (profilePath != null) {
            binding.imageVisitorProfile.setImageBitmap(BitmapFactory.decodeFile(profilePath));
        }

        long durationMillis = (long) durationMinutes * 60 * 1000;
        expiryTimeMillis = startTime + durationMillis;

        SimpleDateFormat sdf = new SimpleDateFormat("hh:mm a", Locale.getDefault());
        binding.textviewCheckinTime.setText(sdf.format(new Date(startTime)));
        binding.textviewExpiryTime.setText(sdf.format(new Date(expiryTimeMillis)));

        long remaining = expiryTimeMillis - System.currentTimeMillis();
        if (remaining > 0) {
            startTimer(remaining);
        } else {
            updateTimerText(0, false);
            binding.textviewTimeRemaining.setText("EXPIRED");
            startOverdueTimer(Math.abs(remaining));
        }

        binding.buttonSecond.setOnClickListener(v -> showCheckoutDialog(visitorName));
        binding.buttonNewCheckin.setOnClickListener(v -> 
                NavHostFragment.findNavController(this).navigate(R.id.action_SecondFragment_to_FirstFragment));
    }

    private void showCheckoutDialog(String name) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Confirm Check-out")
                .setMessage("Are you sure you want to check out?")
                .setPositiveButton("Yes", (dialog, which) -> handleCheckout(name))
                .setNegativeButton("No", null)
                .show();
    }

    private void handleCheckout(String name) {
        if (countDownTimer != null) countDownTimer.cancel();
        stopAlarm();

        if (activeSessionId != -1) {
            DatabaseHelper.getInstance(requireContext()).updateSessionStatus(activeSessionId, 1); // 1 = Checked Out
        }

        binding.visitorPassCard.setVisibility(View.GONE);
        binding.textviewCheckoutMessage.setVisibility(View.VISIBLE);
        binding.textviewCheckoutMessage.setText(getString(R.string.checkout_message, name));

        binding.buttonSecond.setVisibility(View.GONE);
        binding.buttonNewCheckin.setVisibility(View.VISIBLE);
    }

    private void startTimer(long millis) {
        countDownTimer = new CountDownTimer(millis, 1000) {
            public void onTick(long millisUntilFinished) {
                updateTimerText(millisUntilFinished, false);
                checkReminder(millisUntilFinished);
            }

            public void onFinish() {
                binding.textviewTimeRemaining.setText("EXPIRED");
                binding.textviewTimeRemaining.setTextColor(0xFFB00020);
                if (activeSessionId != -1) {
                    DatabaseHelper.getInstance(requireContext()).updateSessionStatus(activeSessionId, 2); // 2 = Expired
                }
                if (enableAlarm) triggerAlarm();
                else showSnackbarReminder();
                startOverdueTimer(0);
            }
        }.start();
    }

    private void checkReminder(long millisUntilFinished) {
        if (enableAlarm && !alarmTriggered) {
            long offsetMillis = (long) reminderOffsetMinutes * 60 * 1000;
            if (millisUntilFinished <= offsetMillis) {
                alarmTriggered = true;
                triggerAlarm();
            }
        }
    }

    private void triggerAlarm() {
        if (getContext() != null) {
            Uri alert = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            if (alert == null) alert = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
            ringtone = RingtoneManager.getRingtone(getContext(), alert);
            if (ringtone != null) ringtone.play();
        }
        showSnackbarReminder();
        checkNotificationPermission();
    }

    private void checkNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(requireContext(), Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            } else {
                sendNotification();
            }
        } else {
            sendNotification();
        }
    }

    private void sendNotification() {
        if (getContext() == null) return;
        
        Intent intent = new Intent(getContext(), MainActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(getContext(), 0, intent, 
                PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(getContext(), MainActivity.CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(getString(R.string.reminder_title))
                .setContentText(getString(R.string.reminder_message))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent);

        NotificationManager manager = (NotificationManager) getContext().getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) {
            manager.notify(1, builder.build());
        }
    }

    private void showSnackbarReminder() {
        if (getView() != null) {
            String message = getString(R.string.reminder_message);
            if (reminderOffsetMinutes > 0 && alarmTriggered && (System.currentTimeMillis() < expiryTimeMillis)) {
                message = String.format("Reminder: %d minutes remaining!", reminderOffsetMinutes);
            }
            Snackbar.make(getView(), message, Snackbar.LENGTH_INDEFINITE)
                    .setAction("Dismiss", v -> stopAlarm())
                    .show();
        }
    }

    private void stopAlarm() {
        if (ringtone != null && ringtone.isPlaying()) ringtone.stop();
    }

    private void startOverdueTimer(long alreadyElapsed) {
        countDownTimer = new CountDownTimer(3600000, 1000) {
            public void onTick(long millisUntilFinished) {
                long elapsed = (3600000 - millisUntilFinished) + alreadyElapsed;
                updateTimerText(elapsed, true);
            }
            public void onFinish() {}
        }.start();
    }

    private void updateTimerText(long millis, boolean isOverdue) {
        int seconds = (int) (millis / 1000) % 60;
        int minutes = (int) ((millis / (1000 * 60)) % 60);
        int hours = (int) ((millis / (1000 * 60 * 60)) % 24);

        String text = String.format(Locale.getDefault(), "%02d:%02d:%02d", hours, minutes, seconds);
        if (isOverdue) text = "+ " + text;
        binding.textviewTimeRemaining.setText(text);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (countDownTimer != null) countDownTimer.cancel();
        stopAlarm();
        binding = null;
    }
}