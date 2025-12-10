package server;

import protocol.*;
import java.io.*;
import java.net.Socket;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

public class ClientHandler implements Runnable {

    private final Socket socket;
    private String username = null;

    public ClientHandler(Socket socket) {
        this.socket = socket;
    }

    // DOWNLOAD HANDLER
    private void handleDownload(String owner, String filename, ObjectOutputStream out) {
        try {
            File file = new File("data/" + owner + "/files/" + filename);

            if (!file.exists()) {
                synchronized (out) {
                    out.writeObject(new DownloadComplete(false, "FILE_NOT_FOUND"));
                    out.flush();
                }
                return;
            }

            // check access
            if (!owner.equals(username)) {
                String access = FileManager.getAccessMode(owner, filename);
                if (!access.equals("public")) {
                    synchronized (out) {
                        out.writeObject(new DownloadComplete(false, "ACCESS_DENIED"));
                        out.flush();
                    }
                    return;
                }
            }

            long size = file.length();
            int chunkSize = UploadManager.MAX_CHUNK_SIZE;

            synchronized (out) {
                out.writeObject(new DownloadReady(size, chunkSize, filename));
                out.flush();
            }

            try (FileInputStream fis = new FileInputStream(file)) {
                byte[] buffer = new byte[chunkSize];
                int read;

                while ((read = fis.read(buffer)) != -1) {
                    byte[] real = new byte[read];
                    System.arraycopy(buffer, 0, real, 0, read);

                    synchronized (out) {
                        out.writeObject(new DownloadChunk(real));
                        out.flush();
                    }
                }
            }

            synchronized (out) {
                out.writeObject(new DownloadComplete(true, "DOWNLOAD_COMPLETE"));
                HistoryManager.recordDownload(username, owner, filename);

                out.flush();
            }

        } catch (Exception e) {
            e.printStackTrace();
            try {
                synchronized (out) {
                    out.writeObject(new DownloadComplete(false, "SERVER_ERROR"));
                    out.flush();
                }
            } catch (Exception ignore) {
            }
        }
    }

