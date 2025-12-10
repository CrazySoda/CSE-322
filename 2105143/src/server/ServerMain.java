package server;

import java.net.*;
import java.util.concurrent.ConcurrentHashMap;

public class ServerMain {
    public static final int PORT = 5050;
    //keep the list of the online_users
    public static ConcurrentHashMap<String, Boolean> onlineUsers = new ConcurrentHashMap<>();//hashmaps used by different threads which will not block one another

    public static void main(String[] args) {
        System.out.println("Server starting on port "+ PORT);
        try(ServerSocket serverSocket = new ServerSocket(PORT)){
            while(true){
                Socket clientSocket = serverSocket.accept();
                System.out.println("New connection from: "+clientSocket.getInetAddress());
                new Thread(new ClientHandler(clientSocket)).start();
            }
        }catch(Exception exception){
            exception.printStackTrace();
        }
    }
}
