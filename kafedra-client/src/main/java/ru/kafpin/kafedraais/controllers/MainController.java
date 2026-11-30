package ru.kafpin.kafedraais.controllers;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.VBox;
import javafx.scene.layout.HBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import ru.kafpin.kafedraais.dao.*;
import ru.kafpin.kafedraais.models.*;

import java.io.ByteArrayInputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Главный контроллер приложения (Панель администратора).
 */
public class MainController {

    private SectionDAO sectionDAO = new SectionDAO();
    private TeacherDAO teacherDAO = new TeacherDAO();
    private CourseDAO courseDAO = new CourseDAO();
    private MaterialDAO materialDAO = new MaterialDAO();
    private StatsDAO statsDAO = new StatsDAO();
    private AuditDAO auditDAO = new AuditDAO();

    // --- Sections ---
    @FXML private TableView<Section> sectionsTable;
    @FXML private TableColumn<Section, String> sectionNameCol;
    @FXML private TableColumn<Section, String> sectionDescCol;

    // --- Teachers ---
    @FXML private TableView<Teacher> teachersTable;
    @FXML private TableColumn<Teacher, String> teacherNameCol;
    @FXML private TableColumn<Teacher, String> teacherPositionCol;
    @FXML private TableColumn<Teacher, String> teacherDegreeCol;

    // --- Courses ---
    @FXML private TableView<Course> coursesTable;
    @FXML private TableColumn<Course, String> courseNameCol;
    @FXML private TableColumn<Course, String> courseSemesterCol;

    // --- Materials ---
    @FXML private TableView<Material> materialsTable;
    @FXML private TableColumn<Material, String> materialNameCol;
    @FXML private TableColumn<Material, String> materialFormatCol;

    // --- Statistics ---
    @FXML private Label statsTeachersLabel;
    @FXML private Label statsCoursesLabel;
    @FXML private Label statsMaterialsLabel;

    // --- Audit ---
    @FXML private TableView<AuditLog> auditTable;
    @FXML private TableColumn<AuditLog, Integer> auditIdCol;
    @FXML private TableColumn<AuditLog, String> auditTableCol;
    @FXML private TableColumn<AuditLog, String> auditOpCol;
    @FXML private TableColumn<AuditLog, Integer> auditRecIdCol;
    @FXML private TableColumn<AuditLog, java.sql.Timestamp> auditTimeCol;
    @FXML private TableColumn<AuditLog, String> auditUserCol;

    @FXML
    public void initialize() {
        if (sectionNameCol != null) {
            sectionNameCol.setCellValueFactory(new PropertyValueFactory<>("name"));
            sectionDescCol.setCellValueFactory(new PropertyValueFactory<>("description"));
        }

        if (teacherNameCol != null) {
            teacherNameCol.setCellValueFactory(new PropertyValueFactory<>("fullName"));
            teacherPositionCol.setCellValueFactory(new PropertyValueFactory<>("position"));
            teacherDegreeCol.setCellValueFactory(new PropertyValueFactory<>("academicDegree"));

            teachersTable.setRowFactory(tv -> {
                TableRow<Teacher> row = new TableRow<>();
                row.setOnMouseClicked(event -> {
                    if (event.getClickCount() == 2 && (!row.isEmpty())) {
                        showTeacherCard(row.getItem());
                    }
                });
                return row;
            });
        }

        if (courseNameCol != null) {
            courseNameCol.setCellValueFactory(new PropertyValueFactory<>("courseName"));
            courseSemesterCol.setCellValueFactory(new PropertyValueFactory<>("semester"));
        }

        if (materialNameCol != null) {
            materialNameCol.setCellValueFactory(new PropertyValueFactory<>("materialName"));
            materialFormatCol.setCellValueFactory(new PropertyValueFactory<>("fileExtension"));
        }

        if (auditIdCol != null) {
            auditIdCol.setCellValueFactory(new PropertyValueFactory<>("logId"));
            auditTableCol.setCellValueFactory(new PropertyValueFactory<>("tableName"));
            auditOpCol.setCellValueFactory(new PropertyValueFactory<>("operation"));
            auditRecIdCol.setCellValueFactory(new PropertyValueFactory<>("recordId"));
            auditTimeCol.setCellValueFactory(new PropertyValueFactory<>("logTime"));
            auditUserCol.setCellValueFactory(new PropertyValueFactory<>("changedBy"));
        }

        loadAllData();
        handleRefreshStats();
    }

