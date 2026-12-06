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

public class WorkRequestDao {

    public List<Map<String, Object>> findAll() throws SQLException {
        String sql = """
                SELECT id, inspection_id, description, state, f1, f2, f3, risk_index
                FROM work_request
                ORDER BY id
                """;

        List<Map<String, Object>> requests = new ArrayList<>();

        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {

            while (resultSet.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", resultSet.getLong("id"));
                row.put("inspectionId", resultSet.getLong("inspection_id"));
                row.put("description", resultSet.getString("description"));
                row.put("state", resultSet.getString("state"));
                row.put("f1", resultSet.getDouble("f1"));
                row.put("f2", resultSet.getDouble("f2"));
                row.put("f3", resultSet.getDouble("f3"));
                row.put("riskIndex", resultSet.getDouble("risk_index"));
                requests.add(row);
            }
        }

        return requests;
    }
    public void create(long inspectionId, String description,
                       double f1, double f2, double f3) throws SQLException {
        if (inspectionId <= 0 || description == null || description.isBlank()) {
            throw new IllegalArgumentException("Вкажіть огляд та опис заявки");
        }

        double riskIndex = ua.edu.nupp.kpp.server.RiskCalculator.calculate(f1, f2, f3);

        String sql = """
                INSERT INTO work_request
                    (inspection_id, description, state, f1, f2, f3, risk_index)
                VALUES (?, ?, 'CREATED', ?, ?, ?, ?)
                """;

        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, inspectionId);
            statement.setString(2, description.trim());
            statement.setDouble(3, f1);
            statement.setDouble(4, f2);
            statement.setDouble(5, f3);
            statement.setDouble(6, riskIndex);
            statement.executeUpdate();
        }
    }

    public boolean changeState(long id, String from, String to) throws SQLException {
        if (!ua.edu.nupp.kpp.server.WorkRequestLifecycle.canTransition(from, to)) {
            throw new IllegalArgumentException("Недопустимий перехід між станами заявки");
        }

        String sql = """
                UPDATE work_request
                SET state = ?
                WHERE id = ? AND state = ?
                """;

        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, to);
            statement.setLong(2, id);
            statement.setString(3, from);
            return statement.executeUpdate() == 1;
        }
    }
    public boolean update(long id, long inspectionId, String description,
                          double f1, double f2, double f3) throws SQLException {
        double risk = ua.edu.nupp.kpp.server.RiskCalculator.calculate(f1, f2, f3);
        String sql = "UPDATE work_request SET inspection_id=?, description=?, f1=?, f2=?, f3=?, risk_index=? WHERE id=?";
        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, inspectionId);
            statement.setString(2, description);
            statement.setDouble(3, f1);
            statement.setDouble(4, f2);
            statement.setDouble(5, f3);
            statement.setDouble(6, risk);
            statement.setLong(7, id);
            return statement.executeUpdate() == 1;
        }
    }

    public boolean delete(long id) throws SQLException {
        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM work_request WHERE id=?")) {
            statement.setLong(1, id);
            return statement.executeUpdate() == 1;
        }
    }
}