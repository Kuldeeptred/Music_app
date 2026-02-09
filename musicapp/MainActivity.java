package com.example.musicapp;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog; // Import AlertDialog
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import android.Manifest;
import android.content.Intent; // Import for Settings Intent
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri; // Import for Settings Intent
import android.os.Build; // Import for Build version check
import android.os.Bundle;
import android.provider.MediaStore;
import android.provider.Settings; // Import for Settings Intent
import android.util.Log;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;

public class MainActivity extends AppCompatActivity {

    RecyclerView recyclerView;
    TextView noMusicTextView;
    ArrayList<AudioModel> songsList = new ArrayList<>();
    ActivityResultLauncher<String> requestPermissionLauncher;

    // Define the permission string based on Android version
    private String getRequiredPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) { // Android 13+
            return Manifest.permission.READ_MEDIA_AUDIO;
        } else {
            return Manifest.permission.READ_EXTERNAL_STORAGE;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        recyclerView = findViewById(R.id.recycler_view);
        noMusicTextView = findViewById(R.id.no_songs_text);

        // Initialize the ActivityResultLauncher
        requestPermissionLauncher =
                registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                    if (isGranted) {
                        Log.d("PermissionCallback", "Permission GRANTED");
                        Toast.makeText(MainActivity.this, "Permission Granted!", Toast.LENGTH_SHORT).show();
                        loadSongs();
                    } else {
                        Log.d("PermissionCallback", "Permission DENIED");
                        // User denied the permission.
                        Toast.makeText(MainActivity.this, "Permission denied. Cannot load songs.", Toast.LENGTH_LONG).show();
                        noMusicTextView.setVisibility(View.VISIBLE);
                        recyclerView.setVisibility(View.GONE);

                        if (!ActivityCompat.shouldShowRequestPermissionRationale(this, getRequiredPermission())) {
                            showSettingsDialog(); // Helper to guide user to settings
                        }
                    }
                });

        // Check and request permission
        checkAndRequestPermission();
    }

    private void checkAndRequestPermission() {
        String permission = getRequiredPermission();
        if (ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED) {
            Log.d("PermissionCheck", "Permission already granted.");
            loadSongs();
        } else {
            // Permission is not granted, call our requestPermission method
            Log.d("PermissionCheck", "Permission not granted. Calling requestPermission().");
            requestPermission();
        }
    }

    // This is your existing method, now slightly refined
    void requestPermission() {
        String permissionToRequest = getRequiredPermission();
        Log.d("RequestPermission", "Attempting to request permission: " + permissionToRequest);

        if (ActivityCompat.shouldShowRequestPermissionRationale(this, permissionToRequest)) {
            Log.d("RequestPermission", "Showing rationale dialog for: " + permissionToRequest);
            // Show an explanation to the user *asynchronously*
            // The user has denied the permission previously but not "Don't ask again"
            new AlertDialog.Builder(this)
                    .setTitle("Permission Needed")
                    .setMessage("This app needs to access your audio files to play music. Please grant the permission to continue.")
                    .setPositiveButton("Grant", (dialog, which) -> {
                        Log.d("RationaleDialog", "User clicked Grant. Launching permission request.");
                        requestPermissionLauncher.launch(permissionToRequest);
                    })
                    .setNegativeButton("Cancel", (dialog, which) -> {
                        Log.d("RationaleDialog", "User clicked Cancel.");
                        dialog.dismiss();
                        // Update UI to reflect that permission is still denied
                        noMusicTextView.setVisibility(View.VISIBLE);
                        recyclerView.setVisibility(View.GONE);
                        Toast.makeText(MainActivity.this, "Permission required to load music.", Toast.LENGTH_LONG).show();
                    })
                    .create().show();
        } else {
            // Either it's the first time requesting, or the user has checked "Don't ask again".
            // Directly request the permission. If "Don't ask again" was selected,
            // the system dialog won't show, and the launcher's callback will be triggered immediately with 'isGranted = false'.
            Log.d("RequestPermission", "Not showing rationale. Directly launching permission request for: " + permissionToRequest);
            requestPermissionLauncher.launch(permissionToRequest);
        }
    }

    private void showSettingsDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Permission Denied Permanently")
                .setMessage("This app needs permission to access audio files. Please enable it in app settings.")
                .setPositiveButton("Go to Settings", (dialog, which) -> {
                    Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                    Uri uri = Uri.fromParts("package", getPackageName(), null);
                    intent.setData(uri);
                    startActivity(intent);
                })
                .setNegativeButton("Cancel", (dialog, which) -> dialog.dismiss())
                .create().show();
    }


    void loadSongs() {
        Log.d("LoadSongs", "loadSongs() called.");
        String[] projection = {
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.DATA,
                MediaStore.Audio.Media.DURATION
        };
        String selection = MediaStore.Audio.Media.IS_MUSIC + " != 0";

        songsList.clear();
        try (Cursor cursor = getContentResolver().query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, projection, selection, null, MediaStore.Audio.Media.TITLE + " ASC")) {
            if (cursor != null) {
                Log.d("LoadSongs", "Cursor count: " + cursor.getCount());
                int titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE);
                int dataColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA);
                int durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION);

                while (cursor.moveToNext()) {
                    AudioModel songData = new AudioModel(cursor.getString(dataColumn), cursor.getString(titleColumn), cursor.getString(durationColumn));
                    if (new File(songData.getPath()).exists()) {
                        songsList.add(songData);
                    } else {
                        Log.w("LoadSongs", "File not found: " + songData.getPath());
                    }
                }
            } else {
                Log.d("LoadSongs", "Cursor is null.");
            }
        } catch (Exception e) {
            Log.e("LoadSongs", "Error loading songs: ", e);
            Toast.makeText(this, "Error loading songs.", Toast.LENGTH_SHORT).show();
        }

        Log.d("LoadSongs", "Total songs in list: " + songsList.size());
        if (songsList.isEmpty()) {
            noMusicTextView.setVisibility(View.VISIBLE);
            recyclerView.setVisibility(View.GONE);
        } else {
            noMusicTextView.setVisibility(View.GONE);
            recyclerView.setVisibility(View.VISIBLE);
            recyclerView.setLayoutManager(new LinearLayoutManager(this));
            recyclerView.setAdapter(new MusicListAdapter(songsList, getApplicationContext()));
        }
    }


    @Override
    protected void onResume() {
        super.onResume();
        Log.d("OnResume", "onResume called.");
        // If the user went to settings and granted permission, the list might be empty
        // or the adapter might not be set.
        // We also need to consider if songsList could have been populated but the adapter was never set.
        if (ContextCompat.checkSelfPermission(this, getRequiredPermission()) == PackageManager.PERMISSION_GRANTED) {
            Log.d("OnResume", "Permission is granted in onResume.");
            // If songs are not loaded OR if they are loaded but adapter is not set, load/setup.
            if (songsList.isEmpty() || recyclerView.getAdapter() == null) {
                Log.d("OnResume", "Songs empty or adapter null. Calling loadSongs().");
                loadSongs(); // This will load and set up the RecyclerView
            } else {
                Log.d("OnResume", "Songs already loaded and adapter set. Not reloading.");
                // Potentially just notify if you expect data to change while paused
                // recyclerView.getAdapter().notifyDataSetChanged();
            }
        } else {
            Log.d("OnResume", "Permission NOT granted in onResume.");
            noMusicTextView.setVisibility(View.VISIBLE);
            recyclerView.setVisibility(View.GONE);
        }
    }
}
