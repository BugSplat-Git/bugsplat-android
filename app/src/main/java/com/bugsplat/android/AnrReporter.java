package com.bugsplat.android;

import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Detects and reports ANR (Application Not Responding) events using the
 * ApplicationExitInfo API available on Android 11+ (API 30+).
 *
 * On each SDK initialization, this class checks for historical ANR exit reasons
 * from previous process instances. For each new (unreported) ANR, it reads the
 * system-provided thread dump and uploads it to BugSplat via the 3-part S3 upload.
 *
 * The thread dump is plain text in the same format as /data/anr/traces.txt and
 * includes all threads with full Java + native stack traces, lock info, and
 * BuildIds for native frames. Native frame addresses are relative to the library
 * load address and can be symbolicated against .sym files by matching FUNC/line
 * records.
 */
class AnrReporter {
    private static final String TAG = "BugSplat-ANR";
    private static final String PREFS_NAME = "bugsplat_anr";
    private static final String PREF_LAST_REPORTED_TIMESTAMP = "last_reported_anr_timestamp";
    private static final String CRASH_TYPE = "Android.ANR";
    private static final int CRASH_TYPE_ID = 37;

    private final Context context;
    private final String database;
    private final String application;
    private final String version;
    private final ExecutorService executor;

    AnrReporter(Context context, String database, String application, String version) {
        this.context = context.getApplicationContext();
        this.database = database;
        this.application = application;
        this.version = version;
        this.executor = Executors.newSingleThreadExecutor();
    }

    /**
     * Check for unreported ANRs and upload them in the background.
     * Safe to call on any API level — silently no-ops below Android 11.
     */
    void checkAndReport() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            Log.d(TAG, "ANR reporting requires Android 11+ (API 30+), skipping");
            return;
        }

        executor.execute(() -> {
            try {
                checkAndReportInternal();
            } catch (Exception e) {
                Log.e(TAG, "Failed to check/report ANRs", e);
            }
        });
        // This reporter is one-shot — there will never be more work submitted
        // after the initial check. shutdown() lets the worker thread exit once
        // the submitted task completes instead of lingering as a daemon.
        executor.shutdown();
    }

    private void checkAndReportInternal() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return;
        }

        ActivityManager am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        if (am == null) {
            Log.w(TAG, "ActivityManager unavailable");
            return;
        }

        List<ApplicationExitInfo> exitInfos = am.getHistoricalProcessExitReasons(
                context.getPackageName(), 0, 0);

        if (exitInfos == null || exitInfos.isEmpty()) {
            Log.d(TAG, "No historical exit reasons found");
            return;
        }

        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        long lastReportedTimestamp = prefs.getLong(PREF_LAST_REPORTED_TIMESTAMP, 0);

        // getHistoricalProcessExitReasons returns newest-first. Reverse to
        // oldest-first so we can advance the watermark in chronological order
        // and stop on the first upload failure (leaving newer ANRs for the
        // next launch). This prevents a successful newer upload from masking
        // a failed older one.
        List<ApplicationExitInfo> orderedOldestFirst = new ArrayList<>(exitInfos);
        Collections.reverse(orderedOldestFirst);

        ReportUploader uploader = new ReportUploader(database, application, version);
        long advanceTo = lastReportedTimestamp;

        for (ApplicationExitInfo exitInfo : orderedOldestFirst) {
            if (exitInfo.getReason() != ApplicationExitInfo.REASON_ANR) {
                continue;
            }

            long timestamp = exitInfo.getTimestamp();
            if (timestamp <= lastReportedTimestamp) {
                continue; // already reported in a prior session
            }

            String threadDump = readTraceStream(exitInfo);
            if (threadDump == null || threadDump.isEmpty()) {
                // Some ANR records have no trace (known Android quirk).
                // Advance past them so we don't retry forever.
                Log.w(TAG, "Empty trace stream for ANR at " + timestamp + ", skipping");
                advanceTo = Math.max(advanceTo, timestamp);
                continue;
            }

            boolean foreground = exitInfo.getImportance()
                    == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND;

            Log.i(TAG, "Reporting ANR at " + timestamp
                    + " (pid=" + exitInfo.getPid()
                    + ", foreground=" + foreground
                    + ", description=" + exitInfo.getDescription() + ")");

            boolean uploaded = false;
            try {
                byte[] zipped = ReportUploader.zip(
                        "anr_trace.txt",
                        threadDump.getBytes(StandardCharsets.UTF_8));
                // ANRs are committed directly rather than through Crashpad, so the values
                // set via BugSplat.setUser and friends are applied as typed fields here.
                CommitOptions options = new CommitOptions()
                        .crashType(CRASH_TYPE)
                        .crashTypeId(CRASH_TYPE_ID)
                        .user(BugSplat.getUser())
                        .email(BugSplat.getEmail())
                        .notes(BugSplat.getNotes())
                        .appKey(BugSplat.getKey())
                        .environment(ReportEnvironment.fromAnrTrace(threadDump));
                uploaded = uploader.upload(zipped, options);
            } catch (IOException e) {
                Log.e(TAG, "Failed to upload ANR report", e);
            }

            if (uploaded) {
                advanceTo = Math.max(advanceTo, timestamp);
            } else {
                // Transient failure — stop so the remaining newer ANRs
                // are retried next launch.
                break;
            }
        }

        if (advanceTo > lastReportedTimestamp) {
            prefs.edit()
                    .putLong(PREF_LAST_REPORTED_TIMESTAMP, advanceTo)
                    .apply();
        }
    }

    private String readTraceStream(ApplicationExitInfo exitInfo) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return null;
        }

        try (InputStream is = exitInfo.getTraceInputStream()) {
            if (is == null) {
                return null;
            }
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int bytesRead;
            while ((bytesRead = is.read(buffer)) != -1) {
                baos.write(buffer, 0, bytesRead);
            }
            return new String(baos.toByteArray(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            Log.e(TAG, "Failed to read ANR trace stream", e);
            return null;
        }
    }
}
