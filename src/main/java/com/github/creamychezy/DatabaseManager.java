package com.github.creamychezy;

import java.sql.*;

public class DatabaseManager {

    private static final String URL = "jdbc:sqlite:" + System.getProperty("user.dir") + "/guildbank.db";

    public static void initializeDatabase() {
        // Creates SQL database; to hard reset, just delete .db file
        String createTableSQL = "CREATE TABLE IF NOT EXISTS transactions ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "user_id TEXT NOT NULL,"
                + "ign TEXT NOT NULL,"
                + "action_type TEXT NOT NULL,"
                + "item TEXT NOT NULL,"
                + "item_data TEXT NOT NULL,"
                + "status INTEGER DEFAULT 0," // 0 = loaned, 1 = returned
                + "timestamp INTEGER NOT NULL"
                + ");";

        try (Connection conn = DriverManager.getConnection(URL);
             Statement statement = conn.createStatement()) {

            statement.execute(createTableSQL);
            System.out.println("Database successfully initialized");

        }
        catch (SQLException e) {
            System.out.println("Error initializing database" + e.getMessage());
        }
    }

    public static void saveTransaction(String userId, String ign, String actionType, String item, String itemData) {
        // Writes loan/return to database
        try (Connection conn = DriverManager.getConnection(URL)) {
            if (actionType.equalsIgnoreCase("return")) {
                String updateSQL = "UPDATE transactions SET status = 1 " +
                        "WHERE user_id = ? AND LOWER(item) = LOWER(?) AND item_data = ? AND status = 0";

                try (PreparedStatement pstmt = conn.prepareStatement(updateSQL)) {
                    pstmt.setString(1, userId);
                    pstmt.setString(2, item);
                    pstmt.setString(3, itemData);

                    int rowsAffected = pstmt.executeUpdate();

                    if (rowsAffected > 0) {
                        System.out.println("Successfully returned " + item + " for " + ign);
                        return;
                    } else {
                        System.out.println("No active loan found for " + item + ". Creating a log entry instead.");
                    }
                }
            }

            // If it's a loan (or a return with no matching loan), insert a new row
            String insertSQL = "INSERT INTO transactions(user_id, ign, action_type, item, item_data, status, timestamp) VALUES(?,?,?,?,?,?,?)";
            try (PreparedStatement pstmt = conn.prepareStatement(insertSQL)) {
                pstmt.setString(1, userId);
                pstmt.setString(2, ign);
                pstmt.setString(3, actionType);
                pstmt.setString(4, item);
                pstmt.setString(5, itemData);
                pstmt.setInt(6, actionType.equalsIgnoreCase("loan") ? 0 : 1);

                // Add the current Unix timestamp in seconds
                long unixTime = System.currentTimeMillis() / 1000L;
                pstmt.setLong(7, unixTime);

                pstmt.executeUpdate();
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public static void dumpTable() {
        String sql = "SELECT * FROM transactions";
        try (Connection conn = DriverManager.getConnection(URL);
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            System.out.println("--- CURRENT LOANED ITEMS ---");
            while (rs.next()) {
                System.out.println(
                        "ID: " + rs.getInt("id") +
                                " | User: " + rs.getString("user_id") +
                                " | IGN: " + rs.getString("ign") +
                                " | Action: " + rs.getString("action_type") +
                                " | Item: " + rs.getString("item") +
                                " | Item Data: " + rs.getString("item_data")
                );
            }
            System.out.println("--------------------------------");

        } catch (SQLException e) {
            System.out.println("Failed to read table: " + e.getMessage());
        }
    }

    public static String getGlobalInventory() {
        StringBuilder builder = new StringBuilder("###  Current Guild Bank Loans\n");
        // Only select items that have NOT been returned (status = 0)
        String sql = "SELECT ign, item, item_data, timestamp FROM transactions WHERE status = 0 ORDER BY timestamp ASC";

        try (Connection conn = DriverManager.getConnection(URL);
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            boolean hasItems = false;
            while (rs.next()) {
                hasItems = true;
                long time = rs.getLong("timestamp");
                builder.append(String.format("`%s %s` borrowed by `%s` <t:%d:R>\n",
                        rs.getString("item"), rs.getString("item_data"), rs.getString("ign"), time));
            }

            return hasItems ? builder.toString() : "No items are currently being loaned";

        } catch (SQLException e) {
            return "Error fetching inventory: " + e.getMessage();
        }
    }

    public static void clearAllLoans() {
        // Update all active loans (status 0) to returned (status 1)
        String sql = "UPDATE transactions SET status = 1 WHERE status = 0";

        try (Connection conn = DriverManager.getConnection(URL);
             Statement stmt = conn.createStatement()) {

            int count = stmt.executeUpdate(sql);
            System.out.println("Reset: Cleared " + count + " active loans.");

        } catch (SQLException e) {
            System.err.println("Error clearing database: " + e.getMessage());
        }
    }
}