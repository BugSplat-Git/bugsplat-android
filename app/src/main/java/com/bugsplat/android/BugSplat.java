package com.bugsplat.android;

import android.app.Activity;
import android.content.Context;
import android.os.SystemClock;
import android.util.Log;
import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Main entry point for the BugSplat Android SDK.
 * This class provides a simplified interface to the BugSplatBridge.
 */
public class BugSplat {
    
    /**
     * Initialize BugSplat with the given parameters.
     *
     * @param activity The current activity
     * @param database The BugSplat database name
     * @param application The application name
     * @param version The application version
     */
    public static void init(Activity activity, String database, String application, String version) {
        BugSplatBridge.initBugSplat(activity, database, application, version);
    }
    
    /**
     * Initialize BugSplat with the given parameters and attachments.
     *
     * @param activity The current activity
     * @param database The BugSplat database name
     * @param application The application name
     * @param version The application version
     * @param attachments Array of file paths to attach to crash reports
     */
    public static void init(Activity activity, String database, String application, String version, String[] attachments) {
        BugSplatBridge.initBugSplat(activity, database, application, version, attachments);
    }
    
    /**
     * Initialize BugSplat with the given parameters and custom attributes.
     *
     * @param activity The current activity
     * @param database The BugSplat database name
     * @param application The application name
     * @param version The application version
     * @param attributes Map of custom key-value pairs to include with crash reports
     */
    public static void init(Activity activity, String database, String application, String version, Map<String, String> attributes) {
        BugSplatBridge.initBugSplat(activity, database, application, version, attributes);
    }
    
    /**
     * Initialize BugSplat with the given parameters, custom attributes, and attachments.
     *
     * @param activity The current activity
     * @param database The BugSplat database name
     * @param application The application name
     * @param version The application version
     * @param attributes Map of custom key-value pairs to include with crash reports
     * @param attachments Array of file paths to attach to crash reports
     */
    public static void init(Activity activity, String database, String application, String version, Map<String, String> attributes, String[] attachments) {
        BugSplatBridge.initBugSplat(activity, database, application, version, attributes, attachments);
    }
    
    /**
     * Manually trigger a crash for testing purposes.
     */
    public static void crash() {
        BugSplatBridge.crash();
    }

    /**
     * Hang the calling thread indefinitely in a native infinite loop.
     * Intended for testing ANR detection — call this from the main thread
     * to trigger a system ANR with several symbolicated native frames in
     * the resulting thread dump.
     */
    public static void hang() {
        BugSplatBridge.hang();
    }

    /**
     * Set a custom attribute that will be included in crash reports.
     * This can be called at any time after init, and the value will be
     * captured in the next crash report.
     *
     * <p>Keys and values are each limited to 255 bytes and will be truncated
     * if they exceed this limit.</p>
     *
     * <p>Passing a null value is equivalent to calling {@link #removeAttribute(String)}.</p>
     *
     * @param key The attribute key (must not be null or blank)
     * @param value The attribute value, or null to remove the attribute
     * @throws IllegalArgumentException if key is null or blank
     */
    public static void setAttribute(String key, String value) {
        BugSplatBridge.setAttribute(key, value);
    }

    /**
     * Remove a custom attribute so it is no longer included in crash reports.
     *
     * @param key The attribute key to remove (must not be null or blank)
     * @throws IllegalArgumentException if key is null or blank
     */
    public static void removeAttribute(String key) {
        BugSplatBridge.removeAttribute(key);
    }

    // Reserved attribute names the BugSplat backend promotes to first-class report
    // fields. Native crash reports carry attributes and nothing else (Crashpad annotations,
    // or the attributes of a tombstone report), so these four values ride along as attributes.
    private static final String ATTRIBUTE_USER = "BugSplatUser";
    private static final String ATTRIBUTE_EMAIL = "BugSplatEmail";
    private static final String ATTRIBUTE_NOTES = "BugSplatNotes";
    private static final String ATTRIBUTE_KEY = "BugSplatApplicationKey";

    // Also retained here because reports that do not come from Crashpad - ANRs, which
    // are committed directly - populate these as typed fields on the commit request.
    private static volatile String user;
    private static volatile String email;
    private static volatile String notes;
    private static volatile String key;

    /**
     * Set the user name reported with subsequent crash, ANR, and feedback reports.
     *
     * <p>Passing null clears the value.</p>
     *
     * @param user The user name, or null to clear
     */
    public static void setUser(String user) {
        BugSplat.user = user;
        setPromotedAttribute(ATTRIBUTE_USER, user);
    }

