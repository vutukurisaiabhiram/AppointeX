package com.example.app1;

import android.Manifest;
import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;

import com.example.app1.databinding.FragmentFirstBinding;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class FirstFragment extends Fragment {

    private FragmentFirstBinding binding;
    private String profilePath;
    private Bundle activeBundle = null;
    private FusedLocationProviderClient fusedLocationClient;

    private final ActivityResultLauncher<String[]> permissionLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), result -> { }
    );

    private final ActivityResultLauncher<Intent> pickImageLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    Uri imageUri = result.getData().getData();
                    try {
                        Bitmap bitmap = MediaStore.Images.Media.getBitmap(requireContext().getContentResolver(), imageUri);
                        saveBitmap(bitmap);
                        binding.imageProfile.setImageBitmap(bitmap);
                    } catch (IOException e) {
                        e.printStackTrace();
                    }
                }
            }
    );

    private final ActivityResultLauncher<Intent> takePhotoLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null && result.getData().getExtras() != null) {
                    Bitmap bitmap = (Bitmap) result.getData().getExtras().get("data");
                    if (bitmap != null) {
                        saveBitmap(bitmap);
                        binding.imageProfile.setImageBitmap(bitmap);
                    }
                }
            }
    );

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentFirstBinding.inflate(inflater, container, false);
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(requireActivity());
        setupIdTypeDropdown();
        return binding.getRoot();
    }

    private void setupIdTypeDropdown() {
        String[] idTypes = {"PAN Card", "Aadhaar Card", "Passport ID", "Driver's License", "Voter ID", "Other"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_dropdown_item_1line, idTypes);
        binding.dropdownIdType.setAdapter(adapter);
    }

    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        requestInitialPermissions();
        checkActiveSession();

        binding.buttonCamera.setOnClickListener(v -> takePhotoLauncher.launch(new Intent(MediaStore.ACTION_IMAGE_CAPTURE)));
        binding.buttonGallery.setOnClickListener(v -> pickImageLauncher.launch(new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)));

        binding.checkboxAlarm.setOnCheckedChangeListener((buttonView, isChecked) -> 
                binding.radiogroupReminder.setVisibility(isChecked ? View.VISIBLE : View.GONE));

        binding.buttonFirst.setOnClickListener(v -> validateAndNavigate());
        
        binding.buttonHistory.setOnClickListener(v -> {
            String idVal = binding.edittextIdValue.getText().toString().trim();
            String idType = binding.dropdownIdType.getText().toString().trim();
            if (idVal.isEmpty() || idType.isEmpty()) {
                Toast.makeText(getContext(), "Select ID Type and enter ID Number", Toast.LENGTH_SHORT).show();
            } else {
                Bundle b = new Bundle();
                b.putString("filterId", idVal);
                b.putString("filterType", idType);
                NavHostFragment.findNavController(this).navigate(R.id.action_FirstFragment_to_SessionHistoryFragment, b);
            }
        });
        
        binding.btnResumeSession.setOnClickListener(v -> {
            if (activeBundle != null) {
                NavHostFragment.findNavController(this).navigate(R.id.action_FirstFragment_to_SecondFragment, activeBundle);
            }
        });
    }

    private void requestInitialPermissions() {
        List<String> perms = new ArrayList<>();
        perms.add(Manifest.permission.CAMERA);
        perms.add(Manifest.permission.ACCESS_FINE_LOCATION);
        perms.add(Manifest.permission.ACCESS_COARSE_LOCATION);
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.READ_MEDIA_IMAGES);
            perms.add(Manifest.permission.POST_NOTIFICATIONS);
        } else {
            perms.add(Manifest.permission.READ_EXTERNAL_STORAGE);
        }
        
        permissionLauncher.launch(perms.toArray(new String[0]));
    }

    private void checkActiveSession() {
        DatabaseHelper dbHelper = DatabaseHelper.getInstance(requireContext());
        try (Cursor cursor = dbHelper.getActiveSession()) {
            if (cursor != null && cursor.moveToFirst()) {
                long startTime = cursor.getLong(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_START_TIME));
                int duration = cursor.getInt(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_DURATION));
                long expiryTime = startTime + ((long) duration * 60 * 1000);

                if (System.currentTimeMillis() < expiryTime) {
                    String name = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_NAME));
                    activeBundle = new Bundle();
                    activeBundle.putString("visitorName", name);
                    activeBundle.putString("idType", cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_ID_TYPE)));
                    activeBundle.putString("idValue", cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_ID_VALUE)));
                    activeBundle.putInt("duration", duration);
                    activeBundle.putLong("startTime", startTime);
                    activeBundle.putString("profilePath", cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_PHOTO_PATH)));
                    activeBundle.putLong("activeSessionId", cursor.getLong(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_ID)));
                    activeBundle.putBoolean("isResumed", true);

                    binding.cardActiveSession.setVisibility(View.VISIBLE);
                    binding.txtActiveSessionName.setText(String.format("Current Visitor: %s", name));
                }
            }
        }
    }

    private void validateAndNavigate() {
        if (activeBundle != null) {
            Toast.makeText(getContext(), "Active session running", Toast.LENGTH_SHORT).show();
            return;
        }

        String name = binding.edittextName.getText().toString().trim();
        String idType = binding.dropdownIdType.getText().toString();
        String idValue = binding.edittextIdValue.getText().toString().trim();
        String durationStr = binding.edittextDuration.getText().toString().trim();
        String contact = binding.edittextContact.getText().toString().trim();
        String appointmentWith = binding.edittextAppointment.getText().toString().trim();

        if (profilePath == null) {
            Toast.makeText(getContext(), R.string.photo_mandatory_error, Toast.LENGTH_SHORT).show();
            return;
        }
        if (name.isEmpty() || idType.isEmpty() || idValue.isEmpty() || durationStr.isEmpty() || contact.isEmpty() || appointmentWith.isEmpty()) {
            Toast.makeText(getContext(), "All fields are required", Toast.LENGTH_SHORT).show();
            return;
        }

        getLocationAndSave(name, idType, idValue, Integer.parseInt(durationStr), contact, appointmentWith);
    }

    private void getLocationAndSave(String name, String idType, String idValue, int duration, String contact, String appointmentWith) {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            fusedLocationClient.getLastLocation().addOnSuccessListener(requireActivity(), location -> {
                double lat = (location != null) ? location.getLatitude() : 0;
                double lon = (location != null) ? location.getLongitude() : 0;
                finalizeSessionSave(name, idType, idValue, duration, contact, appointmentWith, lat, lon);
            });
        } else {
            finalizeSessionSave(name, idType, idValue, duration, contact, appointmentWith, 0, 0);
        }
    }

    private void finalizeSessionSave(String name, String idType, String idValue, int duration, String contact, String appointmentWith, double lat, double lon) {
        long startTime = System.currentTimeMillis();
        
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_NAME, name);
        v.put(DatabaseHelper.COLUMN_ID_TYPE, idType);
        v.put(DatabaseHelper.COLUMN_ID_VALUE, idValue);
        v.put(DatabaseHelper.COLUMN_DURATION, duration);
        v.put(DatabaseHelper.COLUMN_START_TIME, startTime);
        v.put(DatabaseHelper.COLUMN_PHOTO_PATH, profilePath);
        v.put(DatabaseHelper.COLUMN_APPOINTMENT_WITH, appointmentWith);
        v.put(DatabaseHelper.COLUMN_CONTACT_NUMBER, contact);
        v.put(DatabaseHelper.COLUMN_LATITUDE, lat);
        v.put(DatabaseHelper.COLUMN_LONGITUDE, lon);
        v.put(DatabaseHelper.COLUMN_STATUS, 0);

        long sessionId = DatabaseHelper.getInstance(requireContext()).insertSession(v);

        Bundle bundle = new Bundle();
        bundle.putString("visitorName", name);
        bundle.putString("idType", idType);
        bundle.putString("idValue", idValue);
        bundle.putInt("duration", duration);
        bundle.putLong("startTime", startTime);
        bundle.putBoolean("enableAlarm", binding.checkboxAlarm.isChecked());
        bundle.putInt("reminderOffset", binding.radio5Min.isChecked() ? 5 : (binding.radio10Min.isChecked() ? 10 : 0));
        bundle.putString("profilePath", profilePath);
        bundle.putLong("activeSessionId", sessionId);
        
        NavHostFragment.findNavController(this).navigate(R.id.action_FirstFragment_to_SecondFragment, bundle);
    }

    private void saveBitmap(Bitmap bitmap) {
        File file = new File(requireContext().getFilesDir(), "profile_" + System.currentTimeMillis() + ".jpg");
        try (FileOutputStream fos = new FileOutputStream(file)) {
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, fos);
            profilePath = file.getAbsolutePath();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}