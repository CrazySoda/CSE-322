package protocol;

public class DownloadReady implements Packet {
    public long fileSize;
    public int chunkSize;
    public String filename;

    public DownloadReady() {}

    public DownloadReady(long fileSize, int chunkSize, String filename) {
        this.fileSize = fileSize;
        this.chunkSize = chunkSize;
        this.filename = filename;
    }
}
