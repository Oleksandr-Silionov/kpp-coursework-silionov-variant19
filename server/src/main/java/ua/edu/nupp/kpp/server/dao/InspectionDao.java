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
}