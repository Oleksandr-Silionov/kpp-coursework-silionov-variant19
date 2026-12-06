package ua.edu.nupp.kpp.server.servlet;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ua.edu.nupp.kpp.server.dao.WorkRequestDao;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Map;

@WebServlet("/work-requests")
public class WorkRequestServlet extends HttpServlet {

    private final WorkRequestDao dao = new WorkRequestDao();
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
    protected void doPost(HttpServletRequest request,
                          HttpServletResponse response) throws IOException {
        try {
            JsonNode body = readBody(request);
            JsonNode inspectionId = body.path("inspectionId");

            if (!inspectionId.isIntegralNumber() || !inspectionId.canConvertToLong()
                    || inspectionId.longValue() <= 0) {
                throw new IllegalArgumentException("Вкажіть коректний ID огляду");
            }

            dao.create(
                    inspectionId.longValue(),
                    requiredText(body, "description"),
                    requiredNumber(body, "f1"),
                    requiredNumber(body, "f2"),
                    requiredNumber(body, "f3")
            );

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
            JsonNode body = readBody(request);
            if (!body.has("from") && !body.has("to")) {
                JsonNode inspection = body.path("inspectionId");
                if (!inspection.isIntegralNumber() || !inspection.canConvertToLong() || inspection.longValue() <= 0) {
                    throw new IllegalArgumentException("Вкажіть ID огляду");
                }
                boolean updated = dao.update(id, inspection.longValue(), requiredText(body, "description"),
                        requiredNumber(body, "f1"), requiredNumber(body, "f2"), requiredNumber(body, "f3"));
                if (updated) response.setStatus(204);
                else writeError(response, 404, "Заявку не знайдено");
                return;
            }
            String from = requiredText(body, "from");
            String to = requiredText(body, "to");

            if (dao.changeState(id, from, to)) {
                response.setStatus(HttpServletResponse.SC_NO_CONTENT);
            } else {
                writeError(response, HttpServletResponse.SC_CONFLICT,
                        "Заявку не знайдено або її стан уже змінився");
            }
        } catch (IllegalArgumentException e) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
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
            throw new IllegalArgumentException("ID заявки має бути додатним цілим числом", e);
        }
        throw new IllegalArgumentException("ID заявки має бути додатним цілим числом");
    }

    private String requiredText(JsonNode body, String field) {
        JsonNode value = body.path(field);
        if (!value.isTextual() || value.textValue().isBlank()) {
            throw new IllegalArgumentException("Заповніть поле " + field);
        }
        return value.textValue().trim();
    }

    private double requiredNumber(JsonNode body, String field) {
        JsonNode value = body.path(field);
        if (!value.isNumber()) {
            throw new IllegalArgumentException("Поле " + field + " має містити число");
        }
        return value.doubleValue();
    }

    private void databaseError(HttpServletResponse response,
                               SQLException e) throws IOException {
        getServletContext().log("Помилка операції із заявкою на роботи", e);

        String state = e.getSQLState();
        if (state != null && state.startsWith("23")) {
            writeError(response, HttpServletResponse.SC_CONFLICT,
                    "Перевірте, чи існує вибраний огляд і чи дані не порушують обмежень бази");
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