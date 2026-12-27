package gradebook_app;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeParseException;
import java.util.Collections;
import java.util.Locale;
import java.util.Optional;
import javafx.application.Application;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

/**
 * Date: December 27, 2026
 * 
 * Description: JavaFX user interface for the ICS4U classroom gradebook.
 * 
 * @author Stanley Weng
 */
public class GradebookApp extends Application {

    /**
     * Core domain model holding all gradebook data, calculations, and CSV import/export logic
     * so the UI stays focused on display and user input.
     */
    private GradebookModel model;

    /**
     * Primary application window used to host scenes, dialogs, and file choosers.
     */
    private Stage primaryStage;

    /**
     * Main table displaying student records, assignment marks, category breakdowns, and overall grades.
     */
    private TableView<Student> gradeTable;

    /**
     * Bottom-left label displaying the current class mean and median percentages.
     */
    private Label classStatsLabel;

    /**
     * Bottom label displaying the current counts of categories, assignments, and students in the model.
     */
    private Label modelCountsLabel;

    /**
     * Bottom-right label displaying feedback messages for recent actions and errors.
     */
    private Label statusLabel;

    /**
     * Toolbar button that toggles the primary window between normal and maximized ("Full Tab View") mode.
     */
    private Button fullTabButton;

    /**
     * Standard entry point that launches the JavaFX application.
     *
     * @param args command-line arguments passed when starting the app.
     */
    public static void main(String[] args) {
        launch(args);
    }

    /**
     * Builds the main window layout, loads sample data so the screen isn't empty at first,
     * and displays the gradebook UI.
     *
     * @param stage the primary window provided by JavaFX.
     */
    @Override
    public void start(Stage stage) {
        this.primaryStage = stage;
        this.model = new GradebookModel();
        // Load sample data on startup so a user can immediately see how rows, marks, and stats look.
        this.model.loadSampleData();
        primaryStage.setTitle("Classroom Gradebook");

        // BorderPane is great for desktop apps because it naturally anchors top toolbars, a center table, and a bottom status bar.
        BorderPane root = new BorderPane();
        root.setPadding(new Insets(12));
        root.setTop(buildTopToolbar());
        root.setCenter(buildMainGradebookArea());
        root.setBottom(buildBottomSummaryBar());

        rebuildTableColumnsAndData();
        refreshSummaryStats();
        primaryStage.setScene(new Scene(root, 1280, 760));
        primaryStage.show();
    }

    /**
     * Builds the top toolbar area with file import/export controls on one row and
     * student/assignment/category editing actions on a second row.
     *
     * @return a VBox containing the two toolbar rows.
     */
    @SuppressWarnings("unused")
    private VBox buildTopToolbar() {
        HBox fileBar = new HBox(8);
        fileBar.setAlignment(Pos.CENTER_LEFT);
        Button uploadOverrideBtn = new Button("Upload CSV (Override)");
        uploadOverrideBtn.setOnAction(e -> handleCsvUpload(true));
        Button uploadAddOnBtn = new Button("Upload CSV (Add-On / Merge)");
        uploadAddOnBtn.setOnAction(e -> handleCsvUpload(false));
        ComboBox<String> exportFormatBox = new ComboBox<>(
                FXCollections.observableArrayList(GradebookModel.getExportFormatValues()));
        exportFormatBox.setValue(GradebookModel.FORMAT_POWERSCHOOL);
        Button exportCsvBtn = new Button("Export Full CSV");
        exportCsvBtn.setOnAction(e -> handleCsvExport(exportFormatBox.getValue()));
        Button exportSingleBtn = new Button("Export 1 Assignment");
        exportSingleBtn.setOnAction(e -> handleSingleAssignmentExport(exportFormatBox.getValue()));
        Button importSingleBtn = new Button("Import 1 Assignment");
        importSingleBtn.setOnAction(e -> handleSingleAssignmentImport());
        Button sampleBtn = new Button("Load Sample");
        sampleBtn.setOnAction(e -> {
            model.loadSampleData();
            rebuildTableColumnsAndData();
            refreshSummaryStats();
            setStatus("Loaded sample ICS4U gradebook data.");
        });
        Button clearAllBtn = new Button("Clear All");
        // Highlight Clear All in red so a user notices it is a destructive action before clicking.
        clearAllBtn.setStyle("-fx-background-color: #c62828; -fx-text-fill: white; -fx-font-weight: bold;");
        clearAllBtn.setOnAction(e -> handleClearAll());
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        fullTabButton = new Button("Full Tab View");
        fullTabButton.setOnAction(e -> toggleFullTabMode());
        fileBar.getChildren().addAll(uploadOverrideBtn, uploadAddOnBtn, new Separator(), new Label("Format:"), exportFormatBox, exportCsvBtn, exportSingleBtn, importSingleBtn, new Separator(), sampleBtn, clearAllBtn, spacer, fullTabButton);

        // Wrap the file bar in a horizontal ScrollPane so buttons remain reachable on narrower windows.
        ScrollPane topScroll = new ScrollPane(fileBar);
        topScroll.setFitToHeight(true);
        topScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        topScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        topScroll.setStyle("-fx-background-color: transparent; -fx-background: transparent;");

        HBox actionBar = new HBox(8);
        actionBar.setAlignment(Pos.CENTER_LEFT);
        actionBar.setPadding(new Insets(8, 0, 4, 0));
        Button addStudentBtn = new Button("+ Add Student");
        addStudentBtn.setOnAction(e -> openAddStudentDialog());
        Button editStudentBtn = new Button("Edit Student");
        editStudentBtn.setOnAction(e -> openEditStudentDialog());
        Button deleteStudentBtn = new Button("- Delete Student");
        deleteStudentBtn.setOnAction(e -> handleDeleteSelectedStudent());
        Button contactsBtn = new Button("Guardians / Emergency Contacts");
        contactsBtn.setOnAction(e -> openContactsManagerDialog());
        Button addAssignmentBtn = new Button("+ Add Assignment");
        addAssignmentBtn.setOnAction(e -> openAddAssignmentDialog());
        Button deleteAssignmentBtn = new Button("- Delete Assignment");
        deleteAssignmentBtn.setOnAction(e -> handleDeleteAssignmentDialog());
        Button editScoreBtn = new Button("Edit Score / Weight / Exclude");
        editScoreBtn.setOnAction(e -> openEditScoreDialog());
        Button editCategoriesBtn = new Button("Edit Categories & Weights");
        editCategoriesBtn.setOnAction(e -> openCategoryEditorDialog());
        actionBar.getChildren().addAll(addStudentBtn, editStudentBtn, deleteStudentBtn, contactsBtn, new Separator(), addAssignmentBtn, deleteAssignmentBtn, new Separator(), editScoreBtn, editCategoriesBtn);
        return new VBox(4, topScroll, actionBar);
    }