    /**
     * Set the user email reported with subsequent crash, ANR, and feedback reports.
     *
     * <p>Passing null clears the value.</p>
     *
     * @param email The user email, or null to clear
     */
    public static void setEmail(String email) {
        BugSplat.email = email;
        setPromotedAttribute(ATTRIBUTE_EMAIL, email);
    }

    /**
     * Set the notes reported with subsequent crash, ANR, and feedback reports.
     *
     * <p>Passing null clears the value.</p>
     *
     * @param notes The notes, or null to clear
     */
    public static void setNotes(String notes) {
        BugSplat.notes = notes;
        setPromotedAttribute(ATTRIBUTE_NOTES, notes);
    }

    /**
     * Set the application key reported with subsequent crash, ANR, and feedback reports.
     *
     * <p>Passing null clears the value.</p>
     *
     * @param key The application key, or null to clear
     */
    public static void setKey(String key) {
        BugSplat.key = key;
        setPromotedAttribute(ATTRIBUTE_KEY, key);
    }

    static String getUser() {
        return user;
    }

    static String getEmail() {
        return email;
    }

    static String getNotes() {
        return notes;
    }

    static String getKey() {
        return key;
    }

    /**
     * Re-applies the promoted fields to the native annotation list, which does not exist
     * until init has run. Called from BugSplatBridge.initBugSplat so a caller that sets
     * them before init still gets them on native crash reports.
     */
    static void applyPromotedAttributes() {
        if (user != null) {
            setPromotedAttribute(ATTRIBUTE_USER, user);
        }

        if (email != null) {
            setPromotedAttribute(ATTRIBUTE_EMAIL, email);
        }

        if (notes != null) {
            setPromotedAttribute(ATTRIBUTE_NOTES, notes);
        }

        if (key != null) {
            setPromotedAttribute(ATTRIBUTE_KEY, key);
        }
    }

    /**
     * setAttribute treats a null value as a removal, and these four setters document null
     * as "clear", so the two are routed to the same place rather than duplicating the rule.
     */
    private static void setPromotedAttribute(String attribute, String value) {
        if (value == null) {
            BugSplatBridge.removeAttribute(attribute);
            return;
        }

        BugSplatBridge.setAttribute(attribute, value);
    }

    /**
     * Attach a file to subsequent native crash reports.
     * This can be called at any time after {@link #init}, including with a path
     * that does not exist yet — the file is copied when the crash is captured.
     * On Android 12+ that is on the next launch, when the crash is reported.
     * Missing files are skipped.
     *
     * <p>Adding a path that is already attached is a no-op.</p>
     *
     * @param path Absolute path of the file to attach (must not be null or blank)
     * @throws IllegalArgumentException if path is null, blank, relative, or contains a newline
     */
    public static void addAttachment(String path) {
        BugSplatBridge.addAttachment(path);
    }

    /**
     * Stop attaching a file to subsequent native crash reports.
     * Removing a path that is not attached is a no-op.
     *
     * @param path Absolute path of the file to detach (must not be null or blank)
     * @throws IllegalArgumentException if path is null, blank, relative, or contains a newline
     */
    public static void removeAttachment(String path) {
        BugSplatBridge.removeAttachment(path);
    }
    
    /**
     * Report a caught {@link Throwable} to BugSplat as a non-fatal error.
     * This runs on a background thread and returns immediately.
     *
     * <p>The report carries the attributes and attachments supplied to
     * {@code init}, plus any set with {@link #setAttribute(String, String)}, and
     * appears on the dashboard with the {@code Android.Java} crash type so
     * non-fatals can be filtered separately from crashes.</p>
     *
     * <p>Posts closer together than the exception post interval are dropped —
     * see {@link #setExceptionPostIntervalMillis(long)}. Requires {@code init}
     * to have been called; a post before init is logged and ignored.</p>
     *
     * @param throwable The caught exception to report
     */
    public static void postException(Throwable throwable) {
        postException(throwable, null);
    }

    /**
     * Report a caught {@link Throwable} to BugSplat with additional attributes.
     * This runs on a background thread and returns immediately.
     *
     * @param throwable The caught exception to report
     * @param attributes Extra key/value attributes for this report, layered over
     *                   the attributes already registered with the SDK, or null
     */
    public static void postException(Throwable throwable, Map<String, String> attributes) {
        // Checked here, so a dropped post doesn't start a thread.
        if (!acceptExceptionPost(throwable)) {
            return;
        }
        // Copied, so the caller can change its map while the upload runs.
        Map<String, String> snapshot = attributes == null ? null : new HashMap<>(attributes);
        new Thread(() -> uploadException(throwable, snapshot)).start();
    }

