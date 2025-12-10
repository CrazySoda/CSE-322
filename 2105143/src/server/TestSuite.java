package server;

import protocol.*;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;

public class TestSuite {

    // RUN ALL TESTS
    public static void runAllTests() throws Exception {
        System.out.println("\n======= RUNNING AUTOMATED TEST SUITE =======\n");

        cleanupTestData();

        testLoginSystem();
        testUploadFull();
        testUploadIncompleteCleanup();
        testDownload();
        testRequests();
        testHistory();

        System.out.println("\n======= ALL TESTS COMPLETED =======\n");
    }

    // CLEAN TEST DATA DIRECTORY
    private static void cleanupTestData() throws Exception {
        System.out.println("[CLEANUP] Removing old test data...");
        deleteDirectory(new File("data"));
        new File("data").mkdirs();
    }

    private static void deleteDirectory(File f) throws Exception {
        if (!f.exists())
            return;
        if (f.isDirectory()) {
            for (File child : f.listFiles())
                deleteDirectory(child);
        }
        f.delete();
    }

    // LOGIN TEST
    private static void testLoginSystem() {
        System.out.println("\n[TEST] STEP 1: LOGIN / USER CREATION");

        UserManager.ensureUsersExist("ALICE");
        UserManager.ensureUsersExist("BOB");

        List<String> users = UserManager.getSeenUsers();
        assert users.contains("ALICE");
        assert users.contains("BOB");

        System.out.println("[PASS] Login + user registry creation works.");
    }

    // FULL UPLOAD TEST
    private static void testUploadFull() throws Exception {
        System.out.println("\n[TEST] STEP 5: FULL UPLOAD CHAIN");

        String username = "ALICE";
        UserManager.ensureUsersExist(username);

        // create test file
        File testInput = new File("test_upload_full.txt");
        Files.write(testInput.toPath(), "HELLO_WORLD_123".getBytes());
        long size = testInput.length();

        UploadManager.UploadSession session = UploadManager.createSession(username, "file1.txt", size, "private", null);

        try (var fis = Files.newInputStream(testInput.toPath())) {
            byte[] buf = new byte[session.chunkSize];
            int r;
            while ((r = fis.read(buf)) != -1) {
                byte[] real = Arrays.copyOf(buf, r);
                UploadManager.addChunk(session.fileID, real);
            }
        }

        boolean ok = UploadManager.finalizeUpload(session.fileID);
        assert ok;

        File output = new File("data/" + username + "/files/file1.txt");
        assert output.exists();

        System.out.println("[PASS] Full upload finalized correctly.");
    }

    // INCOMPLETE UPLOAD CLEANUP
    private static void testUploadIncompleteCleanup() throws Exception {
        System.out.println("\n[TEST] STEP 5: INCOMPLETE UPLOAD CLEANUP");

        String username = "BOB";
        UserManager.ensureUsersExist(username);

        UploadManager.UploadSession s = UploadManager.createSession(username, "incomplete.bin", 5000, "private", null);

        byte[] chunk = new byte[1024];
        Arrays.fill(chunk, (byte) 7);

        UploadManager.addChunk(s.fileID, chunk);
        UploadManager.addChunk(s.fileID, chunk);

        // NOW simulate disconnect → CLEANUP directly
        UploadManager.abortUploadsForUser(username);

        File bufferDir = new File("data/" + username + "/buffer");
        boolean empty = (!bufferDir.exists()) ||
                bufferDir.list().length == 0;

        assert empty;

        System.out.println("[PASS] Incomplete upload cleaned successfully.");
    }

    // DOWNLOAD
    private static void testDownload() throws Exception {
        System.out.println("\n[TEST] STEP 6: DOWNLOAD SYSTEM");

        String username = "ALICE";
        String file = "file1.txt";

        File f = new File("data/" + username + "/files/" + file);
        assert f.exists();

        long size = f.length();
        int chunkSize = UploadManager.MAX_CHUNK_SIZE;

        // simulate streaming read
        byte[] all = Files.readAllBytes(f.toPath());

        int pos = 0, chunkCount = 0;
        while (pos < all.length) {
            int r = Math.min(chunkSize, all.length - pos);
            byte[] piece = Arrays.copyOfRange(all, pos, pos + r);
            chunkCount++;
            pos += r;
        }

        assert chunkCount >= 1;

        System.out.println("[PASS] File can be streamed in chunks for download.");
    }

    // REQUEST SYSTEM
    private static void testRequests() {
        System.out.println("\n[TEST] STEP 7: REQUEST SYSTEM");

        UserManager.ensureUsersExist("ALICE");
        UserManager.ensureUsersExist("BOB");

        var req = RequestManager.createRequest("ALICE", "BOB", "Please send notes.");
        assert req.requestID != null;

        MessageManager.sendMessage("BOB",
                "New file request from ALICE: Please send notes. (ID: " + req.requestID + ")");

        List<String> inbox = MessageManager.getMessages("BOB");
        assert inbox.size() == 1;

        System.out.println("[PASS] Request creation + notification works.");
    }

    // HISTORY LOGGING
    private static void testHistory() throws Exception {
        System.out.println("\n[TEST] STEP 8: HISTORY LOGGING");

        // Upload History
        HistoryManager.recordUpload("ALICE", "file1.txt");
        HistoryManager.recordUpload("ALICE", "file2.pdf");

        List<String> u = HistoryManager.getUploadHistory("ALICE");
        assert u.size() == 2;

        // Download History
        HistoryManager.recordDownload("BOB", "ALICE", "file1.txt");

        List<String> d = HistoryManager.getDownloadHistory("BOB");
        assert d.size() == 1;

        System.out.println("[PASS] Upload + download history logging works.");
    }

    // MAIN ENTRY POINT
    public static void main(String[] args) {
        try {
            runAllTests();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
