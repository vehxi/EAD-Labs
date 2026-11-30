package ru.kafpin.kafedraais.controllers;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import ru.kafpin.kafedraais.dao.CourseDAO;
import ru.kafpin.kafedraais.models.Course;
import ru.kafpin.kafedraais.models.Material;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;

public class MaterialFormController {

    @FXML private TextField nameField;
    @FXML private ComboBox<Course> courseComboBox;
    @FXML private Label fileNameLabel;

    private Stage dialogStage;
    private Material material;
    private boolean saveClicked = false;
    private CourseDAO courseDAO = new CourseDAO();
    
    private byte[] selectedFileBytes;
    private String selectedFileExtension;

    @FXML
    private void initialize() {
        List<Course> courses = courseDAO.getAll();
        courseComboBox.setItems(FXCollections.observableArrayList(courses));
    }

    public void setDialogStage(Stage dialogStage) {
        this.dialogStage = dialogStage;
    }

    public void setMaterial(Material material) {
        this.material = material;
        if (material != null && material.getMaterialName() != null) {
            nameField.setText(material.getMaterialName());
            
            if (material.getCourseId() != null) {
                for (Course c : courseComboBox.getItems()) {
                    if (c.getId() == material.getCourseId()) {
                        courseComboBox.getSelectionModel().select(c);
                        break;
                    }
                }
            }
            
            if (material.getFileData() != null) {
                fileNameLabel.setText("Файл уже загружен (формат " + material.getFileExtension() + ")");
                selectedFileBytes = material.getFileData();
                selectedFileExtension = material.getFileExtension();
            }
        }
    }

    public boolean isSaveClicked() {
        return saveClicked;
    }

    @FXML
    private void handleChooseFile() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Выберите файл методических материалов");
        File file = fileChooser.showOpenDialog(dialogStage);
        if (file != null) {
            try {
                selectedFileBytes = Files.readAllBytes(file.toPath());
                String name = file.getName();
                selectedFileExtension = name.substring(name.lastIndexOf("."));
                fileNameLabel.setText(name);
            } catch (IOException e) {
                e.printStackTrace();
                Alert alert = new Alert(Alert.AlertType.ERROR);
                alert.setTitle("Ошибка чтения файла");
                alert.setHeaderText("Не удалось прочитать выбранный файл.");
                alert.showAndWait();
            }
        }
    }

    @FXML
    private void handleSave() {
        if (isInputValid()) {
            material.setMaterialName(nameField.getText());
            
            Course selected = courseComboBox.getSelectionModel().getSelectedItem();
            if (selected != null) {
                material.setCourseId(selected.getId());
            } else {
                material.setCourseId(null);
            }
            
            if (selectedFileBytes != null) {
                material.setFileData(selectedFileBytes);
                material.setFileExtension(selectedFileExtension);
            }

            saveClicked = true;
            dialogStage.close();
        }
    }

    @FXML
    private void handleCancel() {
        dialogStage.close();
    }

    private boolean isInputValid() {
        String errorMessage = "";
        if (nameField.getText() == null || nameField.getText().trim().isEmpty()) {
            errorMessage += "Не заполнено название материала!\n";
        }
        
        if (selectedFileBytes == null && (material == null || material.getFileData() == null)) {
            errorMessage += "Необходимо выбрать файл!\n";
        }

        if (errorMessage.isEmpty()) {
            return true;
        } else {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.initOwner(dialogStage);
            alert.setTitle("Ошибка ввода");
            alert.setHeaderText("Пожалуйста, исправьте недочеты");
            alert.setContentText(errorMessage);
            alert.showAndWait();
            return false;
        }
    }
}