    /**
     * Report a caught {@link Throwable} to BugSplat.
     * This blocks until the upload is complete.
     *
     * @param throwable The caught exception to report
     * @return true if the report was uploaded; false if it failed, was rate
     *         limited, or the SDK was not initialized
     */
    public static boolean postExceptionBlocking(Throwable throwable) {
        return postExceptionBlocking(throwable, null);
    }

    /**
     * Report a caught {@link Throwable} to BugSplat with additional attributes.
     * This blocks until the upload is complete.
     *
     * @param throwable The caught exception to report
     * @param attributes Extra key/value attributes for this report, layered over
     *                   the attributes already registered with the SDK, or null
     * @return true if the report was uploaded; false if it failed, was rate
     *         limited, or the SDK was not initialized
     */
    public static boolean postExceptionBlocking(Throwable throwable, Map<String, String> attributes) {
        return acceptExceptionPost(throwable) && uploadException(throwable, attributes);
    }

    /**
     * Set the minimum time between two accepted {@code postException} calls.
     *
     * <p>A caught exception inside a render or game loop can fire every frame,
     * so posts made within this window of the previous one are dropped. Defaults
     * to 3000ms. Pass zero or less to disable the guard and post every
     * exception.</p>
     *
     * @param millis The minimum interval in milliseconds
     */
    public static void setExceptionPostIntervalMillis(long millis) {
        ExceptionReporter.setMinPostIntervalMillis(millis);
    }

    private static boolean acceptExceptionPost(Throwable throwable) {
        if (throwable == null) {
            Log.e("BugSplat", "postException called with a null throwable");
            return false;
        }
        if (!BugSplatConfig.isInitialized()) {
            Log.e("BugSplat", "postException called before init; report dropped");
            return false;
        }
        // Monotonic, so a change to the device clock can't drop or allow posts.
        if (!ExceptionReporter.shouldPost(SystemClock.elapsedRealtime())) {
            Log.w("BugSplat", "postException rate limited; report dropped");
            return false;
        }
        return true;
    }

    private static boolean uploadException(Throwable throwable, Map<String, String> attributes) {
        ExceptionReporter reporter = new ExceptionReporter(
                BugSplatConfig.database(), BugSplatConfig.application(), BugSplatConfig.version());
        return reporter.post(throwable, attributes, BugSplatConfig.attachmentFiles());
    }

    /**
     * Upload debug symbols for native libraries (.so files) in the specified directory.
     * This method runs asynchronously and returns immediately.
     *
     * @param context The application context
     * @param database The BugSplat database name
     * @param application The application name
     * @param version The application version
     * @param nativeLibsDir The directory containing the native libraries
     */
    public static void uploadSymbols(Context context, String database, String application, String version, String nativeLibsDir) {
        SymbolUploader uploader = new SymbolUploader(database, application, version);
        uploader.uploadSymbols(context, nativeLibsDir);
    }
    
    /**
     * Upload debug symbols for native libraries (.so files) in the specified directory.
     * This method runs asynchronously and returns immediately.
     *
     * @param context The application context
     * @param database The BugSplat database name
     * @param application The application name
     * @param version The application version
     * @param clientId The BugSplat API client ID
     * @param clientSecret The BugSplat API client secret
     * @param nativeLibsDir The directory containing the native libraries
     */
    public static void uploadSymbols(Context context, String database, String application, String version, 
                                    String clientId, String clientSecret, String nativeLibsDir) {
        SymbolUploader uploader = new SymbolUploader(database, application, version, clientId, clientSecret);
        uploader.uploadSymbols(context, nativeLibsDir);
    }
    
    /**
     * Upload debug symbols for native libraries (.so files) in the specified directory.
     * This method blocks until the upload is complete.
     *
     * @param context The application context
     * @param database The BugSplat database name
     * @param application The application name
     * @param version The application version
     * @param nativeLibsDir The directory containing the native libraries
     * @throws java.io.IOException If an I/O error occurs
     */
    public static void uploadSymbolsBlocking(Context context, String database, String application, String version, String nativeLibsDir) throws java.io.IOException {
        SymbolUploader uploader = new SymbolUploader(database, application, version);
        uploader.uploadSymbolsBlocking(context, nativeLibsDir);
    }
    
