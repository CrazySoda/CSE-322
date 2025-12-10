package server;

import java.util.*;

public class MessageManager {

    // IN-MEMORY UNREAD MESSAGES
    // inbox[user] = list of messages
    private static final Map<String, List<String>> inbox = new HashMap<>();

    // SEND MESSAGE TO USER
    // Stored even if user is offline.
    public static synchronized void sendMessage(String username, String message) {
        inbox.computeIfAbsent(username, k -> new ArrayList<>());
        inbox.get(username).add(message);
    }

    // RETRIEVE & CLEAR USER MESSAGES
    public static synchronized List<String> getMessages(String username) {
        List<String> msgs = inbox.getOrDefault(username, new ArrayList<>());
        inbox.put(username, new ArrayList<>()); // clear after reading
        return msgs;
    }
}
