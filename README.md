[![bugsplat-github-banner-basic-outline](https://user-images.githubusercontent.com/20464226/149019306-3186103c-5315-4dad-a499-4fd1df408475.png)](https://bugsplat.com)
<br/>

# <div align="center">BugSplat</div>

### **<div align="center">Crash and error reporting built for busy developers.</div>**

<div align="center">
    <a href="https://bsky.app/profile/bugsplatco.bsky.social"><img alt="Follow @bugsplatco on Bluesky" src="https://img.shields.io/badge/dynamic/json?url=https%3A%2F%2Fpublic.api.bsky.app%2Fxrpc%2Fapp.bsky.actor.getProfile%2F%3Factor%3Dbugsplatco.bsky.social&query=%24.followersCount&style=social&logo=bluesky&label=Follow%20%40bugsplatco.bsky.social"></a>
    <a href="https://discord.gg/bugsplat"><img alt="Join BugSplat on Discord" src="https://img.shields.io/discord/664965194799251487?label=Join%20Discord&logo=Discord&style=social"></a>
</div>

<div align="center">
    <a href="https://central.sonatype.com/artifact/com.bugsplat/bugsplat-android"><img alt="Maven Central" src="https://img.shields.io/maven-central/v/com.bugsplat/bugsplat-android"></a>
</div>

<br/>

## Introduction 👋

The bugsplat-android library enables posting native crash reports to BugSplat from Android devices. Visit [bugsplat.com](https://www.bugsplat.com) for more information and to sign up for an account.

## Requirements 📋

- **Android Gradle Plugin (AGP)**: 8.5.1 or higher (for 16KB page size support)
- **Android NDK**: r27 or higher recommended
- **minSdkVersion**: 26 or higher
- **targetSdkVersion**: 35 or higher recommended

### 16KB Page Size Support

Starting November 1st, 2025, Google Play requires all new apps and updates targeting Android 15+ to [support 16 KB page sizes](https://developer.android.com/guide/practices/page-sizes). The BugSplat Android SDK is built with 16KB ELF alignment to comply with this requirement.

To ensure your app is 16KB compatible:
1. Use AGP 8.5.1 or higher
2. If you have your own native code, ensure it's compiled with 16KB ELF alignment

Native libraries extracted at install (`useLegacyPackaging true`, see [Integration](#integration-%EF%B8%8F)) only need 16KB ELF alignment, which the BugSplat libraries have.

## Integration 🏗️

BugSplat supports multiple methods for installing the bugsplat-android library in a project.

### Gradle (Recommended)

Add the BugSplat dependency to your app's `build.gradle` file:

```gradle
dependencies {
    implementation 'com.bugsplat:bugsplat-android:1.6.0'
}
```

BugSplat is hosted on Maven Central, which is included by default in most Android projects. If needed, ensure `mavenCentral()` is in your `settings.gradle.kts`:

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}
```

### Manual Setup

To integrate BugSplat into your Android application using the AAR file:

1. **Download the AAR file**
   - Go to the [Releases](https://github.com/BugSplat-Git/bugsplat-android/releases) page of the BugSplat Android repository
   - Download the latest `bugsplat-android-x.y.z.aar` file (where x.y.z is the version number)

2. **Add the AAR to your project**
   - Create a `libs` directory in your app module if it doesn't already exist
   - Copy the downloaded AAR file into the `libs` directory

3. **Configure your app's build.gradle file**
   - Open your app-level `build.gradle` file
   - Add the following to the dependencies section:

   ```gradle
   dependencies {
       // Other dependencies...
       implementation files('libs/bugsplat-android-x.y.z.aar') // Replace x.y.z with the actual version
   }
   ```

4. **Add the required permissions**
   - Open your `AndroidManifest.xml` file
   - Add the following permissions:

   ```xml
   <uses-permission android:name="android.permission.INTERNET" />
   <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
   ```

5. **Sync your project**
   - Click "Sync Now" in the notification that appears, or select "Sync Project with Gradle Files" from the File menu

After completing these steps, you can start using BugSplat in your Android application. See the Usage section below for details on how to initialize and configure BugSplat.

## Usage 🧑‍💻

### Configuration

To configure BugSplat to handle native crashes, simply call `BugSplat.init` with the desired arguments. Be sure that the value you provide for `database` matches the value in the BugSplat web app.

```kotlin
BugSplat.init(this, database, application, version)
```

### Loading config from local.properties (recommended)

Keeping your database name, app name, and version in one place avoids drift between runtime (`BugSplat.init`) and symbol upload. The pattern most BugSplat users adopt:

1. Add the database name to the gitignored `local.properties`:

   ```properties
   bugsplat.database=your_database
   ```

2. In your app module's `build.gradle`, load it and expose it (plus `applicationId` and `versionName`) as `BuildConfig` fields:

   ```gradle
   def localProps = new Properties()
   def localPropsFile = rootProject.file('local.properties')
   if (localPropsFile.exists()) {
       localPropsFile.withInputStream { localProps.load(it) }
   }

   android {
       defaultConfig {
           applicationId "com.example.myapp"
           versionName "1.0.0"

           buildConfigField "String", "BUGSPLAT_DATABASE",
               "\"${localProps.getProperty('bugsplat.database')}\""
           buildConfigField "String", "BUGSPLAT_APP_NAME",
               "\"${applicationId}\""
           buildConfigField "String", "BUGSPLAT_APP_VERSION",
               "\"${versionName}\""
       }
       buildFeatures { buildConfig true }
   }
   ```

3. Initialize BugSplat from the generated `BuildConfig`:

   ```java
   BugSplat.init(
       this,
       BuildConfig.BUGSPLAT_DATABASE,
       BuildConfig.BUGSPLAT_APP_NAME,
       BuildConfig.BUGSPLAT_APP_VERSION
   );
   ```

See [`example/build.gradle`](example/build.gradle) for the complete working setup. This same `bugsplat.database` value is also picked up by the symbol upload task, so there's a single source of truth across the whole build.

### Attributes and attachments

You can also add custom attributes and/or file attachments to your crash reports.

Reports also include the Android version, build and ABI they were captured on, such as `Android 15 (AP31.240617.009) arm64-v8a`. This is BugSplat's `environment` field, and it's separate from any attribute you name `environment`. Native crashes on Android 8–11 carry it as an attribute named `BugSplatEnvironment`.

**Kotlin**
```kotlin
val attributes = mapOf(
    "key1" to "value1",
    "key2" to "value2",
    "environment" to "development"
)

val attachmentPath = applicationContext.getFileStreamPath("log.txt").absolutePath
val attachments = arrayOf(attachmentPath)

BugSplat.init(
    this,
    BuildConfig.BUGSPLAT_DATABASE,
    BuildConfig.BUGSPLAT_APP_NAME,
    BuildConfig.BUGSPLAT_APP_VERSION,
    attributes,
    attachments
)

// Attachments can also be added or removed after init. Paths are copied when
// a crash is reported, so the file does not need to exist yet. On Android 12+
// that is the next launch (see Native Crash Reporting).
BugSplat.addAttachment(attachmentPath)
BugSplat.removeAttachment(attachmentPath)
```

**Java**
```java
Map<String, String> attributes = new HashMap<>();
attributes.put("key1", "value1");
attributes.put("environment", "development");

String attachmentPath = getApplicationContext().getFileStreamPath("log.txt").getAbsolutePath();
String[] attachments = new String[]{attachmentPath};

BugSplat.init(
    this,
    BuildConfig.BUGSPLAT_DATABASE,
    BuildConfig.BUGSPLAT_APP_NAME,
    BuildConfig.BUGSPLAT_APP_VERSION,
    attributes,
    attachments
);

BugSplat.addAttachment(attachmentPath);
BugSplat.removeAttachment(attachmentPath);
```

### Symbol Upload

To symbolicate crash reports, you must upload your app's `.so` files to the BugSplat backend. The BugSplat Android SDK provides two ways to upload symbols:

#### 1. Using the Built-in Symbol Uploader

The BugSplat Android SDK includes a built-in symbol uploader that can be used to upload symbols programmatically:

```java
// Upload symbols asynchronously
BugSplat.uploadSymbols(context, "YourDatabase", "YourApp", "1.0.0", nativeLibsDir);

// Or with client credentials (recommended for production)
BugSplat.uploadSymbols(context, "YourDatabase", "YourApp", "1.0.0", 
                      "your_client_id", "your_client_secret", nativeLibsDir);

// Or upload symbols synchronously (blocking)
try {
    BugSplat.uploadSymbolsBlocking(context, "YourDatabase", "YourApp", "1.0.0", nativeLibsDir);
    
    // Or with client credentials
    BugSplat.uploadSymbolsBlocking(context, "YourDatabase", "YourApp", "1.0.0",
                                  "your_client_id", "your_client_secret", nativeLibsDir);
} catch (IOException e) {
    Log.e("YourApp", "Failed to upload symbols", e);
}
```

This approach requires the `symbol-upload` executable to be included in your app's assets directory. See the [Example App README](example/README.md) for more details on how to set this up.

#### 2. Using Gradle Build Tasks

You can wire symbol upload into your Gradle build so it runs automatically after `assembleDebug` / `assembleRelease`. The recommended pattern is to keep credentials out of `build.gradle` by loading them from the gitignored `local.properties`.

**Step 1 — Add credentials to `local.properties` (do not commit):**

```properties
bugsplat.database=your_database
bugsplat.clientId=your_client_id
bugsplat.clientSecret=your_client_secret
```

**Step 2 — Load them in `build.gradle` and register per-ABI upload tasks:**

```gradle
// Load BugSplat credentials from local.properties
def localProps = new Properties()
def localPropsFile = rootProject.file('local.properties')
if (localPropsFile.exists()) {
    localPropsFile.withInputStream { localProps.load(it) }
}

ext {
    bugsplatDatabase = localProps.getProperty('bugsplat.database')
    bugsplatClientId = localProps.getProperty('bugsplat.clientId', '')
    bugsplatClientSecret = localProps.getProperty('bugsplat.clientSecret', '')
    // Use applicationId and versionName as the single source of truth
    bugsplatAppName = android.defaultConfig.applicationId
    bugsplatAppVersion = android.defaultConfig.versionName
}

// See example/build.gradle for the full implementation including:
//   - resolveBugSplatCli()                - downloads the BugSplat CLI (pinned version + SHA-256)
//   - uploadSymbolsForAbi(buildType, abi) - runs `bugsplat symbols upload` against
//     build/intermediates/merged_native_libs/<buildType>/merge<BuildType>NativeLibs/out/lib/<abi>/
//   - Per-ABI tasks (uploadBugSplatSymbolsDebugArm64-v8a, etc.)
//   - AllAbis task that chains the per-ABI tasks serially via mustRunAfter
//     (one ABI at a time; the first task downloads the CLI)

// Run symbol upload after assembleDebug
tasks.whenTaskAdded { task ->
    if (task.name == 'assembleDebug') {
        task.finalizedBy(tasks.named('uploadBugSplatSymbolsDebugAllAbis'))
    }
}
```

See [`example/build.gradle`](example/build.gradle) for the complete, working implementation. Key details:

- **Intermediate path** — AGP 8.6+ places merged native libs at `merged_native_libs/<buildType>/merge<BuildType>NativeLibs/out/lib/<abi>/`. Older AGPs used a flat `merged_native_libs/<buildType>/out/lib/<abi>/` layout.
- **Serial execution** — per-ABI uploads are chained via `mustRunAfter`, so one ABI uploads at a time and the first task downloads the CLI before the others need it.
- **Missing ABIs** — when Android Studio runs on a single-ABI device (e.g. an arm64 emulator), only that ABI's libs get built. Per-ABI tasks for other ABIs will log a warning and skip cleanly.

#### 3. Using the Command-Line Tool

You can also use the [BugSplat CLI](https://github.com/BugSplat-Git/bugsplat-cli) directly from the command line:

```sh
# Download the BugSplat CLI
# macOS (Apple Silicon; on Intel use x86_64-apple-darwin in both places)
curl -sL "https://github.com/BugSplat-Git/bugsplat-cli/releases/download/v0.5.0/bugsplat-cli-aarch64-apple-darwin.tar.gz" | tar xz --strip-components 1 bugsplat-cli-aarch64-apple-darwin/bugsplat

# Windows
Invoke-WebRequest -Uri "https://github.com/BugSplat-Git/bugsplat-cli/releases/download/v0.5.0/bugsplat-cli-x86_64-pc-windows-msvc.zip" -OutFile "bugsplat-cli.zip"
Expand-Archive bugsplat-cli.zip -DestinationPath bugsplat-cli
# then upload in PowerShell with:
#   $env:BUGSPLAT_CLIENT_ID = "CLIENT_ID"
#   $env:BUGSPLAT_CLIENT_SECRET = "CLIENT_SECRET"
#   .\bugsplat-cli\bugsplat.exe symbols upload -b DATABASE -a APPLICATION -v VERSION -d NATIVE_LIBS_DIR -f "**/*.so" -m

# Linux x64 (on arm64 use aarch64-unknown-linux-musl in both places)
curl -sL "https://github.com/BugSplat-Git/bugsplat-cli/releases/download/v0.5.0/bugsplat-cli-x86_64-unknown-linux-musl.tar.gz" | tar xz --strip-components 1 bugsplat-cli-x86_64-unknown-linux-musl/bugsplat

# Upload symbols (macOS and Linux)
export BUGSPLAT_CLIENT_ID=CLIENT_ID
export BUGSPLAT_CLIENT_SECRET=CLIENT_SECRET
./bugsplat symbols upload -b DATABASE -a APPLICATION -v VERSION -d NATIVE_LIBS_DIR -f "**/*.so" -m
```

The `-d` argument specifies the directory containing the native libraries, and the `-f` argument specifies a glob pattern to find all the symbol files. The `-m` flag generates a Breakpad `.sym` file from each `.so` and uploads that. Add `--dry-run` to list the files without uploading them.

Please refer to the [BugSplat CLI README](https://github.com/BugSplat-Git/bugsplat-cli#readme) to learn more about `bugsplat symbols upload`.

### Native Library Deployment

When integrating BugSplat into your Android application, it's crucial to ensure that the native libraries (.so files) are properly deployed to the device. Here are the necessary configurations to include in your app's build.gradle file:

1. **Match ABI Filters**
   
   Ensure your app uses the same ABI filters as the BugSplat library:
   ```gradle
   android {
       defaultConfig {
           ndk {
               abiFilters 'arm64-v8a', 'x86_64', 'armeabi-v7a'
           }
       }
   }
   ```

2. **Prevent Symbol Stripping and Extract Native Libraries**
   
   Configure packaging options to keep debug symbols in native libraries and to extract them at install:
   ```gradle
   android {
       packagingOptions {
           jniLibs {
               keepDebugSymbols += ['**/*.so']
               // The Crashpad handler that reports native crashes on Android 8-11
               // runs from the extracted libraries.
               useLegacyPackaging true
           }
           doNotStrip '**/*.so'
       }
   }
   ```
   
   > **Note:** Starting November 1st, 2025, all new apps and updates submitted to Google Play targeting Android 15+ must support [16 KB page sizes](https://developer.android.com/guide/practices/page-sizes). Extracted native libraries need 16KB ELF alignment, which the BugSplat SDK is built with.

3. **Don't Set `extractNativeLibs` in the Manifest**
   
   `useLegacyPackaging true` replaces `android:extractNativeLibs="true"` in AndroidManifest.xml. AGP 9 fails the build when the manifest sets it, so remove it if you added it for an earlier version of this SDK.

4. **Enable JNI Debugging (for development)**
   
   For development and testing, enable JNI debugging in your debug build type:
   ```gradle
   android {
       buildTypes {
           debug {
               jniDebuggable true
           }
       }
   }
   ```

5. **Add Storage Permissions (if needed)**
   
   If your app needs to save crash dumps to external storage:
   ```xml
   <uses-permission android:name="android.permission.READ_EXTERNAL_STORAGE" android:maxSdkVersion="32" />
   <uses-permission android:name="android.permission.WRITE_EXTERNAL_STORAGE" android:maxSdkVersion="32" />
   ```

These configurations ensure that the BugSplat native libraries are properly included in your app and can function correctly to capture and report native crashes.

## Native Crash Reporting 💥

How native crashes are captured depends on the Android version. Both are enabled by `BugSplat.init()`.

### Android 12+ (API 31+): tombstones, reported on the next launch

When a native crash kills your app, Android writes a tombstone: the device's own unwind of every thread, with the signal, fault address, registers, and memory maps. On the next app launch, the SDK reads it with [`ApplicationExitInfo.getTraceInputStream()`](https://developer.android.com/reference/android/app/ApplicationExitInfo#getTraceInputStream()) and uploads it to BugSplat. These reports appear with the **"Android.Tombstone"** type.

- **Delivery is on the next launch.** A crash is not sent until the user opens the app again.
- **Report metadata comes from the session that crashed.** The application, version, attributes, user, email, notes, and key in effect when the app crashed are saved to a small file in the app's `no_backup` directory whenever they change, and used for that crash's report.
- **Attachments are read at the next launch**, when the report is sent, not at crash time. A file that changed after the crash is sent as it is then; a file that no longer exists is skipped. Attachments past 20 MB in total are skipped.
- **Crashes are reported by your app's main process**, so call `BugSplat.init()` there. Other processes that call it still save their session, and their crashes are reported by the main process on its next launch.
- Crashpad is not started on these versions, so each crash is reported once. The SDK keeps the timestamp of the last reported crash in `SharedPreferences` to avoid duplicate uploads. Native crashes from before the first launch with tombstone reporting are not reported.

### Android 8–11 (API 26–30): Crashpad

The SDK starts a Crashpad handler that writes a minidump and uploads it at crash time, with the attributes and attachments as they are at that moment.

## Handled Exceptions 🪤

Not every problem crashes the process. Use `BugSplat.postException` to report a caught `Throwable` as a non-fatal report. Non-fatals appear alongside crashes with the **"Android.Java"** type, so you can filter them separately on the dashboard.

Reports carry the same metadata as a crash: the attributes and attachments passed to `init`, plus anything set with `BugSplat.setAttribute`. `BugSplat.init` must have been called first — a post before init is logged and dropped.

### Reporting a caught exception

**Java**
```java
try {
    riskyOperation();
} catch (Exception e) {
    // Uploads on a background thread and returns immediately
    BugSplat.postException(e);
}
```

**Kotlin**
```kotlin
try {
    riskyOperation()
} catch (e: Exception) {
    BugSplat.postException(e)
}
```

### Per-report attributes

Attributes passed to `postException` are layered over the attributes already registered with the SDK, so a per-report value wins over one with the same key from `init` or `setAttribute`:

```java
Map<String, String> attributes = new HashMap<>();
attributes.put("screen", "checkout");
attributes.put("retryCount", "2");

BugSplat.postException(e, attributes);
```

### Blocking submission

Use `postExceptionBlocking` when you need the result — for example in a background worker that should not exit until the report is uploaded. It returns `false` if the upload failed, the post was rate limited, or the SDK was not initialized. **Do not call it on the main thread.**

```java
boolean reported = BugSplat.postExceptionBlocking(e);
```

### Rate limiting

A caught exception inside a render or game loop can fire every frame, so the SDK drops posts made within **3000ms** of the previous accepted one. Adjust the window, or disable the guard entirely with a value of zero or less:

```java
BugSplat.setExceptionPostIntervalMillis(10_000); // at most one report per 10s
BugSplat.setExceptionPostIntervalMillis(0);      // report every exception
```

### Reporting uncaught exceptions

Native crash reporting (Crashpad, or tombstones on Android 12+) only catches native signals, so a Java exception that reaches the top of the stack is not reported automatically. To capture those, install a default handler that posts the exception before delegating to the previous one:

```java
Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
    // The process is about to die, so block until the report is uploaded
    BugSplat.postExceptionBlocking(throwable);
    if (previous != null) {
        previous.uncaughtException(thread, throwable);
    }
});
```

## ANR Detection 🐌

The BugSplat Android SDK automatically detects and reports Application Not Responding (ANR) events on Android 11+ (API level 30+) using the [`ApplicationExitInfo`](https://developer.android.com/reference/android/app/ApplicationExitInfo) API.

### How It Works

When the system kills your app due to an ANR, the event is recorded by Android. On the next app launch, the SDK queries `ActivityManager.getHistoricalProcessExitReasons()` for new ANRs, reads the system-provided thread dump, and uploads it to BugSplat. ANR reports appear alongside crashes with the **"Android.ANR"** type.

The thread dump includes:
- Full Java stack traces for all threads in the process
- Native stack frames with BuildIds (symbolicated against uploaded `.sym` files)
- Lock contention information (which threads are holding/waiting for locks)

### Configuration

ANR detection is enabled automatically when you call `BugSplat.init()` — no additional configuration needed. The SDK persists the timestamp of the last reported ANR in `SharedPreferences` to avoid duplicate uploads across launches.

### Testing ANR Detection

To test ANR detection, use `BugSplat.hang()` to block the main thread in a native infinite loop:

```java
// Call this on the main thread to trigger an ANR
BugSplat.hang();
```

After calling `BugSplat.hang()`, tap the screen to generate a pending input event — the system will show an ANR dialog after ~5 seconds. Choose "Close app" to kill the process. On the next app launch, the SDK will upload the ANR report to BugSplat.

The resulting thread dump includes a native frame for `jniHang`, which demonstrates end-to-end symbolication when your `.sym` files have been uploaded.

### Supported Versions

ANR detection requires **Android 11+ (API 30+)**. On older Android versions, the `ApplicationExitInfo` API is unavailable and ANR detection is silently disabled.

## User Feedback 💬

BugSplat supports collecting non-crashing user feedback such as bug reports and feature requests. Feedback reports appear in BugSplat alongside crash reports with the "User Feedback" type.

### Posting Feedback

Use `BugSplat.postFeedback` to submit feedback asynchronously, or `BugSplat.postFeedbackBlocking` for synchronous submission. The `database`, `application`, and `version` values are typically loaded from `BuildConfig` (see [Loading config from local.properties](#loading-config-from-localproperties-recommended)).

The `group` is the category the feedback is filed under, such as `Bug`, `Friction`, `Configuration`, `Idea` or `UX (Menus)`. Put the specifics of one report in the description:

```java
// Async (returns immediately, runs on background thread)
BugSplat.postFeedback(
    BuildConfig.BUGSPLAT_DATABASE,
    BuildConfig.BUGSPLAT_APP_NAME,
    BuildConfig.BUGSPLAT_APP_VERSION,
    "Bug",                                  // group (required)
    "The login button does nothing on tap", // description
    "Jane",                                 // user
    "jane@example.com",                     // email
    null                                    // appKey
);

// Blocking (returns true on success)
boolean success = BugSplat.postFeedbackBlocking(
    BuildConfig.BUGSPLAT_DATABASE,
    BuildConfig.BUGSPLAT_APP_NAME,
    BuildConfig.BUGSPLAT_APP_VERSION,
    "Bug", "The login button does nothing on tap",
    "Jane", "jane@example.com", null
);
```

### File Attachments

Pass a list of `File` objects to attach files to the feedback report:

```java
List<File> attachments = new ArrayList<>();
attachments.add(new File(getFilesDir(), "screenshot.png"));
attachments.add(new File(getFilesDir(), "app.log"));

BugSplat.postFeedback(
    BuildConfig.BUGSPLAT_DATABASE,
    BuildConfig.BUGSPLAT_APP_NAME,
    BuildConfig.BUGSPLAT_APP_VERSION,
    "Bug", "The login button does nothing on tap",
    "Jane", "jane@example.com", null,
    attachments
);
```

### Custom Attributes

Attach arbitrary key/value metadata to feedback reports:

```java
Map<String, String> attributes = new HashMap<>();
attributes.put("environment", "production");
attributes.put("user_tier", "premium");

BugSplat.postFeedback(
    BuildConfig.BUGSPLAT_DATABASE,
    BuildConfig.BUGSPLAT_APP_NAME,
    BuildConfig.BUGSPLAT_APP_VERSION,
    "Bug", "The login button does nothing on tap",
    "Jane", "jane@example.com", null,
    null,        // attachments
    attributes
);
```

### Example Feedback Dialog

The example app includes a feedback sheet. See [`FeedbackSheetFragment.java`](example/src/main/java/com/bugsplat/example/FeedbackSheetFragment.java) for the implementation. The sheet collects a group and an optional description, then posts feedback using `BugSplat.postFeedbackBlockingWithResult` on a background thread.

## Sample Applications 🧑‍🏫

### Example App

The repository includes an example app that demonstrates how to use the BugSplat Android SDK. The example app is located in the `example` directory.

To run the example app:

1. Open the project in Android Studio
2. Select "Example App" from the run configuration dropdown in the toolbar
3. Click the run button to build and run the app on your device or emulator

The example app demonstrates:
- Automatically initializing the BugSplat SDK at app startup
- Triggering a crash for testing purposes
- Triggering an ANR (via `BugSplat.hang()`) to test ANR detection and native frame symbolication
- Submitting user feedback via a dialog
- Setting custom attributes via a dialog
- Handling errors during initialization

For more information, see the [Example App README](example/README.md).

## Building Native Dependencies 🔨

The BugSplat Android SDK includes prebuilt native libraries, but you can also build them from source with 16KB page size support.

### Prerequisites

- **Android NDK 28.2.13676358** or higher (recommended for 16KB page size support)
- **depot_tools** (for building Crashpad) - [Installation guide](https://commondatastorage.googleapis.com/chrome-infra-docs/flat/depot_tools/docs/html/depot_tools_tutorial.html)
- **CMake** and **Ninja**

### NDK 28+ Setup (Required for Crashpad)

NDK 28 removed the legacy standalone toolchain binaries that Crashpad's build system expects (e.g., `aarch64-linux-android-ar`). You need to create symlinks to the LLVM equivalents:

```bash
cd $ANDROID_NDK/toolchains/llvm/prebuilt/darwin-x86_64/bin  # or linux-x86_64 on Linux

# Create symlinks for aarch64 (arm64-v8a)
ln -sf llvm-ar aarch64-linux-android-ar
ln -sf llvm-nm aarch64-linux-android-nm
ln -sf llvm-strip aarch64-linux-android-strip
ln -sf llvm-objcopy aarch64-linux-android-objcopy
ln -sf llvm-ranlib aarch64-linux-android-ranlib
ln -sf llvm-readelf aarch64-linux-android-readelf

# Create symlinks for arm (armeabi-v7a)
ln -sf llvm-ar arm-linux-androideabi-ar
ln -sf llvm-nm arm-linux-androideabi-nm
ln -sf llvm-strip arm-linux-androideabi-strip
ln -sf llvm-objcopy arm-linux-androideabi-objcopy
ln -sf llvm-ranlib arm-linux-androideabi-ranlib
ln -sf llvm-readelf arm-linux-androideabi-readelf

# Create symlinks for x86_64
ln -sf llvm-ar x86_64-linux-android-ar
ln -sf llvm-nm x86_64-linux-android-nm
ln -sf llvm-strip x86_64-linux-android-strip
ln -sf llvm-objcopy x86_64-linux-android-objcopy
ln -sf llvm-ranlib x86_64-linux-android-ranlib
ln -sf llvm-readelf x86_64-linux-android-readelf
```

### Building from Source

1. **Clone with submodules:**
   ```bash
   git clone --recurse-submodules https://github.com/BugSplat-Git/bugsplat-android
   cd bugsplat-android
   ```

2. **Set environment variables (optional):**
   ```bash
   # If your NDK is in a non-standard location
   export ANDROID_NDK="/path/to/your/ndk"
   
   # If depot_tools is in a non-standard location
   export DEPOT_TOOLS="/path/to/depot_tools"
   ```

3. **Run the build script:**
   ```bash
   ./scripts/build-all.sh
   ```

   Or build components individually:
   ```bash
   ./scripts/build-libcurl.sh   # Build libcurl with BoringSSL
   ./scripts/build-crashpad.sh  # Build Crashpad
   ```

### What Gets Built

The build scripts compile the following with 16KB page size alignment:

- **libcurl** - HTTP client library (with BoringSSL for TLS)
- **Crashpad** - Crash reporting framework
  - `libcrashpad_handler.so` - Crash handler process
  - `libclient.a` - Client library for crash capture
  - `libcommon.a` - Common utilities
  - `libutil.a` - Utility functions
  - `libbase.a` - Base library (from mini_chromium)

All libraries are built for:
- `arm64-v8a`
- `armeabi-v7a`
- `x86_64`

### 16KB Page Size Configuration

The build uses these flags for 16KB page size compatibility:

```gn
# In crashpad args.gn
extra_ldflags = "-static-libstdc++ -Wl,-z,max-page-size=16384"
```

```cmake
# In libcurl CMake
-DCMAKE_SHARED_LINKER_FLAGS="-Wl,-z,max-page-size=16384"
```

## Building the Release AAR 📦

To build the BugSplat Android SDK as a release AAR file:

1. **Navigate to the project directory:**
   ```bash
   cd bugsplat-android
   ```

2. **Build the release AAR:**
   ```bash
   ./gradlew app:assembleRelease
   ```

   Or to build only the AAR bundle:
   ```bash
   ./gradlew app:bundleReleaseAar
   ```

3. **Find the output:**
   
   The AAR file will be located at:
   ```
   app/build/outputs/aar/bugsplat-android-release.aar
   ```

### Build Variants

You can also build the debug variant:
```bash
./gradlew app:assembleDebug
# Output: app/build/outputs/aar/bugsplat-android-debug.aar
```

Or build all variants at once:
```bash
./gradlew app:assemble
```

## Contributing 🤝

BugSplat is an open-source project, and we welcome contributions from the community. Please create an issue or open a pull request if you have a suggestion or need additional help.
