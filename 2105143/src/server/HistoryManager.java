package server;

import java.util.*;

public class HistoryManager {

    private static final Map<String, List<String>> uploadHistory = new HashMap<>();
    private static final Map<String, List<String>> downloadHistory = new HashMap<>();

    // record upload event
    public static synchronized void recordUpload(String username, String filename) {
        uploadHistory.computeIfAbsent(username, k -> new ArrayList<>());
        uploadHistory.get(username).add(timestamp() + " UPLOADED: " + filename);
    }

    // record download event
    public static synchronized void recordDownload(String username, String owner, String filename) {
        downloadHistory.computeIfAbsent(username, k -> new ArrayList<>());
        downloadHistory.get(username).add(timestamp() + " DOWNLOADED: " + owner + "/" + filename);
    }

    public static synchronized List<String> getUploadHistory(String username) {
        return uploadHistory.getOrDefault(username, new ArrayList<>());
    }

    public static synchronized List<String> getDownloadHistory(String username) {
        return downloadHistory.getOrDefault(username, new ArrayList<>());
    }

    private static String timestamp() {
        return "[" + new Date().toString() + "]";
    }
}
