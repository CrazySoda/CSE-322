package client;

import protocol.*;
import java.io.*;
import java.net.Socket;
import java.util.List;
import java.util.Scanner;

public class ClientMain {

    public static void main(String[] args) {

        try (Socket socket = new Socket("localhost", 5050);
                ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
                ObjectInputStream in = new ObjectInputStream(socket.getInputStream());
                Scanner scanner = new Scanner(System.in)) {

            System.out.print("Enter username: ");
            String username = scanner.nextLine().trim();
            out.writeObject(new LoginRequest(username));
            out.flush();

            Packet loginPkt = (Packet) in.readObject();
            if (!(loginPkt instanceof LoginResponse lr)) {
                System.out.println("Unexpected response from server.");
                return;
            }

            System.out.println(lr.message);
            if (!lr.success)
                return;

            // ----------------- MAIN LOOP -----------------
            while (true) {
                System.out.print("> ");
                String line = scanner.nextLine().trim();
                if (line.isEmpty())
                    continue;

                
                // DOWNLOAD COMMAND
                if (line.toUpperCase().startsWith("DOWNLOAD ")) {

                    // Send as a DownloadRequest packet
                    String[] parts = line.split(" ", 3);

                    if (parts.length == 2) {
                        // DOWNLOAD <file> (self)
                        out.writeObject(new DownloadRequest(username, parts[1]));
                    } else if (parts.length == 3) {
                        // DOWNLOAD <owner> <file>
                        out.writeObject(new DownloadRequest(parts[1], parts[2]));
                    } else {
                        System.out.println("Usage: DOWNLOAD <file> OR DOWNLOAD <owner> <file>");
                        continue;
                    }

                    out.flush();
                    handleDownloadResponse(in);
                    continue;
                }

                
                // UPLOAD COMMAND
                // Format:
                // UPLOAD <filepath> <public|private> [requestID]
                if (line.startsWith("UPLOAD ")) {

                    String[] parts = line.split(" ", 4);
                    if (parts.length < 3) {
                        System.out.println("Usage: UPLOAD <filepath> <public|private> [requestID]");
                        continue;
                    }

                    String filepath = parts[1];
                    String access = parts[2].toLowerCase();
                    String requestID = (parts.length == 4 ? parts[3] : null);

                    handleUploadRequest(filepath, access, requestID, out, in);
                    continue;
                }

                
                // REQUEST <recipient|ALL> <description>
                if (line.startsWith("REQUEST ")) {
                    out.writeObject(new CommandPacket(line));
                    out.flush();

                    Object resp = in.readObject();
                    if (resp instanceof RequestCreated rc) {
                        System.out.println("Request created with ID: " + rc.requestID);
                    } else {
                        System.out.println("SERVER: " + resp);
                    }
                    continue;
                }

                
                // VIEW_MESSAGES
                if (line.equalsIgnoreCase("VIEW_MESSAGES")) {
                    out.writeObject(new CommandPacket("VIEW_MESSAGES"));
                    out.flush();

                    Object resp = in.readObject();
                    if (resp instanceof MessagesList ml) {
                        if (ml.messages.isEmpty()) {
                            System.out.println("No messages.");
                        } else {
                            ml.messages.forEach(System.out::println);
                        }
                    } else {
                        System.out.println("SERVER: " + resp);
                    }
                    continue;
                }
                // upload_history
                if (line.equalsIgnoreCase("VIEW_UPLOAD_HISTORY")) {
                    out.writeObject(new CommandPacket(line));
                    out.flush();
                    Object resp = in.readObject();
                    if (resp instanceof HistoryList hl) {
                        hl.records.forEach(System.out::println);
                    }
                    continue;
                }
                // download_history
                if (line.equalsIgnoreCase("VIEW_DOWNLOAD_HISTORY")) {
                    out.writeObject(new CommandPacket(line));
                    out.flush();
                    Object resp = in.readObject();
                    if (resp instanceof HistoryList hl) {
                        hl.records.forEach(System.out::println);
                    }
                    continue;
                }

                
                // ALL OTHER COMMANDS
                out.writeObject(new CommandPacket(line));
                out.flush();

                Object response = in.readObject();

                if (response instanceof LoginResponse lr2) {
                    System.out.println(lr2.message);
                    if (line.equalsIgnoreCase("LOGOUT"))
                        break;
                } else if (response instanceof List<?> list) {
                    list.forEach(System.out::println);
                } else {
                    System.out.println("SERVER: " + response);
                }
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // UPLOAD HANDLER
    private static void handleUploadRequest(String filepath,
            String access,
            String requestID,
            ObjectOutputStream out,
            ObjectInputStream in) throws Exception {

        File f = new File(filepath);
        if (!f.exists()) {
            System.out.println("FILE NOT FOUND");
            return;
        }

        String filename = f.getName();
        long size = f.length();

        // Create UploadRequest WITH requestID
        out.writeObject(new UploadRequest(filename, size, access, requestID));
        out.flush();

        Object resp = in.readObject();
        if (!(resp instanceof UploadReady ready)) {
            System.out.println("UPLOAD FAILED: " + resp);
            return;
        }

        System.out.println("Upload session started.");
        System.out.println("fileID=" + ready.fileID + " chunkSize=" + ready.chunkSize);

        String fileID = ready.fileID;
        int chunkSize = ready.chunkSize;

        // send chunks
        try (FileInputStream fis = new FileInputStream(f)) {
            byte[] buffer = new byte[chunkSize];
            int read;
            while ((read = fis.read(buffer)) != -1) {
                byte[] real = new byte[read];
                System.arraycopy(buffer, 0, real, 0, read);

                out.writeObject(new FileChunk(fileID, real, false));
                out.flush();
            }
        }

        // last empty chunk
        out.writeObject(new FileChunk(fileID, new byte[0], true));
        out.flush();

        Object result = in.readObject();
        if (result instanceof UploadResult ur) {
            System.out.println("UPLOAD: " + ur.message);
        } else {
            System.out.println("SERVER: " + result);
        }
    }

    // DOWNLOAD HANDLER
    private static void handleDownloadResponse(ObjectInputStream in) throws Exception {

        Object first = in.readObject();

        if (!(first instanceof DownloadReady ready)) {
            System.out.println("Download failed: " + first);
            return;
        }

        long remaining = ready.fileSize;
        int chunk = ready.chunkSize;
        String filename = ready.filename;

        System.out.println("Downloading " + filename + " (" + remaining + " bytes)...");

        File outFile = new File("client_" + filename);

        try (FileOutputStream fos = new FileOutputStream(outFile)) {
            while (remaining > 0) {
                Object chunkObj = in.readObject();
                if (!(chunkObj instanceof DownloadChunk dch))
                    break;

                fos.write(dch.data);
                remaining -= dch.data.length;
            }
        }

        Object finalMsg = in.readObject();
        if (finalMsg instanceof DownloadComplete dc) {
            System.out.println(dc.message);
        } else {
            System.out.println("SERVER: " + finalMsg);
        }
    }
}
