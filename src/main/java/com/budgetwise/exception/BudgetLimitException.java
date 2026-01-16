package com.budgetwise.exception;

public class BudgetLimitException extends Exception {
    public BudgetLimitException(String message) {
        super(message);
    }
}