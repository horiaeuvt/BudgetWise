package com.budgetwise.model;

import java.io.Serializable;

public class Transaction implements Serializable {
    private static final long serialVersionUID = 1L;

    private int id;
    private String category;
    private double amount;
    private String date;
    private String type;

    // Default constructor needed for JSON deserialization
    public Transaction() {}

    public Transaction(int id, String category, double amount, String date, String type) {
        this.id = id;
        this.category = category;
        this.amount = amount;
        this.date = date;
        this.type = type;
    }

    @Override
    public String toString() {
        return date + " | " + category + ": " + amount + " RON";
    }

    // Getters and Setters
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public double getAmount() { return amount; }
    public void setAmount(double amount) { this.amount = amount; }
    public String getDate() { return date; }
    public void setDate(String date) { this.date = date; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
}