    @FXML
    private void handleRefreshStats() {
        int[] stats = statsDAO.getDepartmentStats();
        if (statsTeachersLabel != null) statsTeachersLabel.setText(String.valueOf(stats[0]));
        if (statsCoursesLabel != null) statsCoursesLabel.setText(String.valueOf(stats[1]));
        if (statsMaterialsLabel != null) statsMaterialsLabel.setText(String.valueOf(stats[2]));
    }

    private void loadAllData() {
        if (sectionsTable != null) sectionsTable.setItems(FXCollections.observableArrayList(sectionDAO.getAll()));
        if (teachersTable != null) {
            try {
                teachersTable.setItems(FXCollections.observableArrayList(teacherDAO.getAll()));
            } catch (UncheckedIOException | IllegalStateException e) {
                teachersTable.setItems(FXCollections.emptyObservableList());
                showAlert("Ошибка сервера", e.getMessage(), Alert.AlertType.ERROR);
            }
        }
        if (coursesTable != null) coursesTable.setItems(FXCollections.observableArrayList(courseDAO.getAll()));
        if (auditTable != null) auditTable.setItems(FXCollections.observableArrayList(auditDAO.getAll()));
        
        // Materials now depend on selected course
        refreshMaterialsList();
    }

    // --- Course & Materials Interaction ---
    @FXML
    private void handleCourseSelection(MouseEvent event) {
        refreshMaterialsList();
    }

    private void refreshMaterialsList() {
        if (materialsTable == null || coursesTable == null) return;
        Course selected = coursesTable.getSelectionModel().getSelectedItem();
        if (selected != null) {
            List<Material> courseMaterials = materialDAO.getAll().stream()
                    .filter(m -> m.getCourseId() != null && m.getCourseId() == selected.getId())
                    .collect(Collectors.toList());
            materialsTable.setItems(FXCollections.observableArrayList(courseMaterials));
        } else {
            materialsTable.setItems(FXCollections.observableArrayList());
        }
    }

    @FXML
    private void handleAddMaterial() {
        Course selected = coursesTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert("Внимание", "Сначала выберите дисциплину слева для добавления материала.", Alert.AlertType.WARNING);
            return;
        }

        Material tempMaterial = new Material();
        tempMaterial.setCourseId(selected.getId());
        
