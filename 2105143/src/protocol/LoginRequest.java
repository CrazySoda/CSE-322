package protocol;

public class LoginRequest implements Packet {
    public String username;
    public LoginRequest() {}
    public LoginRequest(String username){
        this.username = username;
    }
}
