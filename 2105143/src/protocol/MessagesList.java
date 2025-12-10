package protocol;

import java.util.List;

public class MessagesList implements Packet {
    public List<String> messages;

    public MessagesList() {}

    public MessagesList(List<String> messages) {
        this.messages = messages;
    }
}