        boolean okClicked = showMaterialEditDialog(tempMaterial);
        if (okClicked) {
            materialDAO.save(tempMaterial);
            refreshMaterialsList();
            handleRefreshStats();
            loadAllData();
        }
    }

    @FXML
    private void handleDownloadMaterial() {
        Material selectedMaterial = materialsTable.getSelectionModel().getSelectedItem();
        if (selectedMaterial != null) {
            if (selectedMaterial.getFileData() != null) {
                javafx.stage.FileChooser fileChooser = new javafx.stage.FileChooser();
                fileChooser.setTitle("Сохранить файл");
                fileChooser.setInitialFileName(selectedMaterial.getMaterialName() + selectedMaterial.getFileExtension());
                java.io.File file = fileChooser.showSaveDialog(null);
                if (file != null) {
                    try {
                        java.nio.file.Files.write(file.toPath(), selectedMaterial.getFileData());
                        showAlert("Успех", "Файл успешно сохранен!", Alert.AlertType.INFORMATION);
                    } catch (java.io.IOException e) {
                        e.printStackTrace();
                    }
                }
            } else {
                showAlert("Ошибка", "К данному материалу не прикреплен файл.", Alert.AlertType.WARNING);
            }
        } else {
            showAlert("Ничего не выбрано", "Пожалуйста, выберите материал в таблице.", Alert.AlertType.WARNING);
        }
    }

    @FXML
    private void handleDeleteMaterial() {
        int selectedIndex = materialsTable.getSelectionModel().getSelectedIndex();
        if (selectedIndex >= 0) {
            Material selectedMaterial = materialsTable.getItems().get(selectedIndex);
            materialDAO.delete(selectedMaterial.getId());
            refreshMaterialsList();
            handleRefreshStats();
            loadAllData();
        } else {
            showAlert("Ничего не выбрано", "Пожалуйста, выберите материал в таблице.", Alert.AlertType.WARNING);
        }
    }

    private boolean showMaterialEditDialog(Material material) {
        try {
            javafx.fxml.FXMLLoader loader = new javafx.fxml.FXMLLoader(ru.kafpin.kafedraais.HelloApplication.class.getResource("material-form-view.fxml"));
            VBox page = loader.load();
            Stage dialogStage = new Stage();
            dialogStage.setTitle("Управление материалом");
            dialogStage.initModality(Modality.WINDOW_MODAL);
            dialogStage.setScene(new Scene(page));

            ru.kafpin.kafedraais.controllers.MaterialFormController controller = loader.getController();
            controller.setDialogStage(dialogStage);
            controller.setMaterial(material);

            dialogStage.showAndWait();
            return controller.isSaveClicked();
        } catch (java.io.IOException e) {
            e.printStackTrace();
            return false;
        }
    }

    // --- Teacher Card ---
    private void showTeacherCard(Teacher teacher) {
        Stage cardStage = new Stage();
        cardStage.setTitle("Карточка преподавателя: " + teacher.getFullName());
        cardStage.initModality(Modality.APPLICATION_MODAL);

        VBox layout = new VBox(15);
        layout.setStyle("-fx-padding: 20; -fx-background-color: white;");

        HBox topInfo = new HBox(20);
        
        ImageView imageView = new ImageView();
        imageView.setFitWidth(120);
        imageView.setFitHeight(150);
        imageView.setPreserveRatio(true);
        if (teacher.getPhoto() != null && teacher.getPhoto().length > 0) {
            imageView.setImage(new Image(new ByteArrayInputStream(teacher.getPhoto())));
        } else {
            // Плейсхолдер если нет фото
            Label noPhoto = new Label("Нет фото");
            noPhoto.setStyle("-fx-border-color: gray; -fx-padding: 50 30;");
            topInfo.getChildren().add(noPhoto);
        }
        if (imageView.getImage() != null) topInfo.getChildren().add(imageView);

        VBox textInfo = new VBox(10);
        Label nameLbl = new Label(teacher.getFullName());
        nameLbl.setStyle("-fx-font-size: 20; -fx-font-weight: bold;");
        Label posLbl = new Label("Должность: " + teacher.getPosition());
        Label degLbl = new Label("Степень: " + (teacher.getAcademicDegree() != null ? teacher.getAcademicDegree() : "Нет"));
        
        String secName = "Нет";
        if (teacher.getSectionId() != null) {
            Section s = sectionDAO.get(teacher.getSectionId());
            if (s != null) secName = s.getName();
        }
        Label secLbl = new Label("Секция: " + secName);
        
        textInfo.getChildren().addAll(nameLbl, posLbl, degLbl, secLbl);
        topInfo.getChildren().add(textInfo);

        Label coursesTitle = new Label("Читаемые дисциплины:");
        coursesTitle.setStyle("-fx-font-size: 14; -fx-font-weight: bold;");
        
        ListView<String> coursesList = new ListView<>();
        List<String> teacherCourses = courseDAO.getAll().stream()
                .filter(c -> c.getTeacherId() != null && c.getTeacherId() == teacher.getId())
                .map(Course::getCourseName)
                .collect(Collectors.toList());
        if (teacherCourses.isEmpty()) coursesList.getItems().add("Дисциплины не назначены");
        else coursesList.getItems().addAll(teacherCourses);
        coursesList.setPrefHeight(100);

        Button closeBtn = new Button("Закрыть");
        closeBtn.setOnAction(e -> cardStage.close());

        layout.getChildren().addAll(topInfo, coursesTitle, coursesList, closeBtn);

        Scene scene = new Scene(layout, 500, 400);
        cardStage.setScene(scene);
        cardStage.showAndWait();
    }

    // --- Sections CRUD ---
    @FXML private void handleAddSection() {
        Section tempSection = new Section();
        boolean okClicked = showSectionEditDialog(tempSection);
        if (okClicked) {
            sectionDAO.save(tempSection);
            loadAllData();
        }
    }

    @FXML private void handleEditSection() {
        Section selected = sectionsTable.getSelectionModel().getSelectedItem();
        if (selected != null) {
            boolean okClicked = showSectionEditDialog(selected);
            if (okClicked) {
                sectionDAO.update(selected);
                loadAllData();
            }
        } else {
            showAlert("Ничего не выбрано", "Выберите секцию.", Alert.AlertType.WARNING);
        }
    }

    @FXML private void handleDeleteSection() {
        Section selected = sectionsTable.getSelectionModel().getSelectedItem();
        if (selected != null) {
            sectionDAO.delete(selected.getId());
            loadAllData();
        } else {
            showAlert("Ничего не выбрано", "Выберите секцию.", Alert.AlertType.WARNING);
        }
    }

    private boolean showSectionEditDialog(Section section) {
        try {
            javafx.fxml.FXMLLoader loader = new javafx.fxml.FXMLLoader(ru.kafpin.kafedraais.HelloApplication.class.getResource("section-form-view.fxml"));
            VBox page = loader.load();
            Stage dialogStage = new Stage();
            dialogStage.initModality(Modality.WINDOW_MODAL);
            dialogStage.setScene(new Scene(page));
            SectionFormController controller = loader.getController();
            controller.setDialogStage(dialogStage);
            controller.setSection(section);
            dialogStage.showAndWait();
            return controller.isSaveClicked();
        } catch (Exception e) { e.printStackTrace(); return false; }
    }

    // --- Teachers CRUD ---
    @FXML private void handleAddTeacher() {
        Teacher tempTeacher = new Teacher();
        boolean okClicked = showTeacherEditDialog(tempTeacher);
        if (okClicked) {
            try {
                teacherDAO.save(tempTeacher);
                loadAllData();
                handleRefreshStats();
            } catch (UncheckedIOException | IllegalStateException e) {
                showAlert("Ошибка сервера", e.getMessage(), Alert.AlertType.ERROR);
            }
        }
    }

    @FXML private void handleEditTeacher() {
        Teacher selected = teachersTable.getSelectionModel().getSelectedItem();
        if (selected != null) {
            boolean okClicked = showTeacherEditDialog(selected);
            if (okClicked) {
                try {
                    teacherDAO.update(selected);
                    loadAllData();
                } catch (UncheckedIOException | IllegalStateException e) {
                    showAlert("Ошибка сервера", e.getMessage(), Alert.AlertType.ERROR);
                }
            }
        } else {
            showAlert("Ничего не выбрано", "Выберите преподавателя.", Alert.AlertType.WARNING);
        }
    }

    @FXML private void handleDeleteTeacher() {
        Teacher selected = teachersTable.getSelectionModel().getSelectedItem();
        if (selected != null) {
            try {
                teacherDAO.delete(selected.getId());
                loadAllData();
                handleRefreshStats();
            } catch (UncheckedIOException | IllegalStateException e) {
                showAlert("Ошибка сервера", e.getMessage(), Alert.AlertType.ERROR);
            }
        } else {
            showAlert("Ничего не выбрано", "Выберите преподавателя.", Alert.AlertType.WARNING);
        }
    }

    private boolean showTeacherEditDialog(Teacher teacher) {
        try {
            javafx.fxml.FXMLLoader loader = new javafx.fxml.FXMLLoader(ru.kafpin.kafedraais.HelloApplication.class.getResource("teacher-form-view.fxml"));
            VBox page = loader.load();
            Stage dialogStage = new Stage();
            dialogStage.initModality(Modality.WINDOW_MODAL);
            dialogStage.setScene(new Scene(page));
            TeacherFormController controller = loader.getController();
            controller.setDialogStage(dialogStage);
            controller.setTeacher(teacher);
            dialogStage.showAndWait();
            return controller.isSaveClicked();
        } catch (Exception e) { e.printStackTrace(); return false; }
    }

    // --- Courses CRUD ---
    @FXML private void handleAddCourse() {
        Course tempCourse = new Course();
        boolean okClicked = showCourseEditDialog(tempCourse);
        if (okClicked) {
            courseDAO.save(tempCourse);
            loadAllData();
            handleRefreshStats();
        }
    }

    @FXML private void handleEditCourse() {
        Course selected = coursesTable.getSelectionModel().getSelectedItem();
        if (selected != null) {
            boolean okClicked = showCourseEditDialog(selected);
            if (okClicked) {
                courseDAO.update(selected);
                loadAllData();
            }
        } else {
            showAlert("Ничего не выбрано", "Выберите дисциплину.", Alert.AlertType.WARNING);
        }
    }

    @FXML private void handleDeleteCourse() {
        Course selected = coursesTable.getSelectionModel().getSelectedItem();
        if (selected != null) {
            courseDAO.delete(selected.getId());
            loadAllData();
            handleRefreshStats();
        } else {
            showAlert("Ничего не выбрано", "Выберите дисциплину.", Alert.AlertType.WARNING);
        }
    }

    private boolean showCourseEditDialog(Course course) {
        try {
            javafx.fxml.FXMLLoader loader = new javafx.fxml.FXMLLoader(ru.kafpin.kafedraais.HelloApplication.class.getResource("course-form-view.fxml"));
            VBox page = loader.load();
            Stage dialogStage = new Stage();
            dialogStage.initModality(Modality.WINDOW_MODAL);
            dialogStage.setScene(new Scene(page));
            CourseFormController controller = loader.getController();
            controller.setDialogStage(dialogStage);
            controller.setCourse(course);
            dialogStage.showAndWait();
            return controller.isSaveClicked();
        } catch (Exception e) { e.printStackTrace(); return false; }
    }

    // --- Excel Export ---
    @FXML private void handleExportExcel() {
        javafx.stage.FileChooser fileChooser = new javafx.stage.FileChooser();
        fileChooser.setTitle("Сохранить лог в Excel");
        fileChooser.getExtensionFilters().add(new javafx.stage.FileChooser.ExtensionFilter("Excel Files", "*.xlsx"));
        fileChooser.setInitialFileName("AuditLog.xlsx");
        java.io.File file = fileChooser.showSaveDialog(null);

        if (file != null) {
            try (org.apache.poi.xssf.usermodel.XSSFWorkbook workbook = new org.apache.poi.xssf.usermodel.XSSFWorkbook()) {
                org.apache.poi.ss.usermodel.Sheet sheet = workbook.createSheet("Audit Logs");
                org.apache.poi.ss.usermodel.Row headerRow = sheet.createRow(0);
                headerRow.createCell(0).setCellValue("ID");
                headerRow.createCell(1).setCellValue("Таблица");
                headerRow.createCell(2).setCellValue("Операция");
                headerRow.createCell(3).setCellValue("ID записи");
                headerRow.createCell(4).setCellValue("Время");
                headerRow.createCell(5).setCellValue("Пользователь");

                List<AuditLog> logs = auditTable.getItems();
                int rowNum = 1;
                for (AuditLog log : logs) {
                    org.apache.poi.ss.usermodel.Row row = sheet.createRow(rowNum++);
                    row.createCell(0).setCellValue(log.getLogId());
                    row.createCell(1).setCellValue(log.getTableName());
                    row.createCell(2).setCellValue(log.getOperation());
                    row.createCell(3).setCellValue(log.getRecordId());
                    row.createCell(4).setCellValue(log.getLogTime().toString());
                    row.createCell(5).setCellValue(log.getChangedBy() != null ? log.getChangedBy() : "");
                }

                for (int i = 0; i < 6; i++) sheet.autoSizeColumn(i);

                try (java.io.FileOutputStream fileOut = new java.io.FileOutputStream(file)) {
                    workbook.write(fileOut);
                }
                showAlert("Успех", "Файл Excel успешно сохранен!", Alert.AlertType.INFORMATION);
            } catch (Exception e) {
                e.printStackTrace();
                showAlert("Ошибка", e.getMessage(), Alert.AlertType.ERROR);
            }
        }
    }

    private void showAlert(String title, String content, Alert.AlertType type) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
}
