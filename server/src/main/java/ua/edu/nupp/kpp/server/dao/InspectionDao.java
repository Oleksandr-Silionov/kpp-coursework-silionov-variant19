package ua.edu.nupp.kpp.server.dao;

import ua.edu.nupp.kpp.server.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class InspectionDao {

    public List<Map<String, Object>> findAll() throws SQLException {
        String sql = """
                SELECT id, tree_id, inspection_date, condition_score, notes
                FROM inspection
                ORDER BY id
                """;

        List<Map<String, Object>> inspections = new ArrayList<>();

        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {

            while (resultSet.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", resultSet.getLong("id"));
                row.put("treeId", resultSet.getLong("tree_id"));
                row.put("inspectionDate", resultSet.getString("inspection_date"));
                row.put("conditionScore", resultSet.getInt("condition_score"));
                row.put("notes", resultSet.getString("notes"));
                inspections.add(row);
            }
        }
        return inspections;
    }

    public void create(long treeId, LocalDate date, int score, String notes)
            throws SQLException {
        String sql = """
                INSERT INTO inspection (tree_id, inspection_date, condition_score, notes)
                VALUES (?, ?, ?, ?)
                """;

        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            setFields(statement, treeId, date, score, notes);
            statement.executeUpdate();
        }
    }

    public boolean update(long id, long treeId, LocalDate date, int score, String notes)
            throws SQLException {
        String sql = """
                UPDATE inspection
                SET tree_id = ?, inspection_date = ?, condition_score = ?, notes = ?
                WHERE id = ?
                """;

        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            setFields(statement, treeId, date, score, notes);
            statement.setLong(5, id);
            return statement.executeUpdate() == 1;
        }
    }

    public boolean delete(long id) throws SQLException {
        String sql = "DELETE FROM inspection WHERE id = ?";

        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            return statement.executeUpdate() == 1;
        }
    }

    private void setFields(PreparedStatement statement, long treeId,
                           LocalDate date, int score, String notes) throws SQLException {
        statement.setLong(1, treeId);
        statement.setDate(2, java.sql.Date.valueOf(date));
        statement.setInt(3, score);
        statement.setString(4, notes);
    }
}