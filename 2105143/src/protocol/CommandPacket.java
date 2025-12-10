package protocol;

public class CommandPacket implements Packet {
    public String command;
    public CommandPacket(){}
    public CommandPacket(String command){
        this.command= command;
    }
}
