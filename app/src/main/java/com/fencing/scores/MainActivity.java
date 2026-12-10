/*
 * Fencing Scores - Android App for Fencing Pool Management
 * Copyright (C) 2026
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */

package com.fencing.scores;

import android.content.res.Configuration;
import android.os.Bundle;
import android.os.Environment;
import android.view.View;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.viewpager2.widget.ViewPager2;
import com.fencing.scores.ui.MainPagerAdapter;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileWriter;
import java.io.InputStreamReader;

public class MainActivity extends AppCompatActivity {
        // Flag to indicate if a crash was detected on startup
        public static boolean crashDetected = false;
    // Set by QUIT action to suppress backup writes and force final cleanup.
    public static boolean cleanExitInProgress = false;
        private ViewPager2 viewPager;
        private ScoresViewModel scoresViewModel;
        private MainPagerAdapter pagerAdapter;

    // Crash file check and handling (only checks, creation is in onStart)
    private void checkAndHandleCrashFile() {
        try {
            File documentsDir = new File(getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), "");
            if (!documentsDir.exists()) documentsDir.mkdirs();
            File crashFile = new File(documentsDir, "CRASH.txt");
            android.util.Log.d("MainActivity", "checkAndHandleCrashFile: file exists=" + crashFile.exists() + ", path=" + crashFile.getAbsolutePath());
            if (crashFile.exists()) {
                // Show warning and delete file - this means app crashed last time
                Toast.makeText(this, "App crashed last time", Toast.LENGTH_LONG).show();
                crashDetected = true;
                crashFile.delete();
                android.util.Log.d("MainActivity", "Crash detected! Set crashDetected=true");
            } else {
                android.util.Log.d("MainActivity", "No crash file found, clean start");
            }
            // Note: CRASH.txt is created in onStart() and deleted in onStop()
        } catch (Exception e) {
            android.util.Log.e("MainActivity", "Error in checkAndHandleCrashFile: " + e.getMessage());
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        cleanExitInProgress = false;
        // Force light mode - app uses white backgrounds and has no dark mode resources
        androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(
            androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO);
        // Reset crash flag before checking (static variable may persist across activity recreations)
        crashDetected = false;
        // Crash file check
        checkAndHandleCrashFile();
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // Hide action bar for full screen
        if (getSupportActionBar() != null) {
            getSupportActionBar().hide();
        }

        viewPager = findViewById(R.id.viewPager);
        scoresViewModel = new ViewModelProvider(this).get(ScoresViewModel.class);
        if (savedInstanceState == null || scoresViewModel.getNrRounds().getValue() == 1) {
            int recoveredRounds = detectRoundCountFromBackups();
            if (recoveredRounds > 1) {
                scoresViewModel.setNrRounds(recoveredRounds);
                android.util.Log.d("MainActivity", "Recovered nrRounds from backups: " + recoveredRounds);
            }
        }
        int initialRounds = scoresViewModel.getNrRounds().getValue() != null ? scoresViewModel.getNrRounds().getValue() : 1;
        pagerAdapter = new MainPagerAdapter(this, initialRounds);
        viewPager.setAdapter(pagerAdapter);
        viewPager.setOffscreenPageLimit(1);  // Minimum - only adjacent pages kept
        
        // Enable ViewPager2 native swipe (works better with scrollable content)
        viewPager.setUserInputEnabled(true);
        
        // Circular navigation: wrap around at edges (Final -> Round, Round -> Final)
        // Use GestureDetector to detect flings at edge pages
        android.view.GestureDetector edgeFlingDetector = new android.view.GestureDetector(this, 
            new android.view.GestureDetector.SimpleOnGestureListener() {
                @Override
                public boolean onFling(android.view.MotionEvent e1, android.view.MotionEvent e2, 
                                       float velocityX, float velocityY) {
                    if (e1 == null || e2 == null) return false;
                    
                    int currentPage = viewPager.getCurrentItem();
                    float diffX = e2.getX() - e1.getX();
                    float threshold = 100; // minimum swipe distance
                    float velocityThreshold = 100; // minimum velocity
                    int lastPage = pagerAdapter.getItemCount() - 1;
                    
                    // On Final page, swipe left (forward) -> wrap to first Round page.
                    if (currentPage == lastPage && diffX < -threshold && Math.abs(velocityX) > velocityThreshold) {
                        viewPager.setCurrentItem(0, true);
                        return true;
                    }
                    // On first Round page, swipe right (backward) -> wrap to Final page.
                    if (currentPage == 0 && diffX > threshold && Math.abs(velocityX) > velocityThreshold) {
                        viewPager.setCurrentItem(lastPage, true);
                        return true;
                    }
                    return false;
                }
            });

        scoresViewModel.getNrRounds().observe(this, roundsValue -> {
            int rounds = roundsValue != null ? roundsValue : 1;
            int current = viewPager.getCurrentItem();
            int oldRounds = pagerAdapter != null ? pagerAdapter.getRoundCount() : rounds;

            int target;
            if (current < oldRounds) {
                // Round pages keep their index unless the current round is removed.
                target = Math.min(current, rounds - 1);
            } else if (current == oldRounds) {
                // Merged page should remain Merged.
                target = rounds;
            } else if (current == oldRounds + 1) {
                // KO page should remain KO.
                target = rounds + 1;
            } else {
                // Final page should remain Final.
                target = rounds + 2;
            }

            // Rebind adapter so newly inserted Round pages are materialized reliably.
            MainPagerAdapter newAdapter = new MainPagerAdapter(this, rounds);
            viewPager.setAdapter(newAdapter);
            pagerAdapter = newAdapter;
            int maxPage = pagerAdapter.getItemCount() - 1;
            viewPager.setCurrentItem(Math.max(0, Math.min(target, maxPage)), false);
        });
        
        // Attach gesture detector to ViewPager2's internal RecyclerView
        View recyclerView = viewPager.getChildAt(0);
        if (recyclerView != null) {
            recyclerView.setOnTouchListener((v, event) -> {
                edgeFlingDetector.onTouchEvent(event);
                return false; // Don't consume - let ViewPager2 handle normally
            });
            
            // Reduce touch slop for more responsive page swiping
            // Nested ScrollViews compete with ViewPager2; halving the slop makes page swipes easier to trigger
            if (recyclerView instanceof androidx.recyclerview.widget.RecyclerView) {
                try {
                    java.lang.reflect.Field touchSlopField = androidx.recyclerview.widget.RecyclerView.class.getDeclaredField("mTouchSlop");
                    touchSlopField.setAccessible(true);
                    int currentSlop = (int) touchSlopField.get(recyclerView);
                    touchSlopField.set(recyclerView, currentSlop / 2);
                } catch (Exception e) {
                    android.util.Log.w("MainActivity", "Could not reduce touch slop: " + e.getMessage());
                }
            }
        }
        
        // All pages use landscape orientation - no orientation changes needed
        setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        // Matrix UI is now handled in RoundFragment

        // Automatically restore from backup if a crash was detected
        // if (crashDetected) {
        //     restoreFromDefaultBackup();
        // } // Disabled: app should be idle at startup
    }

