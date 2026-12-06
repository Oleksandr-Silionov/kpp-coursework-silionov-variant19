package ua.edu.nupp.kpp.server.servlet;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import ua.edu.nupp.kpp.server.dao.TreeDao;
import ua.edu.nupp.kpp.server.model.Tree;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Map;

@WebServlet("/trees")
public class TreeServlet extends HttpServlet {

    private final TreeDao treeDao = new TreeDao();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    protected void doGet(HttpServletRequest request,
                         HttpServletResponse response) throws IOException {
        try {
            writeJson(response, HttpServletResponse.SC_OK, treeDao.findAll());
        } catch (SQLException e) {
            databaseError(response, e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request,
                          HttpServletResponse response) throws IOException {
        Tree tree = readTree(request, response);
        if (tree == null) {
            return;
        }

        try {
            treeDao.insert(tree);
            response.setStatus(HttpServletResponse.SC_CREATED);
        } catch (SQLException e) {
            databaseError(response, e);
        }
    }

    @Override
    protected void doPut(HttpServletRequest request,
                         HttpServletResponse response) throws IOException {
        Long id = readId(request, response);
        if (id == null) {
            return;
        }

        Tree tree = readTree(request, response);
        if (tree == null) {
            return;
        }

        try {
            finishChange(response, treeDao.update(id, tree));
        } catch (SQLException e) {
            databaseError(response, e);
        }
    }

    @Override
    protected void doDelete(HttpServletRequest request,
                            HttpServletResponse response) throws IOException {
        Long id = readId(request, response);
        if (id == null) {
            return;
        }

        try {
            finishChange(response, treeDao.delete(id));
        } catch (SQLException e) {
            databaseError(response, e);
        }
    }

    private Long readId(HttpServletRequest request,
                        HttpServletResponse response) throws IOException {
        try {
            long id = Long.parseLong(request.getParameter("id"));
            if (id > 0) {
                return id;
            }
        } catch (NumberFormatException ignored) {
            // Відсутній або некоректний параметр id.
        }

        writeJson(response, HttpServletResponse.SC_BAD_REQUEST,
                Map.of("error", "Параметр id має бути додатним цілим числом"));
        return null;
    }

    private Tree readTree(HttpServletRequest request,
                          HttpServletResponse response) throws IOException {
        Tree tree;
        try {
            tree = objectMapper.readValue(request.getInputStream(), Tree.class);
        } catch (JsonProcessingException e) {
            writeJson(response, HttpServletResponse.SC_BAD_REQUEST,
                    Map.of("error", "Некоректний JSON"));
            return null;
        }

        if (tree == null
                || tree.getInventoryNumber() == null || tree.getInventoryNumber().isBlank()
                || tree.getSpecies() == null || tree.getSpecies().isBlank()
                || tree.getLocation() == null || tree.getLocation().isBlank()) {
            writeJson(response, HttpServletResponse.SC_BAD_REQUEST,
                    Map.of("error", "Заповніть інвентарний номер, вид і місцезнаходження"));
            return null;
        }

        return tree;
    }

    private void finishChange(HttpServletResponse response,
                              boolean changed) throws IOException {
        if (changed) {
            response.setStatus(HttpServletResponse.SC_NO_CONTENT);
        } else {
            writeJson(response, HttpServletResponse.SC_NOT_FOUND,
                    Map.of("error", "Дерево з таким id не знайдено"));
        }
    }

    private void databaseError(HttpServletResponse response,
                               SQLException e) throws IOException {
        getServletContext().log("Помилка операції з таблицею tree", e);

        String state = e.getSQLState();
        if (state != null && state.startsWith("23")) {
            writeJson(response, HttpServletResponse.SC_CONFLICT,
                    Map.of("error", "Конфлікт даних: перевірте номер дерева та пов’язані записи"));
        } else {
            writeJson(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    Map.of("error", "Помилка бази даних"));
        }
    }

    private void writeJson(HttpServletResponse response, int status,
                           Object body) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getOutputStream(), body);
    }
}