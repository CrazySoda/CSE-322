package server;

import java.io.*;
import java.util.*;
import java.nio.file.Files;

public class UploadManager {

    // GLOBAL CONSTANTS
    public static final long MAX_BUFFER_SIZE = 10_000_000; // 10 MB
    public static final int MIN_CHUNK_SIZE = 1024; // 1 KB
    public static final int MAX_CHUNK_SIZE = 4096; // 4 KB

    // UPLOAD SESSION MODEL
    public static class UploadSession {
        public String accessMode;
        public String requestID = null;

        public String username;
        public String filename;

        public long declaredSize;
        public long receivedSize = 0;

        public String fileID;
        public int chunkSize;

        public List<File> chunks = new ArrayList<>();
    }

    private static final Random random = new Random();
    private static Map<String, UploadSession> activeUploads = new HashMap<>();

    // UTILITY FUNCTIONS
    public static String generateFileID() {
        return "FILE_" + System.currentTimeMillis() + "_" + random.nextInt(9999);
    }

    public static int randomChunkSize() {
        return MIN_CHUNK_SIZE + random.nextInt(MAX_CHUNK_SIZE - MIN_CHUNK_SIZE);
    }

    // CREATE NEW UPLOAD SESSION
    public static UploadSession createSession(String username,
            String filename,
            long size,
            String access,
            String requestID) {

        UploadSession session = new UploadSession();
        session.username = username;
        session.filename = filename;
        session.declaredSize = size;

        session.accessMode = access;
        session.requestID = requestID; // may be null

        session.fileID = generateFileID();
        session.chunkSize = randomChunkSize();

        activeUploads.put(session.fileID, session);
        return session;
    }

    public static UploadSession getSession(String fileID) {
        return activeUploads.get(fileID);
    }

    // ADD INCOMING UPLOAD CHUNK
    public static void addChunk(String fileID, byte[] data) throws IOException {

        UploadSession session = activeUploads.get(fileID);
        if (session == null) {
            throw new IllegalStateException("Invalid fileID: " + fileID);
        }

        File tempDir = new File("data/" + session.username + "/buffer");
        if (!tempDir.exists())
            tempDir.mkdirs();

        File chunkFile = new File(tempDir, fileID + "_" + session.chunks.size() + ".tmp");

        try (FileOutputStream fos = new FileOutputStream(chunkFile)) {
            fos.write(data);
        }

        session.chunks.add(chunkFile);
        session.receivedSize += data.length;
    }

    // DELETE TEMPORARY CHUNK FILES
    public static void deleteChunks(UploadSession session) {
        for (File file : session.chunks) {
            if (file.exists())
                file.delete();
        }
    }

    //AbortUpload
    public static synchronized void abortUploadsForUser(String username) {
        List<String> toRemove = new ArrayList<>();

        for (Map.Entry<String, UploadSession> entry : activeUploads.entrySet()) {
            UploadSession session = entry.getValue();

            if (session.username.equals(username)) {
                System.out.println("[CLEANUP] Aborting incomplete upload: " + session.fileID);

                // delete chunk files
                deleteChunks(session);

                // mark for removal
                toRemove.add(entry.getKey());
            }
        }

        // remove from active uploads
        for (String id : toRemove) {
            activeUploads.remove(id);
        }
    }

    // FINALIZE UPLOAD
    // - Merge chunks
    // - Write file
    // - Write metadata
    // - Handle requestID (auto public + notify requester)
    public static boolean finalizeUpload(String fileID) throws IOException {

        UploadSession session = activeUploads.get(fileID);
        if (session == null)
            return false;

        // incomplete upload
        if (session.receivedSize != session.declaredSize) {
            deleteChunks(session);
            activeUploads.remove(fileID);
            return false;
        }

        // create file output dir
        File outDir = new File("data/" + session.username + "/files");
        if (!outDir.exists())
            outDir.mkdirs();

        // final file
        File outputFile = new File(outDir, session.filename);

        try (FileOutputStream fos = new FileOutputStream(outputFile)) {
            for (File chunk : session.chunks) {
                Files.copy(chunk.toPath(), fos);
            }
        }

        // METADATA DIRECTORY
        File metaDir = new File("data/" + session.username + "/meta");
        if (!metaDir.exists())
            metaDir.mkdirs();

        File meta = new File(metaDir, session.filename + ".meta");

        // --- Write initial access mode ---
        try (FileWriter fw = new FileWriter(meta)) {
            fw.write("access: " + session.accessMode + "\n");
        }

        // FILE UPLOADED FOR A REQUEST
        if (session.requestID != null) {

            // Force file to be PUBLIC
            session.accessMode = "public";

            // rewrite metadata
            try (FileWriter fw2 = new FileWriter(meta)) {
                fw2.write("access: public\n");
            }

            // Notify requester
            RequestManager.Request req = RequestManager.getRequest(session.requestID);
            if (req != null) {
                String msg = "File uploaded for your request (" +
                        session.requestID + "): " + session.filename;

                MessageManager.sendMessage(req.requester, msg);
            }
        }

        // cleanup
        deleteChunks(session);
        activeUploads.remove(fileID);

        return true;
    }

    

}
