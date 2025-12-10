package server;

import java.io.*;
import java.util.*;

public class FileManager {
    private static final String DATA = "data";

    //List all files user owns
    public static List<String> listUserFiles(String username){
        File folder = new File(DATA +"/"+username+"/files");
        List<String> result = new ArrayList<>();
        if(!folder.exists()) return result;

        File[] list = folder.listFiles();
        if(list == null) return result;

        for(File file : list){
            if(file.isFile())result.add(file.getName());
        }

        return result;
    }

    //Read access mode from METAdata file
    public static String getAccessMode(String username, String filename){
        File meta = new File(DATA + "/"+username+"/meta/"+filename+".meta");
        //if metadata doesn't exist
        if(!meta.exists()){
            return "private";//default
        }

        try (
            BufferedReader buffered_reader = new BufferedReader(new FileReader(meta))){
                String line;
                while((line=buffered_reader.readLine())!=null){
                    if(line.startsWith("access:")){
                        return line.substring("access:".length()).trim();//trim access: and return rest
                    }
                }
            }catch(Exception exception){
                exception.printStackTrace();
            }

            return "private";//default
    }

    //List only public files
    public static List<String> listPublicFiles(String username){
        List<String> all = listUserFiles(username);
        List<String> publicFiles = new ArrayList<>();

        for(String file:all){
            if(getAccessMode(username, file).equalsIgnoreCase("public")){
                publicFiles.add(file);
            }
        }

        return publicFiles;
    }
}
