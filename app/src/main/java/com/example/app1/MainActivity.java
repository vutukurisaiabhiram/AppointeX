package com.example.app1;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.database.Cursor;
import android.os.Build;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.AppBarConfiguration;
import androidx.navigation.ui.NavigationUI;

import com.example.app1.databinding.ActivityMainBinding;

public class MainActivity extends AppCompatActivity {

    public static final String CHANNEL_ID = "AppointeX_Notifications";
    private AppBarConfiguration appBarConfiguration;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), true);

        ActivityMainBinding binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        setSupportActionBar(binding.toolbar);
        createNotificationChannel();

        NavHostFragment navHostFragment = (NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.nav_host_fragment_content_main);

        if (navHostFragment != null) {
            NavController navController = navHostFragment.getNavController();
            appBarConfiguration = new AppBarConfiguration.Builder(navController.getGraph()).build();
            NavigationUI.setupActionBarWithNavController(this, navController, appBarConfiguration);

            checkActiveSession(navController);
        }
    }

    private void checkActiveSession(NavController navController) {
        DatabaseHelper dbHelper = DatabaseHelper.getInstance(this);
        try (Cursor cursor = dbHelper.getActiveSession()) {
            if (cursor != null && cursor.moveToFirst()) {
                long startTime = cursor.getLong(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_START_TIME));
                int duration = cursor.getInt(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_DURATION));
                long expiryTime = startTime + ((long) duration * 60 * 1000);

                if (System.currentTimeMillis() < expiryTime) {
                    Bundle args = new Bundle();
                    args.putString("visitorName", cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_NAME)));
                    args.putString("idType", cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_ID_TYPE)));
                    args.putString("idValue", cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_ID_VALUE)));
                    args.putInt("duration", duration);
                    args.putLong("startTime", startTime);
                    args.putString("profilePath", cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_PHOTO_PATH)));
                    args.putLong("activeSessionId", cursor.getLong(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_ID)));
                    args.putBoolean("isResumed", true);
                    
                    navController.navigate(R.id.SecondFragment, args);
                } else {
                    dbHelper.autoCheckOutExpired();
                }
            }
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            CharSequence name = "AppointeX Alerts";
            String description = "Notifications for session expiry";
            int importance = NotificationManager.IMPORTANCE_HIGH;
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, name, importance);
            channel.setDescription(description);
            NotificationManager notificationManager = getSystemService(NotificationManager.class);
            if (notificationManager != null) {
                notificationManager.createNotificationChannel(channel);
            }
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        NavHostFragment navHostFragment = (NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.nav_host_fragment_content_main);
        if (navHostFragment != null) {
            NavController navController = navHostFragment.getNavController();
            return NavigationUI.navigateUp(navController, appBarConfiguration)
                    || super.onSupportNavigateUp();
        }
        return super.onSupportNavigateUp();
    }
}