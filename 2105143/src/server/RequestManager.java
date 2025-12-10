package server;

import java.util.*;

public class RequestManager {

    // REQUEST MODEL
    public static class Request {
        public String requestID;
        public String requester; // who made the request
        public String recipient; // username or "ALL"
        public String description;
    }

    // REQUEST STORAGE
    private static final Map<String, Request> requestMap = new HashMap<>();
    private static final Random random = new Random();

    // GENERATE UNIQUE REQUEST ID
    public static String generateRequestID() {
        return "REQ_" + System.currentTimeMillis() + "_" + random.nextInt(9999);
    }

    // CREATE A NEW REQUEST
    public static synchronized Request createRequest(String requester,
            String recipient,
            String description) {

        Request r = new Request();
        r.requestID = generateRequestID();
        r.requester = requester;
        r.recipient = recipient;
        r.description = description;

        requestMap.put(r.requestID, r);
        return r;
    }

    // LOOK UP EXISTING REQUEST BY ID
    public static synchronized Request getRequest(String requestID) {
        return requestMap.get(requestID);
    }
}