    /**
     * Creates the main gradebook table area inside a scrollable container that expands with the window.
     *
     * @return a VBox holding the gradebook TableView.
     */
    private VBox buildMainGradebookArea() {
        gradeTable = new TableView<>();
        // Unconstrained column sizing lets many assignment/category columns scroll horizontally instead of squishing.
        gradeTable.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);
        VBox.setVgrow(gradeTable, Priority.ALWAYS);
        ScrollPane tableScrollPane = new ScrollPane(gradeTable);
        tableScrollPane.setFitToWidth(true);
        tableScrollPane.setFitToHeight(true);
        tableScrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        tableScrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        VBox.setVgrow(tableScrollPane, Priority.ALWAYS);
        VBox container = new VBox(6, tableScrollPane);
        container.setPadding(new Insets(8, 0, 8, 0));
        VBox.setVgrow(container, Priority.ALWAYS);
        return container;
    }

    /**
     * Builds the bottom bar showing class mean/median, model counts, and status messages.
     *
     * @return an HBox for the bottom summary and status bar.
     */
    private HBox buildBottomSummaryBar() {
        classStatsLabel = new Label("Class Mean: --% | Class Median: --%");
        classStatsLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 13px;");
        modelCountsLabel = new Label("Students: 0 | Assignments: 0 | Categories: 0");
        modelCountsLabel.setStyle("-fx-text-fill: #37474f; -fx-font-weight: bold;");
        statusLabel = new Label("Ready.");
        statusLabel.setStyle("-fx-text-fill: #37474f;");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox bottomBar = new HBox(12, classStatsLabel, new Separator(), modelCountsLabel, spacer, statusLabel);
        bottomBar.setAlignment(Pos.CENTER_LEFT);
        bottomBar.setPadding(new Insets(6, 4, 2, 4));
        return bottomBar;
    }

    /**
     * Toggles the main window between maximized ("Full Tab View") and normal window size.
     */
    private void toggleFullTabMode() {
        boolean enteringFullTab = !primaryStage.isMaximized();
        primaryStage.setMaximized(enteringFullTab);
        fullTabButton.setText(enteringFullTab ? "Window Tab View" : "Full Tab View");
        setStatus(enteringFullTab ? "Switched to Full Tab view." : "Switched to Window Tab view.");
    }

    /**
     * Prompts for confirmation before wiping all students, assignments, and categories.
     */
    private void handleClearAll() {
        // Ask for confirmation first so an accidental click doesn't erase an entire gradebook.
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Clear Gradebook");
        alert.setHeaderText("Clear all students, assignments, and categories?");
        alert.setContentText("This action removes all current gradebook data.");
        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            model.clearAll();
            rebuildTableColumnsAndData();
            refreshSummaryStats();
            setStatus("Cleared all gradebook data.");
        }
    }

    /**
     * Opens a file chooser to import a CSV either overriding existing data or merging add-on data.
     *
     * @param overrideExisting true to clear current data first; false to merge with existing data.
     */
    private void handleCsvUpload(boolean overrideExisting) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(overrideExisting ? "Import CSV (Override Existing)" : "Import CSV (Add-On / Merge)");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files (*.csv)", "*.csv"));
        File file = chooser.showOpenDialog(primaryStage);
        if (file == null) {
            return;
        }
        try {
            String summary = model.importCsv(file, overrideExisting);
            rebuildTableColumnsAndData();
            refreshSummaryStats();
            setStatus(summary);
        } catch (IOException ex) {
            showError("CSV Import Error", "Could not import CSV file: " + ex.getMessage());
        }
    }

    /**
     * Opens a save dialog to export the full gradebook in the chosen LMS/SIS CSV format.
     *
     * @param format target export format label (PowerSchool, Brightspace, or Google Classroom).
     */
    private void handleCsvExport(String format) {
        if (format == null || format.trim().isEmpty()) {
            return;
        }
        String activeFormat = GradebookModel.normalizeExportFormat(format);
        String fileSlug = activeFormat.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_");
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Export " + activeFormat + " CSV");
        chooser.setInitialFileName("gradebook_" + fileSlug + ".csv");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files (*.csv)", "*.csv"));
        File file = chooser.showSaveDialog(primaryStage);
        if (file == null) {
            return;
        }
        try {
            model.exportCsv(file, activeFormat);
            setStatus("Exported " + activeFormat + " CSV to " + file.getName() + ".");
        } catch (IOException ex) {
            showError("CSV Export Error", "Could not export CSV file: " + ex.getMessage());
        }
    }

    /**
     * Lets the user pick one assignment and export a CSV containing just that assignment's scores.
     *
     * @param format target export format label for the single-assignment CSV.
     */
    private void handleSingleAssignmentExport(String format) {
        if (model.getAssignments().isEmpty()) {
            showError("No Assignments", "There are no assignments available to export.");
            return;
        }
        String activeFormat = GradebookModel.normalizeExportFormat(format);
        String fileSlug = activeFormat.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_");
        ChoiceDialog<Assignment> assignDialog = new ChoiceDialog<>(model.getAssignments().get(0), model.getAssignments());
        assignDialog.setTitle("Export Single Assignment");
        assignDialog.setHeaderText("Select an assignment to export as " + activeFormat + " CSV");
        assignDialog.setContentText("Assignment:");
        Optional<Assignment> chosen = assignDialog.showAndWait();
        if (chosen.isEmpty()) {
            return;
        }
        Assignment target = chosen.get();
        // Sanitize the assignment title for a clean default filename across operating systems.
        String safeTitle = target.getTitle().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_");
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Export Single Assignment (" + activeFormat + ")");
        chooser.setInitialFileName(safeTitle + "_" + fileSlug + ".csv");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files (*.csv)", "*.csv"));
        File file = chooser.showSaveDialog(primaryStage);
        if (file == null) {
            return;
        }
        try {
            model.exportSingleAssignmentCsv(file, activeFormat, target);
            setStatus("Exported single assignment \"" + target.getTitle() + "\" (" + activeFormat + ") to " + file.getName() + ".");
        } catch (IOException ex) {
            showError("Single Assignment Export Error", "Could not export single assignment CSV: " + ex.getMessage());
        }
    }

    /**
     * Lets the user pick a target assignment and import scores for it from a CSV file.
     */
    private void handleSingleAssignmentImport() {
        if (model.getAssignments().isEmpty()) {
            showError("No Assignments", "Add an assignment first before importing a single assignment.");
            return;
        }
        ChoiceDialog<Assignment> assignDialog = new ChoiceDialog<>(model.getAssignments().get(0), model.getAssignments());
        assignDialog.setTitle("Import Single Assignment");
        assignDialog.setHeaderText("Select which assignment should receive the imported CSV scores");
        assignDialog.setContentText("Target Assignment:");
        Optional<Assignment> chosen = assignDialog.showAndWait();
        if (chosen.isEmpty()) {
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Import Single Assignment CSV");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files (*.csv)", "*.csv"));
        File file = chooser.showOpenDialog(primaryStage);
        if (file == null) {
            return;
        }
        try {
            String summary = model.importSingleAssignmentCsv(file, chosen.get());
            rebuildTableColumnsAndData();
            refreshSummaryStats();
            setStatus(summary);
        } catch (IOException ex) {
            showError("Single Assignment Import Error", "Could not import single assignment CSV: " + ex.getMessage());
        }
    }

    /**
     * Opens the Add Student dialog, supports an optional initial contact, and offers to merge
     * if the entered student ID already exists.
     */
    @SuppressWarnings("unused")
    private void openAddStudentDialog() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Add Student");
        dialog.setHeaderText("Enter new student details (Today: " + LocalDate.now() + ")");
        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(8);
        grid.setPadding(new Insets(12));
        TextField firstField = new TextField();
        TextField middleField = new TextField();
        TextField lastField = new TextField();
        TextField idField = new TextField();
        DatePicker dobPicker = new DatePicker();
        Label agePreviewLabel = new Label("Age: --");
        // Update the age preview live as the user picks or types a birth date.
        dobPicker.valueProperty().addListener((obs, o, n) -> agePreviewLabel.setText(n == null || n.isAfter(LocalDate.now()) ? "Age: --" : "Age: " + Period.between(n, LocalDate.now()).getYears() + " yrs"));
        HBox dobRow = new HBox(8, dobPicker, agePreviewLabel);
        dobRow.setAlignment(Pos.CENTER_LEFT);
        TextField stuEmailField = new TextField();
        TextField stuPhoneField = new TextField();
        CheckBox addContactCheck = new CheckBox("Add initial parent / guardian / emergency contact");
        // ContactPerson uses String role constants rather than an enum, so use ComboBox<String>.
        ComboBox<String> roleBox = new ComboBox<>(FXCollections.observableArrayList(
                ContactPerson.ROLE_PARENT,
                ContactPerson.ROLE_GUARDIAN,
                ContactPerson.ROLE_EMERGENCY
        ));
        roleBox.setEditable(true);
        roleBox.setValue(ContactPerson.ROLE_PARENT);
        TextField contactNameField = new TextField();
        TextField contactEmailField = new TextField();
        TextField contactPhoneField = new TextField();
        // Disable initial contact fields until checked so users don't accidentally submit half-filled contact boxes.
        roleBox.disableProperty().bind(addContactCheck.selectedProperty().not());
        contactNameField.disableProperty().bind(addContactCheck.selectedProperty().not());
        contactEmailField.disableProperty().bind(addContactCheck.selectedProperty().not());
        contactPhoneField.disableProperty().bind(addContactCheck.selectedProperty().not());
        grid.add(new Label("First Name:"), 0, 0); grid.add(firstField, 1, 0);
        grid.add(new Label("Middle Name:"), 0, 1); grid.add(middleField, 1, 1);
        grid.add(new Label("Last Name:"), 0, 2); grid.add(lastField, 1, 2);
        grid.add(new Label("Student ID:"), 0, 3); grid.add(idField, 1, 3);
        grid.add(new Label("Date of Birth:"), 0, 4); grid.add(dobRow, 1, 4);
        grid.add(new Label("Student Email:"), 0, 5); grid.add(stuEmailField, 1, 5);
        grid.add(new Label("Student Phone:"), 0, 6); grid.add(stuPhoneField, 1, 6);
        grid.add(addContactCheck, 0, 7, 2, 1);
        grid.add(new Label("Contact Role:"), 0, 8); grid.add(roleBox, 1, 8);
        grid.add(new Label("Contact Name:"), 0, 9); grid.add(contactNameField, 1, 9);
        grid.add(new Label("Contact Email:"), 0, 10); grid.add(contactEmailField, 1, 10);
        grid.add(new Label("Contact Phone:"), 0, 11); grid.add(contactPhoneField, 1, 11);
        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        Optional<ButtonType> res = dialog.showAndWait();
        if (res.isPresent() && res.get() == ButtonType.OK) {
            try {
                LocalDate dob = readDatePickerOrEditor(dobPicker);
                String roleText = roleBox.isEditable() ? roleBox.getEditor().getText() : roleBox.getValue();
                java.util.List<ContactPerson> initialContacts = addContactCheck.isSelected()
                        ? Collections.singletonList(new ContactPerson(contactNameField.getText(), roleText, contactEmailField.getText(), contactPhoneField.getText()))
                        : Collections.emptyList();
                String cleanId = idField.getText() == null ? "" : idField.getText().trim();
                // Offer to merge when a duplicate ID is entered so users can combine info without losing existing scores.
                if (!cleanId.isEmpty() && model.findStudentById(cleanId).isPresent()) {
                    Alert dupAlert = new Alert(Alert.AlertType.CONFIRMATION);
                    dupAlert.setTitle("Duplicate Student ID");
                    dupAlert.setHeaderText("Student ID \"" + cleanId + "\" already exists.");
                    dupAlert.setContentText("Merge entered details and contacts into the existing student?");
                    ButtonType mergeBtn = new ButtonType("Merge with Existing");
                    dupAlert.getButtonTypes().setAll(mergeBtn, ButtonType.CANCEL);
                    Optional<ButtonType> choice = dupAlert.showAndWait();
                    if (choice.isEmpty() || choice.get() != mergeBtn) {
                        return;
                    }
                    model.addOrMergeStudent(firstField.getText(), middleField.getText(), lastField.getText(),
                            cleanId, dob, stuEmailField.getText(), stuPhoneField.getText(), initialContacts);
                    rebuildTableColumnsAndData();
                    refreshSummaryStats();
                    setStatus("Merged details into existing student " + cleanId + ".");
                    return;
                }
                if (!model.addStudent(firstField.getText(), middleField.getText(), lastField.getText(), cleanId, dob, stuEmailField.getText(), stuPhoneField.getText(), initialContacts)) {
                    showError("Duplicate Student ID", "A student with that ID already exists.");
                    return;
                }
                rebuildTableColumnsAndData();
                refreshSummaryStats();
                setStatus("Added student " + cleanId + ".");
            } catch (IllegalArgumentException ex) {
                showError("Invalid Student Input", ex.getMessage());
            }
        }
    }

    /**
     * Opens a dialog to edit the currently selected student's profile details.
     */
    @SuppressWarnings("unused")
    private void openEditStudentDialog() {
        Student selected = gradeTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showError("No Student Selected", "Select a student row in the table first.");
            return;
        }
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Edit Student");
        dialog.setHeaderText("Update details for " + selected.getFullName() + " (" + selected.getStudentId() + ")");
        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(8);
        grid.setPadding(new Insets(12));
        TextField firstField = new TextField(selected.getFirstName());
        TextField middleField = new TextField(selected.getMiddleName());
        TextField lastField = new TextField(selected.getLastName());
        TextField idField = new TextField(selected.getStudentId());
        DatePicker dobPicker = new DatePicker(selected.getDateOfBirth());
        Label agePreviewLabel = new Label("Age: " + (selected.getAge() == null ? "--" : selected.getAge() + " yrs"));
        dobPicker.valueProperty().addListener((obs, o, n) -> agePreviewLabel.setText(n == null || n.isAfter(LocalDate.now()) ? "Age: --" : "Age: " + Period.between(n, LocalDate.now()).getYears() + " yrs"));
        HBox dobRow = new HBox(8, dobPicker, agePreviewLabel);
        dobRow.setAlignment(Pos.CENTER_LEFT);
        TextField stuEmailField = new TextField(selected.getStudentEmail());
        TextField stuPhoneField = new TextField(selected.getStudentPhone());
        grid.add(new Label("First Name:"), 0, 0); grid.add(firstField, 1, 0);
        grid.add(new Label("Middle Name:"), 0, 1); grid.add(middleField, 1, 1);
        grid.add(new Label("Last Name:"), 0, 2); grid.add(lastField, 1, 2);
        grid.add(new Label("Student ID:"), 0, 3); grid.add(idField, 1, 3);
        grid.add(new Label("Date of Birth:"), 0, 4); grid.add(dobRow, 1, 4);
        grid.add(new Label("Student Email:"), 0, 5); grid.add(stuEmailField, 1, 5);
        grid.add(new Label("Student Phone:"), 0, 6); grid.add(stuPhoneField, 1, 6);
        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        Optional<ButtonType> res = dialog.showAndWait();
        if (res.isPresent() && res.get() == ButtonType.OK) {
            try {
                if (!model.updateStudent(selected, firstField.getText(), middleField.getText(), lastField.getText(), idField.getText(), readDatePickerOrEditor(dobPicker), stuEmailField.getText(), stuPhoneField.getText())) {
                    showError("Duplicate Student ID", "Another student already uses that ID.");
                    return;
                }
                rebuildTableColumnsAndData();
                refreshSummaryStats();
                setStatus("Updated student " + selected.getFullName() + " (" + selected.getStudentId() + ").");
            } catch (IllegalArgumentException ex) {
                showError("Invalid Student Input", ex.getMessage());
            }
        }
    }

    /**
     * Opens a dialog for adding, editing, and removing parent, guardian, and emergency contacts
     * on the currently selected student.
     */
    @SuppressWarnings("unused")
    private void openContactsManagerDialog() {
        Student selected = gradeTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showError("No Student Selected", "Select a student row first to view or edit their contacts.");
            return;
        }
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Parents, Guardians & Emergency Contacts");
        dialog.setHeaderText("Contacts for " + selected.getFullName() + " (" + selected.getStudentId() + ")");
        ObservableList<ContactPerson> items = FXCollections.observableArrayList(selected.getContacts());
        ListView<ContactPerson> contactList = new ListView<>(items);
        contactList.setPrefHeight(200);
        GridPane editGrid = new GridPane();
        editGrid.setHgap(8);
        editGrid.setVgap(8);
        editGrid.setPadding(new Insets(8, 0, 0, 0));
        // ContactPerson uses String role constants rather than an enum, so use ComboBox<String>.
        ComboBox<String> roleBox = new ComboBox<>(FXCollections.observableArrayList(
                ContactPerson.ROLE_PARENT,
                ContactPerson.ROLE_GUARDIAN,
                ContactPerson.ROLE_EMERGENCY
        ));
        roleBox.setEditable(true);
        roleBox.setValue(ContactPerson.ROLE_PARENT);
        TextField nameField = new TextField();
        TextField emailField = new TextField();
        TextField phoneField = new TextField();
        // Copy the clicked contact's fields into the form so editing is quick and clear.
        contactList.getSelectionModel().selectedItemProperty().addListener((obs, o, picked) -> {
            if (picked != null) {
                roleBox.setValue(picked.getRole());
                nameField.setText(picked.getName());
                emailField.setText(picked.getEmail());
                phoneField.setText(picked.getPhone());
            }
        });
        Button addContactBtn = new Button("Add Contact");
        addContactBtn.setOnAction(e -> {
            try {
                String roleText = roleBox.isEditable() ? roleBox.getEditor().getText() : roleBox.getValue();
                ContactPerson c = new ContactPerson(nameField.getText(), roleText, emailField.getText(), phoneField.getText());
                selected.addContact(c);
                items.setAll(selected.getContacts());
                nameField.clear();
                emailField.clear();
                phoneField.clear();
                setStatus("Added contact \"" + c.getName() + "\".");
            } catch (IllegalArgumentException ex) {
                showError("Invalid Contact", ex.getMessage());
            }
        });
        Button saveEditBtn = new Button("Save Edit");
        saveEditBtn.setOnAction(e -> {
            int idx = contactList.getSelectionModel().getSelectedIndex();
            if (idx < 0) {
                showError("No Contact Selected", "Select a contact to edit.");
                return;
            }
            try {
                String roleText = roleBox.isEditable() ? roleBox.getEditor().getText() : roleBox.getValue();
                ContactPerson c = new ContactPerson(nameField.getText(), roleText, emailField.getText(), phoneField.getText());
                selected.updateContact(idx, c);
                items.setAll(selected.getContacts());
                contactList.getSelectionModel().select(idx);
                setStatus("Updated contact \"" + c.getName() + "\".");
            } catch (IllegalArgumentException ex) {
                showError("Invalid Contact", ex.getMessage());
            }
        });
        Button removeContactBtn = new Button("Remove Selected");
        removeContactBtn.setOnAction(e -> {
            int idx = contactList.getSelectionModel().getSelectedIndex();
            if (idx < 0) {
                showError("No Contact Selected", "Select a contact to remove.");
                return;
            }
            ContactPerson removed = selected.getContacts().get(idx);
            selected.removeContact(idx);
            items.setAll(selected.getContacts());
            nameField.clear();
            emailField.clear();
            phoneField.clear();
            setStatus("Removed contact \"" + removed.getName() + "\".");
        });
        editGrid.add(new Label("Role:"), 0, 0); editGrid.add(roleBox, 1, 0);
        editGrid.add(new Label("Name:"), 0, 1); editGrid.add(nameField, 1, 1);
        editGrid.add(new Label("Email:"), 0, 2); editGrid.add(emailField, 1, 2);
        editGrid.add(new Label("Phone:"), 0, 3); editGrid.add(phoneField, 1, 3);
        VBox body = new VBox(8, new Label("Parents, Guardians & Emergency Contacts:"), contactList, editGrid, new HBox(8, addContactBtn, saveEditBtn, removeContactBtn));
        body.setPadding(new Insets(12));
        body.setPrefSize(560, 430);
        dialog.getDialogPane().setContent(body);
        dialog.getDialogPane().getButtonTypes().add(new ButtonType("Close", ButtonBar.ButtonData.CANCEL_CLOSE));
        dialog.showAndWait();
    }

    /**
     * Reads a LocalDate from a DatePicker, falling back to parsing manually typed text
     * in case the user typed a date without triggering the picker's value property.
     *
     * @param picker the DatePicker control to read from.
     * @return parsed LocalDate, or null if left blank.
     * @throws IllegalArgumentException if typed text is not a valid YYYY-MM-DD date.
     */
    private LocalDate readDatePickerOrEditor(DatePicker picker) {
        if (picker.getValue() != null) {
            return picker.getValue();
        }
        String text = picker.getEditor().getText();
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(text.trim());
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("Date of birth must be a valid date (YYYY-MM-DD).");
        }
    }

    /**
     * Removes the student selected in the table from the model and refreshes the UI.
     */
    private void handleDeleteSelectedStudent() {
        Student selected = gradeTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showError("No Student Selected", "Select a student row in the table first.");
            return;
        }
        model.deleteStudent(selected.getStudentId());
        rebuildTableColumnsAndData();
        refreshSummaryStats();
        setStatus("Removed student " + selected.getFullName() + ".");
    }

    /**
     * Opens a dialog to create a new assignment with title, category, raw total, and weight multiplier.
     */
    private void openAddAssignmentDialog() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Add Assignment");
        dialog.setHeaderText("Configure a new assignment and its weight multiplier");
        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(8);
        grid.setPadding(new Insets(12));
        TextField titleField = new TextField();
        ComboBox<String> categoryBox = new ComboBox<>();
        for (Category c : model.getCategories()) {
            categoryBox.getItems().add(c.getName());
        }
        // Make the category box editable so users can either pick an existing category or type a new one.
        categoryBox.setEditable(true);
        if (!categoryBox.getItems().isEmpty()) {
            categoryBox.setValue(categoryBox.getItems().get(0));
        }
        TextField rawTotalField = new TextField("20");
        TextField multiplierField = new TextField("1.0");
        grid.add(new Label("Title:"), 0, 0); grid.add(titleField, 1, 0);
        grid.add(new Label("Category:"), 0, 1); grid.add(categoryBox, 1, 1);
        grid.add(new Label("Raw Total Marks:"), 0, 2); grid.add(rawTotalField, 1, 2);
        grid.add(new Label("Weight Multiplier:"), 0, 3); grid.add(multiplierField, 1, 3);
        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        Optional<ButtonType> res = dialog.showAndWait();
        if (res.isPresent() && res.get() == ButtonType.OK) {
            try {
                Assignment created = model.addAssignment(titleField.getText(), categoryBox.getEditor().getText(), Double.parseDouble(rawTotalField.getText().trim()), Double.parseDouble(multiplierField.getText().trim()));
                rebuildTableColumnsAndData();
                refreshSummaryStats();
                setStatus("Added assignment \"" + created.getTitle() + "\".");
            } catch (NumberFormatException ex) {
                showError("Invalid Number", "Raw total and weight multiplier must be valid numbers.");
            } catch (IllegalArgumentException ex) {
                showError("Invalid Assignment", ex.getMessage());
            }
        }
    }

    /**
     * Lets the user choose an existing assignment and delete it from the gradebook.
     */
    private void handleDeleteAssignmentDialog() {
        if (model.getAssignments().isEmpty()) {
            showError("No Assignments", "There are no assignments to delete.");
            return;
        }
        ChoiceDialog<Assignment> dialog = new ChoiceDialog<>(model.getAssignments().get(0), model.getAssignments());
        dialog.setTitle("Delete Assignment");
        dialog.setHeaderText("Select an assignment to remove from the gradebook");
        dialog.setContentText("Assignment:");
        Optional<Assignment> chosen = dialog.showAndWait();
        if (chosen.isPresent()) {
            model.deleteAssignment(chosen.get().getId());
            rebuildTableColumnsAndData();
            refreshSummaryStats();
            setStatus("Deleted assignment \"" + chosen.get().getTitle() + "\".");
        }
    }

    /**
     * Opens a dialog for the selected student and chosen assignment to edit raw marks,
     * assignment raw total, weight multiplier, or exclusion status.
     */
    private void openEditScoreDialog() {
        Student student = gradeTable.getSelectionModel().getSelectedItem();
        if (student == null) {
            showError("No Student Selected", "Select a student row first.");
            return;
        }
        if (model.getAssignments().isEmpty()) {
            showError("No Assignments", "Add an assignment before editing scores.");
            return;
        }
        ChoiceDialog<Assignment> assignDialog = new ChoiceDialog<>(model.getAssignments().get(0), model.getAssignments());
        assignDialog.setTitle("Select Assignment");
        assignDialog.setHeaderText("Editing score for " + student.getFullName());
        assignDialog.setContentText("Assignment:");
        Optional<Assignment> chosenAssign = assignDialog.showAndWait();
        if (chosenAssign.isEmpty()) {
            return;
        }
        Assignment assignment = chosenAssign.get();
        ScoreEntry entry = student.getOrCreateScore(assignment.getId());
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Edit Score, Total, Weight & Exclusion");
        dialog.setHeaderText(student.getFullName() + " - " + assignment.getTitle());
        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(8);
        grid.setPadding(new Insets(12));
        TextField rawEarnedField = new TextField(Double.toString(entry.getRawEarned()));
        TextField rawTotalField = new TextField(Double.toString(assignment.getRawTotal()));
        TextField weightMultField = new TextField(Double.toString(assignment.getWeightMultiplier()));
        CheckBox excludeCheck = new CheckBox("Exclude from mark (unchecked with 0 = counts as 0)");
        excludeCheck.setSelected(entry.isExcluded());
        grid.add(new Label("Raw Earned Marks:"), 0, 0); grid.add(rawEarnedField, 1, 0);
        grid.add(new Label("Assignment Raw Total:"), 0, 1); grid.add(rawTotalField, 1, 1);
        grid.add(new Label("Weight Multiplier:"), 0, 2); grid.add(weightMultField, 1, 2);
        grid.add(excludeCheck, 0, 3, 2, 1);
        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        Optional<ButtonType> res = dialog.showAndWait();
        if (res.isPresent() && res.get() == ButtonType.OK) {
            try {
                assignment.setRawTotal(Double.parseDouble(rawTotalField.getText().trim()));
                assignment.setWeightMultiplier(Double.parseDouble(weightMultField.getText().trim()));
                entry.setRawEarned(Double.parseDouble(rawEarnedField.getText().trim()));
                entry.setExcluded(excludeCheck.isSelected());
                rebuildTableColumnsAndData();
                refreshSummaryStats();
                setStatus("Updated score for " + student.getFullName() + ".");
            } catch (NumberFormatException ex) {
                showError("Invalid Number", "Enter numeric values for marks, total, and weight multiplier.");
            } catch (IllegalArgumentException ex) {
                showError("Invalid Value", ex.getMessage());
            }
        }
    }

    /**
     * Opens a dialog for adding, updating weights on, or deleting grading categories.
     */
    @SuppressWarnings("unused")
    private void openCategoryEditorDialog() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Edit Categories & Weights");
        VBox listBox = new VBox(6);
        listBox.setPadding(new Insets(10));
        ScrollPane listScroll = new ScrollPane(listBox);
        listScroll.setFitToWidth(true);
        listScroll.setPrefHeight(220);
        GridPane addGrid = new GridPane();
        addGrid.setHgap(8);
        addGrid.setVgap(8);
        addGrid.setPadding(new Insets(10));
        TextField newCatName = new TextField();
        TextField newCatWeight = new TextField("15");
        Button addCatBtn = new Button("Add Category");
        addCatBtn.setOnAction(e -> {
            try {
                model.addOrUpdateCategory(newCatName.getText(), Double.parseDouble(newCatWeight.getText().trim()));
                rebuildTableColumnsAndData();
                refreshSummaryStats();
                refreshCategoryList(listBox, listScroll);
                newCatName.clear();
            } catch (Exception ex) {
                showError("Invalid Category", ex.getMessage());
            }
        });
        addGrid.add(new Label("New Category:"), 0, 0); addGrid.add(newCatName, 1, 0);
        addGrid.add(new Label("Weight %:"), 0, 1); addGrid.add(newCatWeight, 1, 1); addGrid.add(addCatBtn, 1, 2);
        refreshCategoryList(listBox, listScroll);
        VBox content = new VBox(10, listScroll, new Separator(), addGrid);
        content.setPrefSize(560, 440);
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().add(new ButtonType("Close", ButtonBar.ButtonData.CANCEL_CLOSE));
        dialog.showAndWait();
    }

    /**
     * Rebuilds the list of category rows inside the category editor while keeping the scroll position.
     *
     * @param listBox    container VBox holding each category's controls.
     * @param listScroll enclosing ScrollPane whose vertical scroll position is preserved.
     */
    @SuppressWarnings("unused")
    private void refreshCategoryList(VBox listBox, ScrollPane listScroll) {
        // Save and restore scroll position so editing or deleting a category doesn't jump back to the top.
        double prevVvalue = listScroll.getVvalue();
        listBox.getChildren().clear();
        for (Category c : model.getCategories()) {
            HBox row = new HBox(8);
            row.setAlignment(Pos.CENTER_LEFT);
            Label nameLbl = new Label(c.getName());
            nameLbl.setPrefWidth(210);
            TextField weightField = new TextField(Double.toString(c.getWeightPercentage()));
            weightField.setPrefWidth(80);
            Button updateBtn = new Button("Save Weight");
            updateBtn.setOnAction(e -> {
                try {
                    c.setWeightPercentage(Double.parseDouble(weightField.getText().trim()));
                    rebuildTableColumnsAndData();
                    refreshSummaryStats();
                } catch (Exception ex) {
                    showError("Invalid Weight", ex.getMessage());
                }
            });
            Button delBtn = new Button("Delete");
            delBtn.setOnAction(e -> {
                model.deleteCategory(c.getName());
                rebuildTableColumnsAndData();
                refreshSummaryStats();
                refreshCategoryList(listBox, listScroll);
            });
            row.getChildren().addAll(nameLbl, new Label("Weight %:"), weightField, updateBtn, delBtn);
            listBox.getChildren().add(row);
        }
        listScroll.layout();
        listScroll.setVvalue(prevVvalue);
    }

    /**
     * Clears and rebuilds all table columns (student info, assignments, categories, and overall mark)
     * and refreshes the rows from the current model state.
     */
    @SuppressWarnings({ "unchecked", "unused" })
    private void rebuildTableColumnsAndData() {
        // Rebuilding columns from scratch keeps column headers in sync whenever assignments or categories change.
        gradeTable.getColumns().clear();
        TableColumn<Student, String> idCol = new TableColumn<>("ID");
        idCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getStudentId()));
        idCol.setPrefWidth(80);
        TableColumn<Student, String> firstCol = new TableColumn<>("First Name");
        firstCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getFirstName()));
        firstCol.setPrefWidth(100);
        TableColumn<Student, String> middleCol = new TableColumn<>("Middle Name");
        middleCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getMiddleName()));
        middleCol.setPrefWidth(100);
        TableColumn<Student, String> lastCol = new TableColumn<>("Last Name");
        lastCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getLastName()));
        lastCol.setPrefWidth(110);
        TableColumn<Student, String> dobCol = new TableColumn<>("DOB (Age)");
        dobCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getDobWithAgeDisplay()));
        dobCol.setPrefWidth(155);
        TableColumn<Student, String> stuEmailCol = new TableColumn<>("Student Email");
        stuEmailCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getStudentEmail()));
        stuEmailCol.setPrefWidth(175);
        TableColumn<Student, String> stuPhoneCol = new TableColumn<>("Student Phone");
        stuPhoneCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getStudentPhone()));
        stuPhoneCol.setPrefWidth(125);
        gradeTable.getColumns().addAll(idCol, firstCol, middleCol, lastCol, dobCol, stuEmailCol, stuPhoneCol);

        for (Assignment a : model.getAssignments()) {
            String sortOrder = model.getAssignmentSortOrder();
            String sortIndicator = a.getId().equals(model.getSortedAssignmentId())
                    ? (GradebookModel.SORT_DESCENDING.equals(sortOrder) ? " [High->Low]" : " [Low->High]") : "";
            TableColumn<Student, String> assignCol = new TableColumn<>(a.getTitle() + " (w=" + a.getWeightMultiplier() + ")" + sortIndicator);
            assignCol.setPrefWidth(195);
            // Turn off default TableView sorting so clicking the header label toggles custom assignment percentage sorting.
            assignCol.setSortable(false);
            Label headerClickLabel = new Label(assignCol.getText());
            headerClickLabel.setOnMouseClicked(evt -> {
                String next = model.toggleSortByAssignment(a.getId());
                rebuildTableColumnsAndData();
                setStatus("Sorted \"" + a.getTitle() + "\" " + (GradebookModel.SORT_DESCENDING.equals(next) ? "highest to lowest." : "lowest to highest."));
            });
            assignCol.setGraphic(headerClickLabel);
            assignCol.setText("");
            assignCol.setCellValueFactory(d -> {
                Student s = d.getValue();
                ScoreEntry se = s.getScore(a.getId());
                if (se == null || se.isExcluded()) {
                    return new SimpleStringProperty("EXCLUDED");
                }
                Double pct = se.getAssignmentPercentage(a);
                return new SimpleStringProperty(String.format("%.1f/%.1f (w %.2f/%.2f, %.1f%%)", se.getRawEarned(), a.getRawTotal(), se.getEarnedWeightPoints(a), se.getTotalWeightPoints(a), pct == null ? 0.0 : pct));
            });
            gradeTable.getColumns().add(assignCol);
        }

        for (Category cat : model.getCategories()) {
            TableColumn<Student, String> catCol = new TableColumn<>(cat.getName() + " (" + String.format("%.0f%%", cat.getWeightPercentage()) + ")");
            catCol.setPrefWidth(210);
            catCol.setCellValueFactory(d -> {
                Student s = d.getValue();
                Double catPct = s.getCategoryPercentage(cat.getName(), model.getAssignments());
                if (catPct == null) {
                    return new SimpleStringProperty("N/A (0.00 / 0.00 w)");
                }
                return new SimpleStringProperty(String.format("%.1f%% (%.2f/%.2f w | %.2f/%.1f%%)", catPct, s.getCategoryEarnedWeight(cat.getName(), model.getAssignments()), s.getCategoryTotalWeight(cat.getName(), model.getAssignments()), s.getEarnedCoursePointsFromCategory(cat, model.getAssignments()), cat.getWeightPercentage()));
            });
            gradeTable.getColumns().add(catCol);
        }

        TableColumn<Student, String> overallCol = new TableColumn<>("Overall Mark (%)");
        overallCol.setPrefWidth(130);
        overallCol.setCellValueFactory(d -> {
            Double overall = d.getValue().getOverallPercentage(model.getCategories(), model.getAssignments());
            return new SimpleStringProperty(overall == null ? "N/A" : String.format("%.2f%%", overall));
        });
        gradeTable.getColumns().add(overallCol);
        gradeTable.setItems(FXCollections.observableArrayList(model.getStudents()));
    }

    /**
     * Refreshes the class mean, median, and model item counts shown in the bottom bar.
     */
    private void refreshSummaryStats() {
        Double mean = model.getClassMeanPercentage();
        Double median = model.getClassMedianPercentage();
        classStatsLabel.setText("Class Mean: " + (mean == null ? "--%" : String.format("%.2f%%", mean)) + "  |  Class Median: " + (median == null ? "--%" : String.format("%.2f%%", median)));
        refreshModelCounts();
    }

    /**
     * Updates the label showing how many students, assignments, and categories are in {@code model}.
     */
    private void refreshModelCounts() {
        if (modelCountsLabel == null || model == null) {
            return;
        }
        int studentCount = model.getStudents().size();
        int assignmentCount = model.getAssignments().size();
        int categoryCount = model.getCategories().size();
        modelCountsLabel.setText("Students: " + studentCount + " | Assignments: " + assignmentCount + " | Categories: " + categoryCount);
    }

    /**
     * Updates the status message on the bottom right of the window.
     *
     * @param message status text to display.
     */
    private void setStatus(String message) {
        statusLabel.setText(message);
    }

    /**
     * Displays a modal error dialog with the given title and message.
     *
     * @param title   window title for the error alert.
     * @param message explanation of what went wrong.
     */
    private void showError(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}