    /**
     * Upload debug symbols for native libraries (.so files) in the specified directory.
     * This method blocks until the upload is complete.
     *
     * @param context The application context
     * @param database The BugSplat database name
     * @param application The application name
     * @param version The application version
     * @param clientId The BugSplat API client ID
     * @param clientSecret The BugSplat API client secret
     * @param nativeLibsDir The directory containing the native libraries
     * @throws java.io.IOException If an I/O error occurs
     */
    public static void uploadSymbolsBlocking(Context context, String database, String application, String version,
                                           String clientId, String clientSecret, String nativeLibsDir) throws java.io.IOException {
        SymbolUploader uploader = new SymbolUploader(database, application, version, clientId, clientSecret);
        uploader.uploadSymbolsBlocking(context, nativeLibsDir);
    }

    /**
     * Post user feedback to BugSplat.
     * This runs on a background thread and returns immediately.
     *
     * @param database The BugSplat database name
     * @param application The application name
     * @param version The application version
     * @param group The category to file the feedback under, such as "Bug", "Friction" or
     *              "UX (Menus)". Put the specifics of one report in the description.
     * @param description Additional feedback context
     * @param user The user's name or id
     * @param email The user's email
     * @param appKey The application key for authentication
     */
    public static void postFeedback(String database, String application, String version,
                                    String group, String description, String user, String email,
                                    String appKey) {
        postFeedback(database, application, version, group, description, user, email, appKey, null);
    }

    /**
     * Post user feedback to BugSplat with file attachments.
     * This runs on a background thread and returns immediately.
     *
     * @param database The BugSplat database name
     * @param application The application name
     * @param version The application version
     * @param group The category to file the feedback under, such as "Bug", "Friction" or
     *              "UX (Menus)". Put the specifics of one report in the description.
     * @param description Additional feedback context
     * @param user The user's name or id
     * @param email The user's email
     * @param appKey The application key for authentication
     * @param attachments List of files to attach to the feedback report, or null for none
     */
    public static void postFeedback(String database, String application, String version,
                                    String group, String description, String user, String email,
                                    String appKey, List<File> attachments) {
        postFeedback(database, application, version, group, description, user, email, appKey, attachments, null);
    }

    /**
     * Post user feedback to BugSplat with file attachments and custom attributes.
     * This runs on a background thread and returns immediately.
     *
     * @param database The BugSplat database name
     * @param application The application name
     * @param version The application version
     * @param group The category to file the feedback under, such as "Bug", "Friction" or
     *              "UX (Menus)". Put the specifics of one report in the description.
     * @param description Additional feedback context
     * @param user The user's name or id
     * @param email The user's email
     * @param appKey The application key for authentication
     * @param attachments List of files to attach to the feedback report, or null for none
     * @param attributes Custom key/value attributes to associate with the feedback, or null for none
     */
    public static void postFeedback(String database, String application, String version,
                                    String group, String description, String user, String email,
                                    String appKey, List<File> attachments,
                                    Map<String, String> attributes) {
        new Thread(() -> {
            FeedbackClient client = new FeedbackClient(database, application, version);
            client.postFeedback(group, description, user, email, appKey, attachments, attributes);
        }).start();
    }

    /**
     * Post user feedback to BugSplat.
     * This blocks until the upload is complete.
     *
     * @param database The BugSplat database name
     * @param application The application name
     * @param version The application version
     * @param group The category to file the feedback under, such as "Bug", "Friction" or
     *              "UX (Menus)". Put the specifics of one report in the description.
     * @param description Additional feedback context
     * @param user The user's name or id
     * @param email The user's email
     * @param appKey The application key for authentication
     * @return true if feedback was posted successfully
     */
    public static boolean postFeedbackBlocking(String database, String application, String version,
                                               String group, String description, String user, String email,
                                               String appKey) {
        return postFeedbackBlocking(database, application, version, group, description, user, email, appKey, null);
    }

    /**
     * Post user feedback to BugSplat with file attachments.
     * This blocks until the upload is complete.
     *
     * @param database The BugSplat database name
     * @param application The application name
     * @param version The application version
     * @param group The category to file the feedback under, such as "Bug", "Friction" or
     *              "UX (Menus)". Put the specifics of one report in the description.
     * @param description Additional feedback context
     * @param user The user's name or id
     * @param email The user's email
     * @param appKey The application key for authentication
     * @param attachments List of files to attach to the feedback report, or null for none
     * @return true if feedback was posted successfully
     */
    public static boolean postFeedbackBlocking(String database, String application, String version,
                                               String group, String description, String user, String email,
                                               String appKey, List<File> attachments) {
        return postFeedbackBlocking(database, application, version, group, description, user, email, appKey, attachments, null);
    }