    // RUN()
    @Override
    public void run() {
        try (
                ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
                ObjectInputStream in = new ObjectInputStream(socket.getInputStream())) {

            // -------- LOGIN ----------
            Packet initial = (Packet) in.readObject();
            if (!(initial instanceof LoginRequest reqLogin)) {
                out.writeObject(new LoginResponse(false, "EXPECTED_LOGIN"));
                out.flush();
                return;
            }

            String requested = reqLogin.username == null ? "" : reqLogin.username.trim();
            if (requested.isEmpty()) {
                out.writeObject(new LoginResponse(false, "NULL_USERNAME"));
                out.flush();
                return;
            }

            if (ServerMain.onlineUsers.containsKey(requested)) {
                out.writeObject(new LoginResponse(false, "USERNAME_IN_USE"));
                out.flush();
                return;
            }

            username = requested;
            ServerMain.onlineUsers.put(username, true);
            UserManager.ensureUsersExist(username);

            out.writeObject(new LoginResponse(true, "LOGIN_OK\nType HELP to see available commands."));
            out.flush();
            System.out.println("User logged in: " + username);

            // MAIN PACKET HANDLING LOOP
            while (true) {

                Packet packet = (Packet) in.readObject();

                // COMMAND PACKETS
                if (packet instanceof CommandPacket cmd) {

                    String command = cmd.command == null ? "" : cmd.command.trim();

                    // LOGOUT
                    if (command.equalsIgnoreCase("LOGOUT")) {
                        synchronized (out) {
                            out.writeObject(new LoginResponse(true, "BYE"));
                            out.flush();
                        }
                        break;
                    }

                    // LIST_USERS
                    else if (command.equalsIgnoreCase("LIST_USERS")) {
                        synchronized (out) {
                            out.writeObject(UserManager.getUserStatusList());
                            out.flush();
                        }
                    }

                    // LIST_MYFILES
                    else if (command.equalsIgnoreCase("LIST_MYFILES")) {
                        synchronized (out) {
                            out.writeObject(FileManager.listUserFiles(username));
                            out.flush();
                        }
                    }

                    // LIST_PUBLIC <username>
                    else if (command.toUpperCase().startsWith("LIST_PUBLIC ")) {
                        String target = command.substring("LIST_PUBLIC ".length()).trim();
                        if (target.isEmpty()) {
                            synchronized (out) {
                                out.writeObject("ERROR: Username required");
                                out.flush();
                            }
                        } else {
                            synchronized (out) {
                                out.writeObject(FileManager.listPublicFiles(target));
                                out.flush();
                            }
                        }
                    }

                    // REQUEST <recipient> <desc>
                    else if (command.toUpperCase().startsWith("REQUEST ")) {

                        String[] parts = command.split(" ", 3);
                        if (parts.length < 3) {
                            synchronized (out) {
                                out.writeObject("Usage: REQUEST <recipient|ALL> <description>");
                                out.flush();
                            }
                            continue;
                        }

                        String recipient = parts[1];
                        String desc = parts[2];

                        var req = RequestManager.createRequest(username, recipient, desc);

                        // notify target(s)
                        if (recipient.equalsIgnoreCase("ALL")) {
                            for (String user : UserManager.getSeenUsers()) {
                                if (!user.equals(username)) {
                                    MessageManager.sendMessage(user,
                                            "New file request from " + username + ": " + desc +
                                                    " (ID: " + req.requestID + ")");
                                }
                            }
                        } else {
                            MessageManager.sendMessage(recipient,
                                    "New file request from " + username + ": " + desc +
                                            " (ID: " + req.requestID + ")");
                        }

                        synchronized (out) {
                            out.writeObject(new RequestCreated(req.requestID, "REQUEST_CREATED"));
                            out.flush();
                        }
                    }

                    // VIEW_MESSAGES
                    else if (command.equalsIgnoreCase("VIEW_MESSAGES")) {
                        var msgs = MessageManager.getMessages(username);
                        synchronized (out) {
                            out.writeObject(new MessagesList(msgs));
                            out.flush();
                        }
                    }
                    // VIEW_UPLOAD_HISTORY
                    else if (command.equalsIgnoreCase("VIEW_UPLOAD_HISTORY")) {
                        var list = HistoryManager.getUploadHistory(username);
                        synchronized (out) {
                            out.writeObject(new HistoryList(list));
                            out.flush();
                        }
                    }
                    // VIEW_DOWNLOAD_HISTORY
                    else if (command.equalsIgnoreCase("VIEW_DOWNLOAD_HISTORY")) {
                        var list = HistoryManager.getDownloadHistory(username);
                        synchronized (out) {
                            out.writeObject(new HistoryList(list));
                            out.flush();
                        }
                    }
                    // RUN_INCOMPLETE_UPLOAD_TEST
                    else if (command.equalsIgnoreCase("RUN_INCOMPLETE_UPLOAD_TEST")) {

                        System.out.println("[TEST] Starting incomplete upload test for " + username);

                        // 1. Create a fake upload session (never finalized)
                        var session = UploadManager.createSession(
                                username,
                                "test_incomplete.bin",
                                5000, // declared size
                                "private",
                                null // no request
                        );

                        // 2. Send only partial chunks
                        byte[] chunk = new byte[1024];
                        Arrays.fill(chunk, (byte) 1);

                        try {
                            UploadManager.addChunk(session.fileID, chunk); // 1024
                            UploadManager.addChunk(session.fileID, chunk); // 2048
                            UploadManager.addChunk(session.fileID, chunk); // 3072
                        } catch (Exception ignored) {
                        }

                        // 3. Simulate disconnect by removing user
                        System.out.println("[TEST] Simulating disconnect for: " + username);
                        UploadManager.abortUploadsForUser(username);
                        ServerMain.onlineUsers.remove(username);


                        // 4. Now check cleanup
                        boolean cleaned = !new File("data/" + username + "/buffer").exists()
                                || Objects.requireNonNull(new File("data/" + username + "/buffer").list()).length == 0;

                        String msg = cleaned ? "[PASS] Incomplete upload cleaned successfully."
                                : "[FAIL] Incomplete upload NOT cleaned! Files remain in buffer.";

                        synchronized (out) {
                            out.writeObject(msg);
                            out.flush();
                        }

                        System.out.println(msg);
                    }

                    // HELP
                    else if (command.equalsIgnoreCase("HELP")) {

                        List<String> cmds = List.of(
                                "Available commands:",
                                "-------------------------------------",
                                "LOGOUT",
                                "LIST_USERS",
                                "LIST_MYFILES",
                                "LIST_PUBLIC <username>",
                                "UPLOAD <filepath> <public|private> [requestID]",
                                "DOWNLOAD <owner> <filename>",
                                "REQUEST <recipient|ALL> <description>",
                                "VIEW_MESSAGES",
                                "VIEW_UPLOAD_HISTORY",
                                "VIEW_DOWNLOAD_HISTORY",
                                "HELP");

                        synchronized (out) {
                            out.writeObject(cmds);
                            out.flush();
                        }
                    }

                    // UNKNOWN_COMMAND
                    else {
                        synchronized (out) {
                            out.writeObject(new LoginResponse(false, "UNKNOWN_COMMAND"));
                            out.flush();
                        }
                    }
                }

                // UPLOAD REQUEST
                else if (packet instanceof UploadRequest req) {

                    // optional request validation
                    if (req.requestID != null) {
                        var r = RequestManager.getRequest(req.requestID);
                        if (r == null) {
                            out.writeObject(new UploadResult(false, "INVALID_REQUEST_ID"));
                            out.flush();
                            continue;
                        }
                    }

                    var session = UploadManager.createSession(
                            username,
                            req.filename,
                            req.size,
                            req.access,
                            req.requestID);

                    synchronized (out) {
                        out.writeObject(new UploadReady(session.fileID, session.chunkSize));
                        out.flush();
                    }
                }

                // FILE CHUNKS
                else if (packet instanceof FileChunk chunk) {

                    var session = UploadManager.getSession(chunk.fileID);
                    if (session == null) {
                        synchronized (out) {
                            out.writeObject(new UploadResult(false, "INVALID_FILEID"));
                            out.flush();
                        }
                        continue;
                    }

                    UploadManager.addChunk(chunk.fileID, chunk.data);

                    if (chunk.last) {
                        boolean ok = UploadManager.finalizeUpload(chunk.fileID);
                        synchronized (out) {
                            out.writeObject(new UploadResult(ok,
                                    ok ? "UPLOAD_SUCCESS" : "UPLOAD_FAILED"));
                            if (ok) {
                                HistoryManager.recordUpload(username, session.filename);
                            }

                            out.flush();
                        }
                    }
                }

                // DOWNLOAD REQUEST PACKET
                else if (packet instanceof DownloadRequest req) {
                    handleDownload(req.owner, req.filename, out);
                }

                // UNKNOWN PACKET TYPE
                else {
                    synchronized (out) {
                        out.writeObject(new LoginResponse(false, "EXPECTED_COMMAND_PACKET"));
                        out.flush();
                    }
                }
            }

        } catch (Exception e) {
            e.printStackTrace();
        }

        // Cleanup
        finally {
            if (username != null) {
                ServerMain.onlineUsers.remove(username);
                System.out.println("User disconnected: " + username);
                UploadManager.abortUploadsForUser(username);
            }
            try {
                socket.close();
            } catch (Exception ignore) {
            }
        }
    }
}
