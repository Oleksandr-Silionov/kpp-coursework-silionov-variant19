package ua.edu.nupp.kpp.server.dao;

import ua.edu.nupp.kpp.server.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class WorkOrderDao {

    public List<Map<String, Object>> findAll() throws SQLException {
        String sql = """
                SELECT id, work_request_id, description, planned_date,
                       completed_date, executor
                FROM work_order
                ORDER BY id
                """;

        List<Map<String, Object>> orders = new ArrayList<>();

        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {

            while (resultSet.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", resultSet.getLong("id"));
                row.put("workRequestId", resultSet.getLong("work_request_id"));
                row.put("description", resultSet.getString("description"));
                row.put("plannedDate", resultSet.getString("planned_date"));
                row.put("completedDate", resultSet.getString("completed_date"));
                row.put("executor", resultSet.getString("executor"));
                orders.add(row);
            }
        }

        return orders;
    }
    public boolean save(Long id, long requestId, String description, java.time.LocalDate planned,
                        java.time.LocalDate completed, String executor) throws SQLException {
        String sql = id == null
                ? "INSERT INTO work_order (work_request_id, description, planned_date, completed_date, executor) VALUES (?,?,?,?,?)"
                : "UPDATE work_order SET work_request_id=?, description=?, planned_date=?, completed_date=?, executor=? WHERE id=?";
        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, requestId);
            statement.setString(2, description);
            statement.setDate(3, java.sql.Date.valueOf(planned));
            statement.setDate(4, completed == null ? null : java.sql.Date.valueOf(completed));
            statement.setString(5, executor);
            if (id != null) statement.setLong(6, id);
            return statement.executeUpdate() == 1;
        }
    }

    public boolean delete(long id) throws SQLException {
        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM work_order WHERE id=?")) {
            statement.setLong(1, id);
            return statement.executeUpdate() == 1;
        }
    }
}