    @Override
    protected void onStart() {
        super.onStart();
        // Create CRASH.txt when app becomes visible
        // If app crashes, this file will remain and signal crash on next start
        createCrashFile();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Clear FLAG_KEEP_SCREEN_ON - let screen dim naturally based on system timeout
        // This ensures normal screen timeout behavior to save battery while in use
        getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    @Override
    protected void onPause() {
        super.onPause();
        // When app goes to background: ensure screen can turn off
        getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    @Override
    protected void onStop() {
        super.onStop();
        // Delete CRASH.txt when app goes to background or is closed
        // If onStop() completes normally, app exited cleanly
        android.util.Log.d("MainActivity", "onStop: deleting crash file");
        deleteCrashFile();
        if (cleanExitInProgress) {
            deleteAllBackupFiles();
            if (scoresViewModel != null) {
                scoresViewModel.resetToDefault();
            }
        }
    }

    @Override
    protected void onDestroy() {
        // Also delete CRASH.txt on destroy for safety
        android.util.Log.d("MainActivity", "onDestroy: deleting crash file");
        deleteCrashFile();
        super.onDestroy();
    }
    
    // Switch to page - orientation is handled by onPageSelected callback
    private void switchToPage(int page) {
        // Switch page (smooth scroll = false for instant transition)
        viewPager.setCurrentItem(page, false);
    }
    
    // Public method for fragments to navigate to a specific page
    public void navigateToPage(int page) {
        switchToPage(page);
    }

    public int getRoundPagesCount() {
        return scoresViewModel != null && scoresViewModel.getNrRounds().getValue() != null
            ? scoresViewModel.getNrRounds().getValue() : 1;
    }

    public int getMergedPageIndex() {
        return getRoundPagesCount();
    }

    public int getKOPageIndex() {
        return getRoundPagesCount() + 1;
    }

    public int getFinalPageIndex() {
        return getRoundPagesCount() + 2;
    }

    public int getRoundPageIndex(int roundCode) {
        int rounds = getRoundPagesCount();
        int clamped = Math.max(1, Math.min(rounds, roundCode));
        return clamped - 1;
    }

    public void navigateToMergedPage() {
        navigateToPage(getMergedPageIndex());
    }

    public void navigateToKOPage() {
        navigateToPage(getKOPageIndex());
    }

    public void navigateToFinalPage() {
        navigateToPage(getFinalPageIndex());
    }

    public void navigateToRoundPage(int roundCode) {
        navigateToPage(getRoundPageIndex(roundCode));
    }
    
    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        // Handle orientation change without recreating activity
        // Fragments and ViewPager2 remain intact
        android.util.Log.d("MainActivity", "Configuration changed, orientation: " + 
            (newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE ? "landscape" : "portrait"));
    }
    
    private void createCrashFile() {
        try {
            File documentsDir = new File(getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), "");
            if (!documentsDir.exists()) documentsDir.mkdirs();
            File crashFile = new File(documentsDir, "CRASH.txt");
            FileWriter writer = new FileWriter(crashFile, false);
            writer.write(new java.util.Date().toString());
            writer.close();
            android.util.Log.d("MainActivity", "Created CRASH.txt");
        } catch (Exception e) {
            // Ignore errors
        }
    }
    
