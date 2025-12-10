package protocol;

public class DownloadComplete implements Packet {
    public boolean success;
    public String message;

    public DownloadComplete() {}
    public DownloadComplete(boolean success, String message) {
        this.success = success;
        this.message = message;
    }
}
