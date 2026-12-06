package ua.edu.nupp.kpp.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import javafx.application.Application;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.concurrent.Task;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class MainApp extends Application {

    private static final String SERVER_URL = "http://localhost:8080/server";

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newHttpClient();

    @Override
    public void start(Stage stage) {
        Map<String, String> treeColumns = columns(
                "ID", "id",
                "Інвентарний номер", "inventoryNumber",
                "Вид", "species",
                "Місцезнаходження", "location"
        );

        Map<String, String> inspectionColumns = columns(
                "ID", "id",
                "ID дерева", "treeId",
                "Дата огляду", "inspectionDate",
                "Оцінка стану", "conditionScore",
                "Примітки", "notes"
        );

        Map<String, String> requestColumns = columns(
                "ID", "id",
                "ID огляду", "inspectionId",
                "Опис", "description",
                "Стан", "state",
                "F1", "f1",
                "F2", "f2",
                "F3", "f3",
                "Індекс ризику", "riskIndex"
        );

        Map<String, String> orderColumns = columns(
                "ID", "id",
                "ID заявки", "workRequestId",
                "Опис", "description",
                "Запланована дата", "plannedDate",
                "Дата виконання", "completedDate",
                "Виконавець", "executor"
        );

        var treesTable = createTable(treeColumns);
        var inspectionsTable = createTable(inspectionColumns);
        var requestsTable = createTable(requestColumns);
        var ordersTable = createTable(orderColumns);

        Label treesStatus = new Label();
        Label inspectionsStatus = new Label();
        Label requestsStatus = new Label();
        Label ordersStatus = new Label();

        loadTable(treesTable, treeColumns, "/trees", treesStatus);
        loadTable(inspectionsTable, inspectionColumns, "/inspections", inspectionsStatus);
        loadTable(requestsTable, requestColumns, "/work-requests", requestsStatus);
        loadTable(ordersTable, orderColumns, "/work-orders", ordersStatus);

        Button importButton = new Button("Імпортувати CSV");
        ProgressBar progress = new ProgressBar(0);
        Label status = new Label("CSV не імпортовано");

        importButton.setOnAction(event -> {
            ImportTreesTask task = new ImportTreesTask();

            importButton.setDisable(true);
            progress.progressProperty().bind(task.progressProperty());
            status.textProperty().bind(task.messageProperty());

            task.setOnSucceeded(done -> {
                progress.progressProperty().unbind();
                status.textProperty().unbind();
                progress.setProgress(1);
                status.setText("Додано: " + task.getValue()
                        + ", пропущено: " + task.skipped);

                loadTable(treesTable, treeColumns, "/trees", treesStatus);
                importButton.setDisable(false);
            });

            task.setOnFailed(done -> {
                progress.progressProperty().unbind();
                status.textProperty().unbind();
                status.setText("Додано: " + task.added
                        + ". " + task.getException().getMessage());

                loadTable(treesTable, treeColumns, "/trees", treesStatus);
                importButton.setDisable(false);
            });

            Thread worker = new Thread(task, "csv-import");
            worker.setDaemon(true);
            worker.start();
        });

        Tab treesTab = makeTab("Дерева", treesTable, treesStatus);
        BorderPane treesPane = (BorderPane) treesTab.getContent();
        class TreeActions {
            void send(HttpRequest request) throws IOException, InterruptedException {
                var response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() / 100 != 2) {
                    String message = "HTTP " + response.statusCode();
                    try {
                        JsonNode body = objectMapper.readTree(response.body());
                        if (body != null) {
                            message = body.path("error").asText(message);
                        }
                    } catch (IOException ignored) {
                        // Зберігаємо HTTP-код, якщо відповідь без JSON.
                    }
                    throw new IOException(message);
                }
            }

            void save(boolean editing) {
                var selected = treesTable.getSelectionModel().getSelectedItem();
                if (editing && selected == null) {
                    status.setText("Спочатку виберіть дерево в таблиці");
                    return;
                }

                var dialog = new javafx.scene.control.Dialog<javafx.scene.control.ButtonType>();
                dialog.initOwner(stage);
                dialog.setTitle(editing ? "Редагувати дерево" : "Додати дерево");

                var number = new javafx.scene.control.TextField(
                        editing ? selected.get("inventoryNumber") : "");
                var species = new javafx.scene.control.TextField(
                        editing ? selected.get("species") : "");
                var location = new javafx.scene.control.TextField(
                        editing ? selected.get("location") : "");

                var form = new javafx.scene.layout.GridPane();
                form.setHgap(10);
                form.setVgap(8);
                form.addRow(0, new Label("Інвентарний номер"), number);
                form.addRow(1, new Label("Вид"), species);
                form.addRow(2, new Label("Місцезнаходження"), location);

                var saveButton = new javafx.scene.control.ButtonType(
                        "Зберегти", javafx.scene.control.ButtonBar.ButtonData.OK_DONE);
                dialog.getDialogPane().setContent(form);
                dialog.getDialogPane().getButtonTypes().addAll(
                        saveButton, javafx.scene.control.ButtonType.CANCEL);

                dialog.getDialogPane().lookupButton(saveButton).disableProperty().bind(
                        javafx.beans.binding.Bindings.createBooleanBinding(
                                () -> number.getText().isBlank()
                                        || species.getText().isBlank()
                                        || location.getText().isBlank(),
                                number.textProperty(), species.textProperty(), location.textProperty()
                        )
                );

                if (dialog.showAndWait().orElse(null) != saveButton) {
                    return;
                }

                try {
                    var tree = Map.of(
                            "inventoryNumber", number.getText().trim(),
                            "species", species.getText().trim(),
                            "location", location.getText().trim()
                    );
                    String url = SERVER_URL + "/trees";
                    if (editing) {
                        url += "?id=" + selected.get("id");
                    }

                    var request = HttpRequest.newBuilder(URI.create(url))
                            .header("Content-Type", "application/json")
                            .method(editing ? "PUT" : "POST",
                                    HttpRequest.BodyPublishers.ofString(
                                            objectMapper.writeValueAsString(tree)))
                            .build();

                    send(request);
                    loadTable(treesTable, treeColumns, "/trees", treesStatus);
                    status.setText((editing ? "Оновлено дерево " : "Додано дерево ")
                            + tree.get("inventoryNumber"));
                } catch (IOException e) {
                    status.setText("Помилка збереження: " + e.getMessage());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    status.setText("Збереження перервано");
                }
            }

            void deleteSelected() {
                var selected = treesTable.getSelectionModel().getSelectedItem();
                if (selected == null) {
                    status.setText("Спочатку виберіть дерево в таблиці");
                    return;
                }

                String number = selected.get("inventoryNumber");
                var dialog = new javafx.scene.control.Alert(
                        javafx.scene.control.Alert.AlertType.CONFIRMATION);
                dialog.initOwner(stage);
                dialog.setTitle("Видалення дерева");
                dialog.setHeaderText("Видалити дерево " + number + "?");

                if (dialog.showAndWait().orElse(null) != javafx.scene.control.ButtonType.OK) {
                    return;
                }

                try {
                    var request = HttpRequest.newBuilder(
                                    URI.create(SERVER_URL + "/trees?id=" + selected.get("id")))
                            .DELETE()
                            .build();

                    send(request);
                    loadTable(treesTable, treeColumns, "/trees", treesStatus);
                    status.setText("Видалено дерево " + number);
                } catch (IOException e) {
                    status.setText("Помилка видалення: " + e.getMessage());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    status.setText("Видалення перервано");
                }
            }
        }

        var actions = new TreeActions();
        Button addButton = new Button("Додати");
        Button editButton = new Button("Редагувати");
        Button deleteButton = new Button("Видалити");

        addButton.setOnAction(event -> actions.save(false));
        editButton.setOnAction(event -> actions.save(true));
        deleteButton.setOnAction(event -> actions.deleteSelected());

        var actionBar = new HBox(10, addButton, editButton, deleteButton);
        actionBar.disableProperty().bind(importButton.disableProperty());
        treesPane.setTop(new javafx.scene.layout.VBox(
                6, actionBar, new HBox(10, importButton, progress, status)
        ));

        TabPane tabs = new TabPane(
                treesTab,
                makeTab("Огляди", inspectionsTable, inspectionsStatus),
                makeTab("Заявки на роботи", requestsTable, requestsStatus),
                makeTab("Наряди", ordersTable, ordersStatus)
        );

        Button createRequest = new Button("Створити заявку");
        Button changeState = new Button("Змінити стан");

        Tab requestsTab = tabs.getTabs().get(2);
        BorderPane requestsPane = (BorderPane) requestsTab.getContent();
        requestsPane.setTop(new HBox(10, createRequest, changeState));

        createRequest.setOnAction(event -> {
            var inspectionIds = javafx.collections.FXCollections.<String>observableArrayList();
            for (var inspection : inspectionsTable.getItems()) {
                inspectionIds.add(inspection.get("id"));
            }

            if (inspectionIds.isEmpty()) {
                requestsStatus.setText("Для створення заявки потрібен огляд");
                return;
            }

            var inspectionId = new javafx.scene.control.ComboBox<>(inspectionIds);
            inspectionId.getSelectionModel().selectFirst();

            var description = new javafx.scene.control.TextField();
            var f1 = new javafx.scene.control.Spinner<Integer>(0, 100, 80);
            var f2 = new javafx.scene.control.Spinner<Integer>(0, 100, 60);
            var f3 = new javafx.scene.control.Spinner<Integer>(0, 100, 90);

            var form = new javafx.scene.layout.GridPane();
            form.setHgap(10);
            form.setVgap(8);
            form.addRow(0, new Label("ID огляду"), inspectionId);
            form.addRow(1, new Label("Опис заявки"), description);
            form.addRow(2, new Label("F1 — стан дерева"), f1);
            form.addRow(3, new Label("F2 — інтенсивність перебування людей"), f2);
            form.addRow(4, new Label("F3 — терміновість втручання"), f3);

            var dialog = new javafx.scene.control.Dialog<javafx.scene.control.ButtonType>();
            dialog.initOwner(stage);
            dialog.setTitle("Створити заявку");
            dialog.getDialogPane().setContent(form);

            var save = new javafx.scene.control.ButtonType(
                    "Створити", javafx.scene.control.ButtonBar.ButtonData.OK_DONE);
            dialog.getDialogPane().getButtonTypes().addAll(
                    save, javafx.scene.control.ButtonType.CANCEL);
            dialog.getDialogPane().lookupButton(save).disableProperty().bind(
                    javafx.beans.binding.Bindings.createBooleanBinding(
                            () -> description.getText().isBlank(), description.textProperty())
            );

            if (dialog.showAndWait().orElse(null) != save) {
                return;
            }

            try {
                var body = Map.of(
                        "inspectionId", Long.parseLong(inspectionId.getValue()),
                        "description", description.getText().trim(),
                        "f1", f1.getValue(),
                        "f2", f2.getValue(),
                        "f3", f3.getValue()
                );

                var request = HttpRequest.newBuilder(URI.create(SERVER_URL + "/work-requests"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                        .build();

                actions.send(request);
                if (loadTable(requestsTable, requestColumns, "/work-requests", requestsStatus)) {
                    requestsStatus.setText("Заявку створено");
                }
            } catch (IOException e) {
                requestsStatus.setText("Помилка створення заявки: " + e.getMessage());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                requestsStatus.setText("Створення заявки перервано");
            }
        });

        changeState.disableProperty().bind(
                requestsTable.getSelectionModel().selectedItemProperty().isNull()
        );

        changeState.setOnAction(event -> {
            var selected = requestsTable.getSelectionModel().getSelectedItem();
            String from = selected.get("state");
            String to = switch (from) {
                case "CREATED" -> "VERIFIED";
                case "VERIFIED" -> "PLANNED";
                case "PLANNED" -> "COMPLETED";
                default -> null;
            };

            if (to == null) {
                requestsStatus.setText("Для стану " + from + " наступного переходу немає");
                return;
            }

            var confirm = new javafx.scene.control.Alert(
                    javafx.scene.control.Alert.AlertType.CONFIRMATION);
            confirm.initOwner(stage);
            confirm.setTitle("Змінити стан заявки");
            confirm.setHeaderText("Заявка №" + selected.get("id") + ": " + from + " → " + to);

            if (confirm.showAndWait().orElse(null) != javafx.scene.control.ButtonType.OK) {
                return;
            }

            try {
                String url = SERVER_URL + "/work-requests?id=" + selected.get("id");
                var body = Map.of("from", from, "to", to);
                var request = HttpRequest.newBuilder(URI.create(url))
                        .header("Content-Type", "application/json")
                        .PUT(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                        .build();

                actions.send(request);
                if (loadTable(requestsTable, requestColumns, "/work-requests", requestsStatus)) {
                    requestsStatus.setText("Заявка №" + selected.get("id") + ": " + to);
                }
            } catch (IOException e) {
                requestsStatus.setText("Помилка зміни стану: " + e.getMessage());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                requestsStatus.setText("Зміну стану перервано");
            }
        });
        class RecordEditor {
            void install(int tabIndex, String endpoint, TableView<Map<String,String>> table,
                         Map<String,String> fields, Label message, boolean allowCreate) {
                BorderPane pane = (BorderPane) tabs.getTabs().get(tabIndex).getContent();
                var bar = new HBox(10);
                if (pane.getTop() != null) {
                    var previous = pane.getTop();
                    pane.setTop(null);
                    bar.getChildren().add(previous);
                }
                Button add = new Button("Додати");
                Button edit = new Button("Редагувати");
                Button remove = new Button("Видалити");
                if (allowCreate) bar.getChildren().add(add);
                bar.getChildren().addAll(edit, remove);
                pane.setTop(bar);
                edit.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
                remove.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());

                add.setOnAction(e -> save(endpoint, table, fields, message, null));
                edit.setOnAction(e -> save(endpoint, table, fields, message, table.getSelectionModel().getSelectedItem()));
                remove.setOnAction(e -> {
                    String id = table.getSelectionModel().getSelectedItem().get("id");
                    var confirm = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.CONFIRMATION);
                    confirm.initOwner(stage);
                    confirm.setHeaderText("Видалити запис №" + id + "?");
                    if (confirm.showAndWait().orElse(null) == javafx.scene.control.ButtonType.OK) {
                        submit(HttpRequest.newBuilder(URI.create(SERVER_URL + endpoint + "?id=" + id))
                                .DELETE().build(), endpoint, table, fields, message);
                    }
                });
            }

            void save(String endpoint, TableView<Map<String,String>> table, Map<String,String> fields,
                      Label message, Map<String,String> selected) {
                var dialog = new javafx.scene.control.Dialog<javafx.scene.control.ButtonType>();
                dialog.initOwner(stage);
                dialog.setTitle(selected == null ? "Новий запис" : "Редагування запису");
                var form = new javafx.scene.layout.GridPane();
                form.setVgap(8);
                form.setHgap(10);
                var inputs = new LinkedHashMap<String, javafx.scene.control.TextField>();
                fields.forEach((label, key) -> {
                    if (List.of("id", "state", "riskIndex").contains(key)) return;
                    var input = new javafx.scene.control.TextField(selected == null ? "" : selected.get(key));
                    if (key.endsWith("Date")) input.setPromptText("РРРР-ММ-ДД");
                    form.addRow(inputs.size(), new Label(label), input);
                    inputs.put(key, input);
                });
                dialog.getDialogPane().setContent(form);
                dialog.getDialogPane().getButtonTypes().addAll(javafx.scene.control.ButtonType.OK,
                        javafx.scene.control.ButtonType.CANCEL);
                if (dialog.showAndWait().orElse(null) != javafx.scene.control.ButtonType.OK) return;
                try {
                    Map<String,Object> data = new LinkedHashMap<>();
                    for (var entry : inputs.entrySet()) {
                        String key = entry.getKey();
                        String value = entry.getValue().getText().trim();
                        switch (key) {
                            case "treeId", "inspectionId", "workRequestId" -> data.put(key, Long.parseLong(value));
                            case "conditionScore" -> data.put(key, Integer.parseInt(value));
                            case "f1", "f2", "f3" -> data.put(key, Double.parseDouble(value.replace(',', '.')));
                            default -> data.put(key, value);
                        }
                    }
                    String url = SERVER_URL + endpoint + (selected == null ? "" : "?id=" + selected.get("id"));
                    var request = HttpRequest.newBuilder(URI.create(url))
                            .header("Content-Type", "application/json")
                            .method(selected == null ? "POST" : "PUT", HttpRequest.BodyPublishers.ofString(
                                    objectMapper.writeValueAsString(data))).build();
                    submit(request, endpoint, table, fields, message);
                } catch (NumberFormatException e) {
                    message.setText("Перевірте числові поля форми");
                } catch (IOException e) {
                    message.setText("Помилка: " + e.getMessage());
                }
            }

            void submit(HttpRequest request, String endpoint, TableView<Map<String,String>> table,
                        Map<String,String> fields, Label message) {
                try {
                    actions.send(request);
                    loadTable(table, fields, endpoint, message);
                } catch (IOException e) {
                    message.setText("Помилка: " + e.getMessage());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    message.setText("Операцію перервано");
                }
            }
        }
        var editor = new RecordEditor();
        editor.install(1, "/inspections", inspectionsTable, inspectionColumns, inspectionsStatus, true);
        editor.install(2, "/work-requests", requestsTable, requestColumns, requestsStatus, false);
        editor.install(3, "/work-orders", ordersTable, orderColumns, ordersStatus, true);

        stage.setTitle("Догляд за міськими зеленими насадженнями");
        stage.setScene(new Scene(tabs, 1000, 600));
        stage.show();
    }

    private final class ImportTreesTask extends Task<Integer> {

        private int added;
        private int skipped;

        @Override
        protected Integer call() throws IOException, InterruptedException {
            Path file = Path.of("sample-data", "trees.csv");
            List<String> lines = Files.readAllLines(file);

            if (lines.isEmpty()
                    || !lines.get(0).equals("inventory_number;species;location")) {
                throw new IOException("Некоректний заголовок trees.csv");
            }

            List<String> rows = lines.subList(1, lines.size());
            updateProgress(0, Math.max(1, rows.size()));

            URI url = URI.create(SERVER_URL + "/trees");
            HttpRequest listRequest = HttpRequest.newBuilder(url).GET().build();
            var list = httpClient.send(listRequest, HttpResponse.BodyHandlers.ofString());

            if (list.statusCode() != 200) {
                throw new IOException("Завантаження дерев: HTTP " + list.statusCode());
            }

            var existing = new HashSet<String>();
            for (JsonNode tree : objectMapper.readTree(list.body())) {
                existing.add(tree.path("inventoryNumber").asText());
            }

            for (int i = 0; i < rows.size(); i++) {
                String[] fields = rows.get(i).split(";", -1);
                int lineNumber = i + 2;

                if (fields.length != 3 || fields[0].isBlank()
                        || fields[1].isBlank() || fields[2].isBlank()) {
                    throw new IOException("Рядок " + lineNumber
                            + ": очікуються три заповнені поля");
                }

                String number = fields[0].trim();

                if (existing.contains(number)) {
                    skipped++;
                } else {
                    Map<String, String> tree = Map.of(
                            "inventoryNumber", number,
                            "species", fields[1].trim(),
                            "location", fields[2].trim()
                    );

                    HttpRequest request = HttpRequest.newBuilder(url)
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString(
                                    objectMapper.writeValueAsString(tree)
                            ))
                            .build();

                    var response = httpClient.send(
                            request, HttpResponse.BodyHandlers.discarding()
                    );

                    if (response.statusCode() != 201) {
                        throw new IOException("Рядок " + lineNumber + " (" + number
                                + "): HTTP " + response.statusCode());
                    }

                    existing.add(number);
                    added++;
                }

                updateMessage("Опрацьовано " + (i + 1) + " з " + rows.size());
                updateProgress(i + 1, rows.size());
            }

            return added;
        }
    }

    private Map<String, String> columns(String... pairs) {
        Map<String, String> result = new LinkedHashMap<>();

        for (int i = 0; i < pairs.length; i += 2) {
            result.put(pairs[i], pairs[i + 1]);
        }

        return result;
    }

    private TableView<Map<String, String>> createTable(Map<String, String> columns) {
        TableView<Map<String, String>> table = new TableView<>();

        columns.forEach((title, field) -> {
            TableColumn<Map<String, String>, String> column = new TableColumn<>(title);
            column.setCellValueFactory(cell ->
                    new ReadOnlyStringWrapper(cell.getValue().getOrDefault(field, ""))
            );
            table.getColumns().add(column);
        });

        return table;
    }

    private Tab makeTab(String title, TableView<Map<String, String>> table, Label status) {
        BorderPane pane = new BorderPane();
        pane.setCenter(table);
        pane.setBottom(status);

        Tab tab = new Tab(title, pane);
        tab.setClosable(false);
        return tab;
    }

    private boolean loadTable(
            TableView<Map<String, String>> table,
            Map<String, String> columns,
            String endpoint,
            Label status
    ) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(SERVER_URL + endpoint))
                    .GET()
                    .build();

            var response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() != 200) {
                throw new IOException("HTTP " + response.statusCode());
            }

            JsonNode data = objectMapper.readTree(response.body());
            List<Map<String, String>> rows = new ArrayList<>();

            for (JsonNode item : data) {
                Map<String, String> row = new LinkedHashMap<>();
                for (String field : columns.values()) {
                    row.put(field, item.path(field).asText(""));
                }
                rows.add(row);
            }

            table.getItems().setAll(rows);
            status.setText("Завантажено записів: " + rows.size());
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            status.setText("Завантаження перервано");
        } catch (IOException e) {
            status.setText("Не вдалося завантажити дані: " + e.getMessage());
        }

        return false;
    }

    public static void main(String[] args) {
        launch(args);
    }
}