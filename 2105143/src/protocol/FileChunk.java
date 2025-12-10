package protocol;

public class FileChunk implements Packet {
    public String fileID;
    public byte[] data;
    public boolean last;

    public FileChunk() {}
    public FileChunk(String fileID,byte[] data,boolean last){
        this.fileID= fileID;
        this.data = data;
        this.last = last;
    }
    
}
