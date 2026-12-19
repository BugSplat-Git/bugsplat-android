package com.bugsplat.android;

import android.os.Build;
import android.os.Process;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The OS version, build and ABI a report was captured on, such as
 * {@code Android 15 (AP31.240617.009) arm64-v8a}, sent as the report's {@code environment}.
 * Null when it can't be determined, and then not sent.
 */
final class ReportEnvironment {
    // brand/product/device:release/id/incremental:type/tags
    private static final Pattern ANR_FINGERPRINT =
            Pattern.compile("^Build fingerprint: '[^:'\\n]*:([^/'\\n]+)/([^/'\\n]+)/", Pattern.MULTILINE);
    private static final Pattern ANR_ABI = Pattern.compile("^ABI: '([^'\\n]+)'", Pattern.MULTILINE);

    private ReportEnvironment() {
    }

    /** The environment of this process. */
    static String current() {
        try {
            // SUPPORTED_ABIS lists the device's ABIs, which for a 32-bit process on a 64-bit
            // device does not start with the process's own.
            String[] abis = Process.is64Bit() ? Build.SUPPORTED_64_BIT_ABIS : Build.SUPPORTED_32_BIT_ABIS;
            return format(Build.VERSION.RELEASE, Build.ID, abis[0]);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /**
     * The environment of the process that wrote an ANR trace. It is read from the trace's header
     * because the OS may have been updated since.
     */
    static String fromAnrTrace(String trace) {
        Matcher fingerprint = ANR_FINGERPRINT.matcher(trace);
        Matcher abi = ANR_ABI.matcher(trace);
        if (!fingerprint.find() || !abi.find()) {
            return null;
        }
        return format(fingerprint.group(1), fingerprint.group(2), abiName(abi.group(1)));
    }

    static String format(String release, String buildId, String abi) {
        if (isUnknown(release) || isUnknown(abi)) {
            return null;
        }
        String build = isUnknown(buildId) ? "" : " (" + buildId + ")";
        return "Android " + release + build + " " + abi;
    }

    private static boolean isUnknown(String value) {
        return value == null || value.isEmpty() || Build.UNKNOWN.equals(value);
    }

    /** The trace names the instruction set; the 64-bit and 32-bit ARM ABIs are spelled differently. */
    private static String abiName(String instructionSet) {
        switch (instructionSet) {
            case "arm64":
                return "arm64-v8a";
            case "arm":
                return "armeabi-v7a";
            default:
                return instructionSet;
        }
    }
}