    private void deleteCrashFile() {
        try {
            File documentsDir = new File(getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), "");
            File crashFile = new File(documentsDir, "CRASH.txt");
            boolean existed = crashFile.exists();
            boolean deleted = false;
            if (existed) {
                deleted = crashFile.delete();
            }
            android.util.Log.d("MainActivity", "deleteCrashFile: path=" + crashFile.getAbsolutePath() + ", existed=" + existed + ", deleted=" + deleted);
        } catch (Exception e) {
            android.util.Log.e("MainActivity", "deleteCrashFile ERROR: " + e.getMessage());
        }
    }

    private int detectRoundCountFromBackups() {
        try {
            File filesDir = getFilesDir();
            if (filesDir == null) return 1;

            // Recover rounds from contiguous valid backups R1..Rn.
            // Using max filename alone can overcount when stale files exist (e.g., R1 and R3 only).
            int recovered = 0;
            for (int r = 1; r <= ScoresViewModel.MAX_ROUNDS; r++) {
                File f = new File(filesDir, "Fencing_backup_R" + r + ".csv");
                if (!f.exists()) break;
                if (!isUsableRoundBackup(f)) break;
                recovered = r;
            }

            if (recovered <= 0) {
                // Legacy single-round backup fallback.
                File legacy = new File(filesDir, "Fencing_backup.csv");
                if (legacy.exists() && isUsableRoundBackup(legacy)) {
                    recovered = 1;
                }
            }

            return Math.max(1, Math.min(ScoresViewModel.MAX_ROUNDS, recovered > 0 ? recovered : 1));
        } catch (Exception e) {
            android.util.Log.e("MainActivity", "detectRoundCountFromBackups error: " + e.getMessage());
            return 1;
        }
    }

    private boolean isUsableRoundBackup(File file) {
        if (file == null || !file.exists() || file.length() <= 0) return false;
        try {
            BufferedReader reader = new BufferedReader(new InputStreamReader(new java.io.FileInputStream(file)));
            String header = reader.readLine();
            reader.close();
            if (header == null) return false;
            String h = header.trim();
            if (h.isEmpty()) return false;
            return h.contains("Nr") && h.contains("Name");
        } catch (Exception e) {
            return false;
        }
    }

    private void deleteAllBackupFiles() {
        try {
            File filesDir = getFilesDir();
            if (filesDir == null) return;
            File[] files = filesDir.listFiles();
            if (files == null) return;
            for (File f : files) {
                if (f == null) continue;
                String name = f.getName();
                boolean isRoundBackup = "Fencing_backup.csv".equals(name)
                    || (name.startsWith("Fencing_backup_R") && name.endsWith(".csv"));
                boolean isPageBackup = name.endsWith("_backup.csv");
                if (isRoundBackup || isPageBackup) {
                    boolean deleted = f.delete();
                    android.util.Log.d("MainActivity", "deleteAllBackupFiles: " + name + " deleted=" + deleted);
                }
            }
        } catch (Exception e) {
            android.util.Log.e("MainActivity", "deleteAllBackupFiles ERROR: " + e.getMessage());
        }
    }
}
