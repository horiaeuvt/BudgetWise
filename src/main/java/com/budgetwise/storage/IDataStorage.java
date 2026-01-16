package com.budgetwise.storage;

import com.budgetwise.model.Transaction;
import java.util.List;

public interface IDataStorage {
    void initialize();
    List<Transaction> getAllTransactions(int userId);
    // You can add more abstract methods here for full interface compliance
}