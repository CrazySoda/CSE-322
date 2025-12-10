package protocol;

public class UploadRequest implements Packet {
    public String filename;
    public long size;
    public String access; // "private" or "public"
    public String requestID; // optional; null if not for a request

    public UploadRequest() {}

    public UploadRequest(String filename, long size, String access) {
        this(filename, size, access, null);
    }

    public UploadRequest(String filename, long size, String access, String requestID) {
        this.filename = filename;
        this.size = size;
        this.access = access;
        this.requestID = requestID;
    }
}