    /**
     * Post user feedback to BugSplat with file attachments and custom attributes.
     * This blocks until the upload is complete.
     *
     * @param database The BugSplat database name
     * @param application The application name
     * @param version The application version
     * @param group The category to file the feedback under, such as "Bug", "Friction" or
     *              "UX (Menus)". Put the specifics of one report in the description.
     * @param description Additional feedback context
     * @param user The user's name or id
     * @param email The user's email
     * @param appKey The application key for authentication
     * @param attachments List of files to attach to the feedback report, or null for none
     * @param attributes Custom key/value attributes to associate with the feedback, or null for none
     * @return true if feedback was posted successfully
     */
    public static boolean postFeedbackBlocking(String database, String application, String version,
                                               String group, String description, String user, String email,
                                               String appKey, List<File> attachments,
                                               Map<String, String> attributes) {
        return postFeedbackBlockingWithResult(database, application, version, group, description,
                user, email, appKey, attachments, attributes).isSuccess();
    }

    /**
     * Post user feedback to BugSplat, returning the report identifiers.
     * This blocks until the upload is complete.
     *
     * @param database The BugSplat database name
     * @param application The application name
     * @param version The application version
     * @param group The category to file the feedback under, such as "Bug", "Friction" or
     *              "UX (Menus)". Put the specifics of one report in the description.
     * @param description Additional feedback context
     * @param user The user's name or id
     * @param email The user's email
     * @param appKey The application key for authentication
     * @return a {@link FeedbackResult} with the success flag and (when available)
     *         the report's {@code crashId} and {@code infoUrl}
     */
    public static FeedbackResult postFeedbackBlockingWithResult(String database, String application, String version,
                                                                String group, String description, String user, String email,
                                                                String appKey) {
        return postFeedbackBlockingWithResult(database, application, version, group, description,
                user, email, appKey, null);
    }

    /**
     * Post user feedback to BugSplat with file attachments, returning the report identifiers.
     * This blocks until the upload is complete.
     *
     * @param database The BugSplat database name
     * @param application The application name
     * @param version The application version
     * @param group The category to file the feedback under, such as "Bug", "Friction" or
     *              "UX (Menus)". Put the specifics of one report in the description.
     * @param description Additional feedback context
     * @param user The user's name or id
     * @param email The user's email
     * @param appKey The application key for authentication
     * @param attachments List of files to attach to the feedback report, or null for none
     * @return a {@link FeedbackResult} with the success flag and (when available)
     *         the report's {@code crashId} and {@code infoUrl}
     */
    public static FeedbackResult postFeedbackBlockingWithResult(String database, String application, String version,
                                                                String group, String description, String user, String email,
                                                                String appKey, List<File> attachments) {
        return postFeedbackBlockingWithResult(database, application, version, group, description,
                user, email, appKey, attachments, null);
    }

    /**
     * Post user feedback to BugSplat with file attachments and custom attributes,
     * returning the report identifiers. This blocks until the upload is complete.
     *
     * @param database The BugSplat database name
     * @param application The application name
     * @param version The application version
     * @param group The category to file the feedback under, such as "Bug", "Friction" or
     *              "UX (Menus)". Put the specifics of one report in the description.
     * @param description Additional feedback context
     * @param user The user's name or id
     * @param email The user's email
     * @param appKey The application key for authentication
     * @param attachments List of files to attach to the feedback report, or null for none
     * @param attributes Custom key/value attributes to associate with the feedback, or null for none
     * @return a {@link FeedbackResult} with the success flag and (when available)
     *         the report's {@code crashId} and {@code infoUrl}. The identifiers may
     *         be null even on success if the server omits them.
     */
    public static FeedbackResult postFeedbackBlockingWithResult(String database, String application, String version,
                                                                String group, String description, String user, String email,
                                                                String appKey, List<File> attachments,
                                                                Map<String, String> attributes) {
        FeedbackClient client = new FeedbackClient(database, application, version);
        return client.postFeedbackWithResult(group, description, user, email, appKey, attachments, attributes);
    }
} 