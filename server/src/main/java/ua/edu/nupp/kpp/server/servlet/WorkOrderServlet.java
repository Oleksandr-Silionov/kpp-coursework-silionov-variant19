package ua.edu.nupp.kpp.server.servlet;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ua.edu.nupp.kpp.server.dao.WorkOrderDao;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Map;

@WebServlet("/work-orders")
public class WorkOrderServlet extends HttpServlet {

    private final WorkOrderDao dao = new WorkOrderDao();
    private final ObjectMapper mapper = new ObjectMapper();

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
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        save(request, response, false);
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response) throws IOException {
        save(request, response, true);
    }

    private void save(HttpServletRequest request, HttpServletResponse response, boolean editing) throws IOException {
        try {
            Long id = editing ? readId(request) : null;
            JsonNode body = readBody(request);
            JsonNode parent = body.path("workRequestId");
            if (!parent.isIntegralNumber() || !parent.canConvertToLong() || parent.longValue() <= 0) {
                throw new IllegalArgumentException("Вкажіть ID заявки");
            }
            var planned = java.time.LocalDate.parse(requiredText(body, "plannedDate"));
            String end = body.path("completedDate").asText("").trim();
            var completed = end.isEmpty() ? null : java.time.LocalDate.parse(end);
            if (completed != null && completed.isBefore(planned)) {
                throw new IllegalArgumentException("Дата виконання передує запланованій даті");
            }
            boolean saved = dao.save(id, parent.longValue(), requiredText(body, "description"),
                    planned, completed, requiredText(body, "executor"));
            if (saved) response.setStatus(editing ? 204 : 201);
            else writeError(response, 404, "Наряд не знайдено");
        } catch (java.time.format.DateTimeParseException e) {
            writeError(response, 400, "Формат дати: РРРР-ММ-ДД");
        } catch (IllegalArgumentException e) {
            writeError(response, 400, e.getMessage());
        } catch (SQLException e) {
            databaseError(response, e);
        }
    }
    private JsonNode readBody(HttpServletRequest request) throws IOException {
        JsonNode body;
        try {
            body = mapper.readTree(request.getInputStream());
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Некоректний JSON", e);
        }

        if (body == null || !body.isObject()) {
            throw new IllegalArgumentException("Очікується JSON-об’єкт");
        }
        return body;
    }

    private long readId(HttpServletRequest request) {
        String value = request.getParameter("id");
        try {
            long id = Long.parseLong(value);
            if (id > 0) {
                return id;
            }
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("ID наряду має бути додатним цілим числом", e);
        }
        throw new IllegalArgumentException("ID наряду має бути додатним цілим числом");
    }

    private String requiredText(JsonNode body, String field) {
        JsonNode value = body.path(field);
        if (!value.isTextual() || value.textValue().isBlank()) {
            throw new IllegalArgumentException("Заповніть поле " + field);
        }
        return value.textValue().trim();
    }

    private void databaseError(HttpServletResponse response,
                               SQLException e) throws IOException {
        getServletContext().log("Помилка операції з нарядом", e);

        String state = e.getSQLState();
        if (state != null && state.startsWith("23")) {
            writeError(response, HttpServletResponse.SC_CONFLICT,
                    "Перевірте, чи існує вибрана заявка і чи дані не порушують обмежень бази");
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
    @Override
    protected void doDelete(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            if (dao.delete(readId(request))) response.setStatus(204);
            else writeError(response, 404, "Запис не знайдено");
        } catch (IllegalArgumentException e) {
            writeError(response, 400, e.getMessage());
        } catch (SQLException e) {
            databaseError(response, e);
        }
    }

}