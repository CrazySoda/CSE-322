package server;

import java.io.*;
import java.util.*;

public class UserManager {
    private static final String DATA_PATH = "data";
    private static final String USER_LIST_FILE=DATA_PATH+"/users.txt";
    static{
        File data = new File(DATA_PATH);
        if(!data.exists()) data.mkdir();
    }

    //Helper to get the seen users
    public static synchronized List<String> getSeenUsers(){
        List<String> users = new ArrayList<>();
        File file = new File(USER_LIST_FILE);
        if(!file.exists()) return users;

        try (
            BufferedReader buffer_reader = new BufferedReader(new FileReader(file))
        ){
            String line;
            while((line = buffer_reader.readLine())!=null){
                String user_name = line.trim();
                if(!user_name.isEmpty()) users.add(user_name);
            }
            
        } catch (IOException e) {
            e.printStackTrace();
        }
        return users;

    }

    //Helper to add to users.txt
    private static synchronized void addUserToList(String username){
        try{
            File file = new File(USER_LIST_FILE);
            file.createNewFile();
            List<String> existing = getSeenUsers();
            if(!existing.contains(username)){
                try(FileWriter file_writer = new FileWriter(file,true)){
                    file_writer.write(username+"\n");
                }
            }
        }catch(IOException exception){
            exception.printStackTrace();
        }
    }
    //Create folders + add to users.txt
    public static synchronized void ensureUsersExist(String username){
        File userFolder = new File(DATA_PATH + "/"+username);
        if(!userFolder.exists()){
            userFolder.mkdirs();
            new File(userFolder, "files").mkdir();
            new File(userFolder,"meta").mkdir();
        }
        addUserToList(username);
    }

    //getUserStatusList
    public static synchronized List<String> getUserStatusList(){
        List<String> result = new ArrayList<>();
        List<String> all = getSeenUsers();

        for(String user_name:all){
            if(ServerMain.onlineUsers.containsKey(user_name)){
                result.add(user_name + " (online)");
            }else{
                result.add(user_name + " (offline)");
            }
        }
        return result;
    }
}
