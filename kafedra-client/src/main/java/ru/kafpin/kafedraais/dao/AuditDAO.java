package ru.kafpin.kafedraais.dao;

import ru.kafpin.kafedraais.database.DatabaseHandler;
import ru.kafpin.kafedraais.models.AuditLog;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class AuditDAO {
    public List<AuditLog> getAll() {
        List<AuditLog> logs = new ArrayList<>();
        String query = "SELECT * FROM AuditLogs ORDER BY LogTime DESC";
        try (Statement stmt = DatabaseHandler.getConnection().createStatement();
             ResultSet rs = stmt.executeQuery(query)) {
            while (rs.next()) {
                logs.add(new AuditLog(
                        rs.getInt("LogID"),
                        rs.getString("TableName"),
                        rs.getString("Operation"),
                        rs.getInt("RecordID"),
                        rs.getTimestamp("LogTime"),
                        rs.getString("ChangedBy")
                ));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return logs;
    }
}
