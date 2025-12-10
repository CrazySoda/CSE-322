package protocol;

public class DownloadRequest implements Packet {
    public String owner;    
    public String filename;

    public DownloadRequest() {}

    public DownloadRequest(String owner, String filename) {
        this.owner = owner;
        this.filename = filename;
    }
}
