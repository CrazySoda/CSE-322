package protocol;

public class DownloadChunk implements Packet {
    public byte[] data;

    public DownloadChunk() {}
    public DownloadChunk(byte[] data) { this.data = data; }
}
