package com.budgetwise.storage;

import com.budgetwise.model.Transaction;
import java.sql.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class DatabaseStorage {
    private static final String URL = "jdbc:sqlite:budgetwise_v2.db";

    public static void initialize() {
        try (Connection conn = DriverManager.getConnection(URL);
             Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE TABLE IF NOT EXISTS users (user_id INTEGER PRIMARY KEY AUTOINCREMENT, username TEXT UNIQUE, password TEXT, full_name TEXT, role TEXT DEFAULT 'USER')");
            stmt.execute("CREATE TABLE IF NOT EXISTS transactions (transaction_id INTEGER PRIMARY KEY AUTOINCREMENT, user_id INTEGER, amount DECIMAL(10,2), category TEXT, description TEXT, type TEXT, transaction_date TEXT)");
            stmt.execute("CREATE TABLE IF NOT EXISTS budgets (user_id INTEGER PRIMARY KEY, limit_amount DECIMAL(10,2) DEFAULT 2500.00)");
            stmt.execute("CREATE TABLE IF NOT EXISTS goals (user_id INTEGER PRIMARY KEY, target_amount DECIMAL(10,2) DEFAULT 10000.00, savings_percent REAL DEFAULT 20.0)");
        } catch (SQLException e) { System.err.println("DB Init Error: " + e.getMessage()); }
    }

    // --- USER MANAGEMENT ---
    public static boolean registerUser(String username, String password, String fullName, String role) {
        String sql = "INSERT INTO users(username, password, full_name, role) VALUES(?,?,?,?)";
        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, username); pstmt.setString(2, password);
            pstmt.setString(3, fullName); pstmt.setString(4, role);
            pstmt.executeUpdate();
            return true;
        } catch (SQLException e) { return false; }
    }

    public static int validateUser(String username, String password) {
        String sql = "SELECT user_id FROM users WHERE username = ? AND password = ?";
        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, username); pstmt.setString(2, password);
            ResultSet rs = pstmt.executeQuery();
            if (rs.next()) return rs.getInt("user_id");
        } catch (SQLException e) {}
        return -1;
    }

    public static String getUserRole(int userId) {
        String sql = "SELECT role FROM users WHERE user_id = ?";
        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, userId);
            ResultSet rs = pstmt.executeQuery();
            if (rs.next()) return rs.getString("role");
        } catch (SQLException e) {}
        return "USER";
    }

    public static String getFullName(int userId) {
        String sql = "SELECT full_name FROM users WHERE user_id = ?";
        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, userId);
            ResultSet rs = pstmt.executeQuery();
            if (rs.next()) return rs.getString("full_name");
        } catch (SQLException e) {}
        return "User";
    }

    // --- NEW: ADMIN METHODS ---
    public static List<String> getAllUsersRaw() {
        List<String> users = new ArrayList<>();
        // Returns data as "id|username|password|fullname|role"
        String sql = "SELECT * FROM users";
        try (Connection conn = DriverManager.getConnection(URL);
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                String line = rs.getInt("user_id") + "|" +
                        rs.getString("username") + "|" +
                        rs.getString("password") + "|" +
                        rs.getString("full_name") + "|" +
                        rs.getString("role");
                users.add(line);
            }
        } catch (SQLException e) { e.printStackTrace(); }
        return users;
    }

    public static void deleteUser(int userId) {
        String sql = "DELETE FROM users WHERE user_id = ?";
        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, userId);
            pstmt.executeUpdate();
        } catch (SQLException e) { e.printStackTrace(); }
    }

    // --- TRANSACTIONS & DATA ---
    public static void addTransaction(int userId, double amount, String cat, String desc, String type) {
        String sql = "INSERT INTO transactions(user_id, amount, category, description, type, transaction_date) VALUES(?,?,?,?,?,?)";
        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, userId); pstmt.setDouble(2, amount);
            pstmt.setString(3, cat); pstmt.setString(4, desc);
            pstmt.setString(5, type); pstmt.setString(6, LocalDate.now().toString());
            pstmt.executeUpdate();
        } catch (SQLException e) {}
    }

    public static List<Transaction> getTransactionsByMonth(int userId, String yearMonth) {
        List<Transaction> list = new ArrayList<>();
        String sql = "SELECT * FROM transactions WHERE user_id = ? AND transaction_date LIKE ? ORDER BY transaction_id DESC";
        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, userId); pstmt.setString(2, yearMonth + "%");
            ResultSet rs = pstmt.executeQuery();
            while (rs.next()) {
                list.add(new Transaction(rs.getInt("transaction_id"), rs.getString("category"), rs.getDouble("amount"), rs.getString("transaction_date"), rs.getString("type")));
            }
        } catch (SQLException e) {}
        return list;
    }

    public static List<Transaction> getRecentTransactions(int userId, int limit) {
        List<Transaction> list = new ArrayList<>();
        String sql = "SELECT * FROM transactions WHERE user_id = ? ORDER BY transaction_id DESC LIMIT ?";
        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, userId); pstmt.setInt(2, limit);
            ResultSet rs = pstmt.executeQuery();
            while (rs.next()) {
                list.add(new Transaction(rs.getInt("transaction_id"), rs.getString("category"), rs.getDouble("amount"), rs.getString("transaction_date"), rs.getString("type")));
            }
        } catch (SQLException e) {}
        return list;
    }

    public static void deleteTransaction(int id) {
        String sql = "DELETE FROM transactions WHERE transaction_id = ?";
        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, id); pstmt.executeUpdate();
        } catch (SQLException e) {}
    }

    public static double getMonthlySpent(int userId) {
        String month = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM"));
        String sql = "SELECT SUM(amount) FROM transactions WHERE user_id = ? AND type = 'EXPENSE' AND transaction_date LIKE ?";
        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, userId); pstmt.setString(2, month + "%");
            ResultSet rs = pstmt.executeQuery();
            if (rs.next()) return rs.getDouble(1);
        } catch (SQLException e) {}
        return 0.0;
    }

    public static Map<String, Double> getCategoryTotals(int userId) {
        Map<String, Double> totals = new HashMap<>();
        String month = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM"));
        String sql = "SELECT category, SUM(amount) as total FROM transactions WHERE user_id = ? AND type = 'EXPENSE' AND transaction_date LIKE ? GROUP BY category";
        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, userId); pstmt.setString(2, month + "%");
            ResultSet rs = pstmt.executeQuery();
            while (rs.next()) {
                totals.put(rs.getString("category"), rs.getDouble("total"));
            }
        } catch (SQLException e) {}
        return totals;
    }

    public static double getBudget(int userId) {
        String sql = "SELECT limit_amount FROM budgets WHERE user_id = ?";
        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, userId);
            ResultSet rs = pstmt.executeQuery();
            if(rs.next()) return rs.getDouble(1);
        } catch(SQLException e) {}
        return 2500.0;
    }

    public static void setBudget(int userId, double amt) {
        String sql = "INSERT INTO budgets(user_id, limit_amount) VALUES(?,?) ON CONFLICT(user_id) DO UPDATE SET limit_amount=excluded.limit_amount";
        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, userId); pstmt.setDouble(2, amt);
            pstmt.executeUpdate();
        } catch(SQLException e) {}
    }

    public static double getGoal(int userId) {
        String sql = "SELECT target_amount FROM goals WHERE user_id = ?";
        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, userId);
            ResultSet rs = pstmt.executeQuery();
            if(rs.next()) return rs.getDouble(1);
        } catch(SQLException e) {}
        return 10000.0;
    }

    public static double getSavingsPercent(int userId) {
        String sql = "SELECT savings_percent FROM goals WHERE user_id = ?";
        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, userId);
            ResultSet rs = pstmt.executeQuery();
            if(rs.next()) return rs.getDouble(1);
        } catch(SQLException e) {}
        return 25.0;
    }

    public static void setGoal(int userId, double amount, double percent) {
        String sql = "INSERT INTO goals(user_id, target_amount, savings_percent) VALUES(?,?,?) ON CONFLICT(user_id) DO UPDATE SET target_amount=excluded.target_amount, savings_percent=excluded.savings_percent";
        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, userId); pstmt.setDouble(2, amount); pstmt.setDouble(3, percent);
            pstmt.executeUpdate();
        } catch(SQLException e) { e.printStackTrace(); }
    }
}