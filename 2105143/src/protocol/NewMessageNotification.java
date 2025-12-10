package protocol;

public class NewMessageNotification implements Packet {
    public String message;

    public NewMessageNotification() {}

    public NewMessageNotification(String message) {
        this.message = message;
    }
}
