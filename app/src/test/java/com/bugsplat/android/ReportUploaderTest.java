package com.bugsplat.android;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;

import static org.junit.Assert.*;

public class ReportUploaderTest {

    // ---- zip tests ----

    @Test
    public void zip_skipsAttachmentsWithATakenName() throws IOException {
        java.io.File dirA = java.nio.file.Files.createTempDirectory("a").toFile();
        java.io.File dirB = java.nio.file.Files.createTempDirectory("b").toFile();
        java.io.File log = new java.io.File(dirA, "log.txt");
        java.io.File otherLog = new java.io.File(dirB, "log.txt");
        java.io.File sameAsEntry = new java.io.File(dirB, "stack.jdmp");
        for (java.io.File f : new java.io.File[]{log, otherLog, sameAsEntry}) {
            java.nio.file.Files.write(f.toPath(), f.getPath().getBytes(StandardCharsets.UTF_8));
        }

        byte[] zipped = ReportUploader.zip("stack.jdmp", "trace".getBytes(StandardCharsets.UTF_8),
                java.util.Arrays.asList(log, otherLog, sameAsEntry));

        java.util.List<String> names = new java.util.ArrayList<>();
        java.util.Map<String, String> contents = new java.util.HashMap<>();
        ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zipped));
        for (ZipEntry e = zis.getNextEntry(); e != null; e = zis.getNextEntry()) {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buffer = new byte[1024];
            for (int n; (n = zis.read(buffer)) != -1; ) {
                baos.write(buffer, 0, n);
            }
            names.add(e.getName());
            contents.put(e.getName(), baos.toString("UTF-8"));
        }
        assertEquals(java.util.Arrays.asList("stack.jdmp", "log.txt"), names);
        assertEquals("trace", contents.get("stack.jdmp"));
        assertEquals(log.getPath(), contents.get("log.txt"));
    }

    @Test
    public void zip_producesValidSingleEntryZip() throws IOException {
        String content = "hello world";
        byte[] zipped = ReportUploader.zip("test.txt", content.getBytes(StandardCharsets.UTF_8));

        assertNotNull(zipped);
        assertTrue(zipped.length > 0);

        ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zipped));
        ZipEntry entry = zis.getNextEntry();
        assertNotNull(entry);
        assertEquals("test.txt", entry.getName());

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buffer = new byte[1024];
        int len;
        while ((len = zis.read(buffer)) != -1) {
            baos.write(buffer, 0, len);
        }
        assertEquals(content, new String(baos.toByteArray(), StandardCharsets.UTF_8));

        assertNull(zis.getNextEntry());
        zis.close();
    }

    @Test
    public void zip_handlesEmptyInput() throws IOException {
        byte[] zipped = ReportUploader.zip("empty.txt", new byte[0]);

        ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zipped));
        ZipEntry entry = zis.getNextEntry();
        assertNotNull(entry);
        assertEquals("empty.txt", entry.getName());
        zis.close();
    }

    // ---- md5Hex tests ----

    @Test
    public void md5Hex_returnsCorrectHashForKnownInput() {
        String hash = ReportUploader.md5Hex("hello world".getBytes(StandardCharsets.UTF_8));
        assertEquals("5eb63bbbe01eeed093cb22bb8f5acdc3", hash);
    }

    @Test
    public void md5Hex_returnsCorrectHashForEmptyInput() {
        assertEquals("d41d8cd98f00b204e9800998ecf8427e", ReportUploader.md5Hex(new byte[0]));
    }

    @Test
    public void md5Hex_returns32CharLowercaseHex() {
        String hash = ReportUploader.md5Hex("test data".getBytes(StandardCharsets.UTF_8));
        assertEquals(32, hash.length());
        assertTrue(hash.matches("[0-9a-f]+"));
    }

    // ---- readBody tests ----

    @Test
    public void readBody_readsInputStream() throws IOException {
        String content = "response body content";
        InputStream stream = new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8));
        assertEquals(content, ReportUploader.readBody(stream));
    }

    @Test
    public void readBody_returnsEmptyForNullStream() throws IOException {
        assertEquals("", ReportUploader.readBody(null));
    }

    @Test
    public void readBody_handlesEmptyStream() throws IOException {
        assertEquals("", ReportUploader.readBody(new ByteArrayInputStream(new byte[0])));
    }

    // ---- 3-step upload integration tests ----

    private MockWebServer server;

    @Before
    public void setUp() throws IOException {
        server = new MockWebServer();
        server.start();
    }

    @After
    public void tearDown() throws IOException {
        server.shutdown();
    }

    private CommitOptions anrOptions() {
        return new CommitOptions().crashType("Android.ANR").crashTypeId(37);
    }

    private byte[] sampleZip() throws IOException {
        return ReportUploader.zip("test.txt", "test content".getBytes(StandardCharsets.UTF_8));
    }

    @Test
    public void upload_performsThreeStepFlow() throws Exception {
        String presignedUrl = server.url("/s3-upload").toString();

        server.enqueue(new MockResponse()
                .setResponseCode(200)
                .setBody("{\"url\": \"" + presignedUrl + "\"}"));
        server.enqueue(new MockResponse().setResponseCode(200));
        server.enqueue(new MockResponse().setResponseCode(200));

        ReportUploader uploader = new TestableReportUploader("testdb", "testapp", "1.0.0", server);
        boolean result = uploader.upload(sampleZip(), anrOptions());

        assertTrue("upload should succeed", result);
        assertEquals(3, server.getRequestCount());

        // Step 1
        RecordedRequest req1 = server.takeRequest();
        assertEquals("GET", req1.getMethod());
        assertTrue(req1.getPath().contains("getCrashUploadUrl"));
        assertTrue(req1.getPath().contains("database=testdb"));
        assertTrue(req1.getPath().contains("appName=testapp"));
        assertTrue(req1.getPath().contains("appVersion=1.0.0"));

        // Step 2
        RecordedRequest req2 = server.takeRequest();
        assertEquals("PUT", req2.getMethod());
        assertEquals("application/octet-stream", req2.getHeader("Content-Type"));

        // Step 3
        RecordedRequest req3 = server.takeRequest();
        assertEquals("POST", req3.getMethod());
        assertTrue(req3.getPath().contains("commitS3CrashUpload"));
        String commitBody = req3.getBody().readUtf8();
        assertTrue(commitBody.contains("testdb"));
        assertTrue(commitBody.contains("testapp"));
        assertTrue(commitBody.contains("1.0.0"));
        assertTrue(commitBody.contains("Android.ANR"));
        assertTrue(commitBody.contains("37"));
        assertTrue("should use s3Key (capital K)", commitBody.contains("name=\"s3Key\""));
        assertTrue(commitBody.contains("name=\"md5\""));
    }

    @Test
    public void upload_returnsFalseWhenGetUrlFails() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(500));
        ReportUploader uploader = new TestableReportUploader("testdb", "testapp", "1.0.0", server);
        assertFalse(uploader.upload(sampleZip(), anrOptions()));
        assertEquals(1, server.getRequestCount());
    }

    @Test
    public void upload_returnsFalseWhenRateLimited() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(429));
        ReportUploader uploader = new TestableReportUploader("testdb", "testapp", "1.0.0", server);
        assertFalse(uploader.upload(sampleZip(), anrOptions()));
    }

    @Test
    public void upload_returnsFalseWhenS3PutFails() throws Exception {
        String presignedUrl = server.url("/s3-upload").toString();
        server.enqueue(new MockResponse().setResponseCode(200)
                .setBody("{\"url\": \"" + presignedUrl + "\"}"));
        server.enqueue(new MockResponse().setResponseCode(403));

        ReportUploader uploader = new TestableReportUploader("testdb", "testapp", "1.0.0", server);
        assertFalse(uploader.upload(sampleZip(), anrOptions()));
        assertEquals(2, server.getRequestCount());
    }

    @Test
    public void upload_returnsFalseWhenCommitFails() throws Exception {
        String presignedUrl = server.url("/s3-upload").toString();
        server.enqueue(new MockResponse().setResponseCode(200)
                .setBody("{\"url\": \"" + presignedUrl + "\"}"));
        server.enqueue(new MockResponse().setResponseCode(200));
        server.enqueue(new MockResponse().setResponseCode(500));

        ReportUploader uploader = new TestableReportUploader("testdb", "testapp", "1.0.0", server);
        assertFalse(uploader.upload(sampleZip(), anrOptions()));
        assertEquals(3, server.getRequestCount());
    }

    @Test
    public void upload_includesAllCommitOptionsFields() throws Exception {
        String presignedUrl = server.url("/s3-upload").toString();
        server.enqueue(new MockResponse().setResponseCode(200)
                .setBody("{\"url\": \"" + presignedUrl + "\"}"));
        server.enqueue(new MockResponse().setResponseCode(200));
        server.enqueue(new MockResponse().setResponseCode(200));

        Map<String, String> attrs = new LinkedHashMap<>();
        attrs.put("env", "prod");

        CommitOptions options = new CommitOptions()
                .crashType("User.Feedback")
                .crashTypeId(36)
                .user("alice")
                .email("alice@test.com")
                .appKey("key123")
                .description("bug desc")
                .notes("build 42")
                .attributes(attrs);

        ReportUploader uploader = new TestableReportUploader("testdb", "testapp", "1.0.0", server);
        assertTrue(uploader.upload(sampleZip(), options));

        server.takeRequest();
        server.takeRequest();
        RecordedRequest commitRequest = server.takeRequest();
        String body = commitRequest.getBody().readUtf8();

        assertTrue(body.contains("name=\"user\""));
        assertTrue(body.contains("alice"));
        assertTrue(body.contains("name=\"email\""));
        assertTrue(body.contains("alice@test.com"));
        assertTrue(body.contains("name=\"appKey\""));
        assertTrue(body.contains("key123"));
        assertTrue(body.contains("name=\"description\""));
        assertTrue(body.contains("bug desc"));
        assertTrue(body.contains("name=\"notes\""));
        assertTrue(body.contains("build 42"));
        assertTrue(body.contains("name=\"attributes\""));
        assertTrue("attributes should be JSON-encoded", body.contains("\"env\":\"prod\""));
    }

    private String commitBody(CommitOptions options) throws Exception {
        enqueueFlowWithCommitBody("{}");
        ReportUploader uploader = new TestableReportUploader("testdb", "testapp", "1.0.0", server);
        assertTrue(uploader.upload(sampleZip(), options));
        server.takeRequest();
        server.takeRequest();
        return server.takeRequest().getBody().readUtf8();
    }

    @Test
    public void upload_sendsEnvironmentBesideAnAttributeOfTheSameName() throws Exception {
        String body = commitBody(new CommitOptions()
                .environment("Android 14 (UQ1A.240205.002) arm64-v8a")
                .attributes(java.util.Collections.singletonMap("environment", "production")));

        assertTrue(body.contains(
                "name=\"environment\"\r\n\r\nAndroid 14 (UQ1A.240205.002) arm64-v8a\r\n"));
        assertTrue(body.contains("{\"environment\":\"production\"}"));
    }

    @Test
    public void upload_omitsAnUnknownEnvironment() throws Exception {
        String body = commitBody(new CommitOptions().environment(null));

        assertFalse(body.contains("name=\"environment\""));
    }

    @Test
    public void upload_rejectsEmptyPayload() throws Exception {
        ReportUploader uploader = new TestableReportUploader("testdb", "testapp", "1.0.0", server);
        try {
            uploader.upload(new byte[0], anrOptions());
            fail("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // expected
        }
    }

    // ---- uploadWithResult / commit-response parsing tests ----

    /** Enqueue the 3-step flow with a custom commit (step 3) response body. */
    private void enqueueFlowWithCommitBody(String commitBody) {
        String presignedUrl = server.url("/s3-upload").toString();
        server.enqueue(new MockResponse().setResponseCode(200)
                .setBody("{\"url\": \"" + presignedUrl + "\"}"));
        server.enqueue(new MockResponse().setResponseCode(200));
        server.enqueue(new MockResponse().setResponseCode(200).setBody(commitBody));
    }

    @Test
    public void uploadWithResult_parsesCrashIdAndInfoUrl() throws Exception {
        enqueueFlowWithCommitBody("{\"status\":\"success\",\"crashId\":7733,\"stackKeyId\":5555,"
                + "\"messageId\":12345,\"infoUrl\":\"https://app.bugsplat.com/browse/crashInfo.php?id=7733\"}");

        ReportUploader uploader = new TestableReportUploader("testdb", "testapp", "1.0.0", server);
        UploadResult result = uploader.uploadWithResult(sampleZip(), anrOptions());

        assertTrue("upload should succeed", result.success);
        assertEquals(Integer.valueOf(7733), result.crashId);
        assertEquals("https://app.bugsplat.com/browse/crashInfo.php?id=7733", result.infoUrl);
    }

    @Test
    public void uploadWithResult_succeedsWithNullsWhenCommitBodyNotJson() throws Exception {
        enqueueFlowWithCommitBody("OK");

        ReportUploader uploader = new TestableReportUploader("testdb", "testapp", "1.0.0", server);
        UploadResult result = uploader.uploadWithResult(sampleZip(), anrOptions());

        assertTrue("upload still succeeds when body is not JSON", result.success);
        assertNull(result.crashId);
        assertNull(result.infoUrl);
    }

    @Test
    public void uploadWithResult_succeedsWithNullsWhenCommitBodyEmpty() throws Exception {
        enqueueFlowWithCommitBody("");

        ReportUploader uploader = new TestableReportUploader("testdb", "testapp", "1.0.0", server);
        UploadResult result = uploader.uploadWithResult(sampleZip(), anrOptions());

        assertTrue(result.success);
        assertNull(result.crashId);
        assertNull(result.infoUrl);
    }

    @Test
    public void uploadWithResult_returnsFailureOnCommit4xx() throws Exception {
        String presignedUrl = server.url("/s3-upload").toString();
        server.enqueue(new MockResponse().setResponseCode(200)
                .setBody("{\"url\": \"" + presignedUrl + "\"}"));
        server.enqueue(new MockResponse().setResponseCode(200));
        server.enqueue(new MockResponse().setResponseCode(400));

        ReportUploader uploader = new TestableReportUploader("testdb", "testapp", "1.0.0", server);
        UploadResult result = uploader.uploadWithResult(sampleZip(), anrOptions());

        assertFalse(result.success);
        assertNull(result.crashId);
        assertNull(result.infoUrl);
    }

    @Test
    public void upload_booleanOverloadStillReturnsTrueOnSuccess() throws Exception {
        enqueueFlowWithCommitBody("{\"status\":\"success\",\"crashId\":1}");
        ReportUploader uploader = new TestableReportUploader("testdb", "testapp", "1.0.0", server);
        assertTrue("boolean upload() delegates to uploadWithResult()",
                uploader.upload(sampleZip(), anrOptions()));
    }

    /**
     * Test subclass that routes all HTTP calls to the MockWebServer.
     */
    static class TestableReportUploader extends ReportUploader {
        private final String baseUrl;

        TestableReportUploader(String database, String application, String version, MockWebServer server) {
            super(database, application, version);
            // MockWebServer's server.url("").toString() ends with a "/"; strip
            // it so URL joining in ReportUploader produces clean paths.
            String url = server.url("").toString();
            this.baseUrl = url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
        }

        @Override
        String getBaseUrl() {
            return baseUrl;
        }
    }
}
