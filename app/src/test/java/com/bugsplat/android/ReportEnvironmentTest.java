package com.bugsplat.android;

import org.junit.Test;

import static org.junit.Assert.*;

public class ReportEnvironmentTest {

    private static final String FINGERPRINT =
            "Build fingerprint: 'google/husky/husky:14/UQ1A.240205.002/11224170:user/release-keys'\n";

    private static String trace(String fingerprintLine, String abiLine) {
        return "\n----- pid 4321 at 2026-12-18 12:00:00.000000000-0500 -----\n"
                + "Cmd line: com.example.app\n"
                + fingerprintLine
                + abiLine
                + "Build type: optimized\n"
                + "\"main\" prio=5 tid=1 Native\n";
    }

    @Test
    public void format_namesReleaseBuildAndAbi() {
        assertEquals("Android 15 (AP31.240617.009) arm64-v8a",
                ReportEnvironment.format("15", "AP31.240617.009", "arm64-v8a"));
    }

    @Test
    public void format_leavesOutAnUnknownBuild() {
        assertEquals("Android 15 x86_64", ReportEnvironment.format("15", null, "x86_64"));
    }

    @Test
    public void format_isNullWithoutAReleaseOrAbi() {
        assertNull(ReportEnvironment.format(null, "AP31.240617.009", "arm64-v8a"));
        assertNull(ReportEnvironment.format("15", "AP31.240617.009", ""));
    }

    @Test
    public void current_isNullWhenTheSystemValuesAreMissing() {
        assertNull(ReportEnvironment.current());
    }

    @Test
    public void fromAnrTrace_readsTheSystemTheTraceWasWrittenOn() {
        assertEquals("Android 14 (UQ1A.240205.002) arm64-v8a",
                ReportEnvironment.fromAnrTrace(trace(FINGERPRINT, "ABI: 'arm64'\n")));
    }

    @Test
    public void fromAnrTrace_namesTheAbiOfA32BitProcess() {
        assertEquals("Android 14 (UQ1A.240205.002) armeabi-v7a",
                ReportEnvironment.fromAnrTrace(trace(FINGERPRINT, "ABI: 'arm'\n")));
    }

    @Test
    public void fromAnrTrace_isNullWhenTheHeaderIsIncomplete() {
        assertNull(ReportEnvironment.fromAnrTrace(trace("", "ABI: 'arm64'\n")));
        assertNull(ReportEnvironment.fromAnrTrace(trace(FINGERPRINT, "")));
        assertNull(ReportEnvironment.fromAnrTrace(trace("Build fingerprint: 'unknown'\n", "ABI: 'arm64'\n")));
    }
}
