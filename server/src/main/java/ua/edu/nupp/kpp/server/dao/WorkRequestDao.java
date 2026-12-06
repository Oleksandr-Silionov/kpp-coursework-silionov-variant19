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
}