package ua.edu.nupp.kpp.server.servlet;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ua.edu.nupp.kpp.server.dao.InspectionDao;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;

@WebServlet("/inspections")
public class InspectionServlet extends HttpServlet {

    private final InspectionDao dao = new InspectionDao();
    private final ObjectMapper mapper = new ObjectMapper();

    private record InspectionInput(long treeId, LocalDate date, int score, String notes) {
    }

    @Override
    protected void doGet(HttpServletRequest request,
                         HttpServletResponse response) throws IOException {
        try {
            writeJson(response, HttpServletResponse.SC_OK, dao.findAll());
        } catch (SQLException e) {
            databaseError(response, e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request,
                          HttpServletResponse response) throws IOException {
        try {
            InspectionInput input = readInspection(request);
            dao.create(input.treeId(), input.date(), input.score(), input.notes());
            response.setStatus(HttpServletResponse.SC_CREATED);
        } catch (IllegalArgumentException e) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (SQLException e) {
            databaseError(response, e);
        }
    }

    @Override
    protected void doPut(HttpServletRequest request,
                         HttpServletResponse response) throws IOException {
        try {
            long id = readId(request);
            InspectionInput input = readInspection(request);
            boolean updated = dao.update(
                    id, input.treeId(), input.date(), input.score(), input.notes()
            );
            finishChange(response, updated);
        } catch (IllegalArgumentException e) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (SQLException e) {
            databaseError(response, e);
        }
    }

    @Override
    protected void doDelete(HttpServletRequest request,
                            HttpServletResponse response) throws IOException {
        try {
            long id = readId(request);
            finishChange(response, dao.delete(id));
        } catch (IllegalArgumentException e) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (SQLException e) {
            databaseError(response, e);
        }
    }

    private InspectionInput readInspection(HttpServletRequest request) throws IOException {
        JsonNode body;
        try {
            body = mapper.readTree(request.getInputStream());
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Некоректний JSON", e);
        }

        if (body == null || !body.isObject()) {
            throw new IllegalArgumentException("Очікується JSON-об’єкт з даними огляду");
        }

        JsonNode treeId = body.path("treeId");
        if (!treeId.isIntegralNumber() || !treeId.canConvertToLong()
                || treeId.longValue() <= 0) {
            throw new IllegalArgumentException("Вкажіть коректний ID дерева");
        }

        JsonNode score = body.path("conditionScore");
        if (!score.isIntegralNumber() || !score.canConvertToInt()
                || score.intValue() < 0 || score.intValue() > 100) {
            throw new IllegalArgumentException("Оцінка стану має бути цілим числом від 0 до 100");
        }

        LocalDate date;
        try {
            date = LocalDate.parse(body.path("inspectionDate").asText(""));
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Вкажіть дату у форматі РРРР-ММ-ДД", e);
        }

        JsonNode notes = body.path("notes");
        if (!notes.isMissingNode() && !notes.isNull() && !notes.isTextual()) {
            throw new IllegalArgumentException("Примітки мають бути текстом");
        }

        return new InspectionInput(
                treeId.longValue(), date, score.intValue(), notes.asText("").trim()
        );
    }

    private long readId(HttpServletRequest request) {
        try {
            long id = Long.parseLong(request.getParameter("id"));
            if (id > 0) {
                return id;
            }
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("ID огляду має бути додатним цілим числом", e);
        }
        throw new IllegalArgumentException("ID огляду має бути додатним цілим числом");
    }

    private void finishChange(HttpServletResponse response, boolean changed) throws IOException {
        if (changed) {
            response.setStatus(HttpServletResponse.SC_NO_CONTENT);
        } else {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Огляд не знайдено");
        }
    }

    private void databaseError(HttpServletResponse response, SQLException e) throws IOException {
        getServletContext().log("Помилка операції з оглядом", e);

        String state = e.getSQLState();
        if (state != null && state.startsWith("23")) {
            writeError(response, HttpServletResponse.SC_CONFLICT,
                    "Операція порушує зв’язок між записами. Перевірте дерево та пов’язані заявки");
        } else {
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Помилка бази даних");
        }
    }

    private void writeError(HttpServletResponse response, int status,
                            String message) throws IOException {
        writeJson(response, status, Map.of("error", message));
    }

    private void writeJson(HttpServletResponse response, int status,
                           Object body) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        mapper.writeValue(response.getOutputStream(), body);
    }
}