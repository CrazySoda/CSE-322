package protocol;

public class UploadResult implements Packet {
    public boolean success;
    public String message;

    public UploadResult() {}

    public UploadResult(boolean success, String message) {
        this.success = success;
        this.message = message;
    }
}
