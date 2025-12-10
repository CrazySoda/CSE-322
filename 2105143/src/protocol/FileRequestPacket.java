package protocol;

public class FileRequestPacket implements Packet {
    public String recipient;      // username or "ALL"
    public String description;

    public FileRequestPacket() {}

    public FileRequestPacket(String recipient, String description) {
        this.recipient = recipient;
        this.description = description;
    }
}
