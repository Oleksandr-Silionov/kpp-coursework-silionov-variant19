package ua.edu.nupp.kpp.server.dao;

import ua.edu.nupp.kpp.server.DBUtil;
import ua.edu.nupp.kpp.server.model.Tree;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class TreeDao {

    public List<Tree> findAll() throws SQLException {
        String sql = """
                SELECT id, inventory_number, species, location
                FROM tree
                ORDER BY id
                """;

        List<Tree> trees = new ArrayList<>();

        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {

            while (resultSet.next()) {
                trees.add(new Tree(
                        resultSet.getLong("id"),
                        resultSet.getString("inventory_number"),
                        resultSet.getString("species"),
                        resultSet.getString("location")
                ));
            }
        }

        return trees;
    }
    public void insert(Tree tree) throws SQLException {
        String sql = "INSERT INTO tree (inventory_number, species, location) VALUES (?, ?, ?)";

        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, tree.getInventoryNumber());
            statement.setString(2, tree.getSpecies());
            statement.setString(3, tree.getLocation());
            statement.executeUpdate();
        }
    }
    public boolean update(long id, Tree tree) throws SQLException {
        String sql = """
                UPDATE tree
                SET inventory_number = ?, species = ?, location = ?
                WHERE id = ?
                """;

        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, tree.getInventoryNumber());
            statement.setString(2, tree.getSpecies());
            statement.setString(3, tree.getLocation());
            statement.setLong(4, id);
            return statement.executeUpdate() == 1;
        }
    }

    public boolean delete(long id) throws SQLException {
        String sql = "DELETE FROM tree WHERE id = ?";

        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            return statement.executeUpdate() == 1;
        }
    }
}