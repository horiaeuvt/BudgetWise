package com.budgetwise.storage;

import com.budgetwise.model.Transaction;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.*;
import java.util.List;

public class FileStorageService {

    private final ObjectMapper mapper = new ObjectMapper();

    public void saveToJson(List<Transaction> transactions, String filePath) throws IOException {
        mapper.writeValue(new File(filePath), transactions);
    }

    public List<Transaction> readFromJson(String filePath) throws IOException {
        return List.of(mapper.readValue(new File(filePath), Transaction[].class));
    }

    public void saveToObjectStream(List<Transaction> transactions, String filePath) throws IOException {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(filePath))) {
            oos.writeObject(transactions);
        }
    }

    @SuppressWarnings("unchecked")
    public List<Transaction> readFromObjectStream(String filePath) throws IOException, ClassNotFoundException {
        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(filePath))) {
            return (List<Transaction>) ois.readObject();
        }
    }
}