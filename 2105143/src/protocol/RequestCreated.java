package protocol;

public class RequestCreated implements Packet {
    public String requestID;
    public String message;

    public RequestCreated() {}

    public RequestCreated(String requestID, String message) {
        this.requestID = requestID;
        this.message = message;
    }
}
