package protocol;

public class UploadReady implements Packet {
    public String fileID;
    public int chunkSize;

    public UploadReady(){}
    public UploadReady(String fileID,int chunkSize){
        this.fileID=fileID;
        this.chunkSize=chunkSize;
    }
    
}
