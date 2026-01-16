package com.budgetwise;

import com.budgetwise.model.Transaction;
// ^ If Transaction is inside MainApp as an inner class, import com.budgetwise.MainApp.Transaction
// If you moved it to a separate file, use that import.

import org.junit.jupiter.api.Test;
// IMPORTANT: This static import allows you to use assertFalse/assertEquals directly
import static org.junit.jupiter.api.Assertions.*;

public class TransactionTest {

    // --- Constructor Tests (2p) ---

    @Test
    public void testToStringFormatting() {
        Transaction t = new Transaction(1, "Rent", 1200.0, "2023-10-01", "EXPENSE");
        String output = t.toString();
        assertTrue(output.contains("Rent"));
        assertTrue(output.contains("1200"));
    }

    @Test
    public void testGetAmount() {
        Transaction t = new Transaction(2, "Food", 50.0, "2023-10-02", "EXPENSE");

        assertEquals(50.0, t.getAmount());
    }

    @Test
    public void testGetCategory() {
        Transaction t = new Transaction(3, "Salary", 3000.0, "2023-10-03", "INCOME");

        assertEquals("Salary", t.getCategory());
    }

    @Test
    public void testTransactionType() {
        Transaction t = new Transaction(4, "Bonus", 500.0, "2023-10-04", "INCOME");

        assertEquals("INCOME", t.getType());
    }

}