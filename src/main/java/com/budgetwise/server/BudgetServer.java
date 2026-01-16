package com.budgetwise.server;

import com.budgetwise.storage.DatabaseStorage;
import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;

public class BudgetServer {
    private static final int PORT = 8080;

    public static void main(String[] args) {
        DatabaseStorage.initialize();
        System.out.println("BudgetWise Server is running on port " + PORT + "...");

        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            while (true) {
                Socket clientSocket = serverSocket.accept();
                System.out.println("New client connected: " + clientSocket.getInetAddress());
                new ClientHandler(clientSocket).start();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static class ClientHandler extends Thread {
        private final Socket socket;

        public ClientHandler(Socket socket) {
            this.socket = socket;
        }

        @Override
        public void run() {
            try (
                    ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
                    ObjectInputStream in = new ObjectInputStream(socket.getInputStream())
            ) {
                while (true) {
                    String request = (String) in.readObject();

                    if (request.startsWith("LOGIN")) {
                        String[] parts = request.split(":", 3);
                        if (parts.length == 3) {
                            int userId = DatabaseStorage.validateUser(parts[1], parts[2]);
                            out.writeObject(userId);
                            if (userId != -1) {
                                String role = DatabaseStorage.getUserRole(userId);
                                out.writeObject(role);
                            }
                        } else {
                            out.writeObject(-1);
                        }
                    } else if (request.startsWith("REGISTER")) {
                        String[] parts = request.split(":", 4);
                        if (parts.length == 4) {
                            boolean success = DatabaseStorage.registerUser(parts[1], parts[2], parts[3], "USER");
                            out.writeObject(success);
                        } else {
                            out.writeObject(false);
                        }
                    } else if (request.equals("EXIT")) {
                        break;
                    }

                    out.flush();
                }
            } catch (Exception e) {
                // Client disconnected
            } finally {
                try {
                    socket.close();
                } catch (IOException e) {
                }
            }
        }
    }
}