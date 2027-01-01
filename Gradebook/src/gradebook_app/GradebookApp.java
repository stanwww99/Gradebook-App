package gradebook_app;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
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
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

/**
 * Date: December 27, 2026
 *
 * Description: JavaFX user interface for the ICS4U classroom gradebook.
 * Provides buttons and dialogs for managing students, contacts, assignments,
 * scores, and grading categories, importing/exporting CSV files, and viewing
 * the live gradebook table and class statistics for classroom assignment analysis.
 *
 * @author Stanley Weng
 */
public class GradebookApp extends Application {

    /** Strict ISO date formatter (YYYY-MM-DD) for parsing birthdates consistently. */
    private static final DateTimeFormatter STRICT_ISO_DATE = DateTimeFormatter.ISO_LOCAL_DATE;

    /** Holds all gradebook data (students, assignments, categories) and calculations. */
    private GradebookModel model;

    /** Main window for the JavaFX application. */
    private Stage primaryStage;

    /** Main spreadsheet-style table displaying students, assignments, categories, and overall marks. */
    private TableView<Student> gradeTable;

    /** Displays class mean and median percentages in the bottom bar. */
    private Label classStatsLabel;

    /** Displays current counts of students, assignments, and categories in the bottom bar. */
    private Label modelCountsLabel;

    /** Displays short feedback messages for the user's most recent action. */
    private Label statusLabel;

    /** Button that toggles between standard window size and maximized full-tab view. */
    private Button fullTabButton;

    /**
     * Standard JavaFX entry point that launches the application.
     *
     * @param args command-line arguments passed to the program.
     */
    public static void main(String[] args) {
        launch(args);
    }

    /**
     * Builds the main window layout, loads sample data on startup, and populates
     * the table and summary bar.
     *
     * @param stage the primary window provided by JavaFX.
     */
    @Override
    public void start(Stage stage) {
        this.primaryStage = stage;
        this.model = new GradebookModel();
        this.model.loadSampleData();
        primaryStage.setTitle("Classroom Gradebook");

        // BorderPane divides the screen into top, center, and bottom regions.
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
     * Creates the top toolbar area, split into a scrollable file/view bar on top
     * and a student/assignment/category action bar below it.
     *
     * @return VBox containing both toolbar rows.
     */
    @SuppressWarnings("unused")
    private VBox buildTopToolbar() {
        // First row: CSV import/export, export format selection, sample/clear data, and window toggle.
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

        // Export 1 student using the currently selected student row and chosen format.
        Button exportSingleStudentBtn = new Button("Export 1 Student");
        exportSingleStudentBtn.setOnAction(e -> handleSingleStudentExport(exportFormatBox.getValue()));

        // Export every student to its own <studentId>.csv file inside a chosen folder.
        Button exportAllByIdBtn = new Button("Export All by ID");
        exportAllByIdBtn.setOnAction(e -> handleExportAllStudentsById(exportFormatBox.getValue()));

        Button importSingleStudentBtn = new Button("Import 1 Student");
        importSingleStudentBtn.setOnAction(e -> handleSingleStudentImport());

        Button sampleBtn = new Button("Load Sample");
        sampleBtn.setOnAction(e -> {
            model.loadSampleData();
            rebuildTableColumnsAndData();
            refreshSummaryStats();
            setStatus("Loaded sample ICS4U gradebook data.");
        });

        Button clearAllBtn = new Button("Clear All");
        clearAllBtn.setStyle("-fx-background-color: #c62828; -fx-text-fill: white; -fx-font-weight: bold;");
        clearAllBtn.setOnAction(e -> handleClearAll());

        // Spacer pushes the view toggle button all the way to the right side of the row.
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        fullTabButton = new Button("Full Tab View");
        fullTabButton.setOnAction(e -> toggleFullTabMode());

        fileBar.getChildren().addAll(
                uploadOverrideBtn, uploadAddOnBtn, new Separator(),
                new Label("Format:"), exportFormatBox, exportCsvBtn, exportSingleBtn, importSingleBtn,
                new Separator(), exportSingleStudentBtn, exportAllByIdBtn, importSingleStudentBtn,
                new Separator(), sampleBtn, clearAllBtn, spacer, fullTabButton
        );

        // Wrap the file bar in a horizontal ScrollPane so buttons remain reachable on narrower screens.
        ScrollPane topScroll = new ScrollPane(fileBar);
        topScroll.setFitToHeight(true);
        topScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        topScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        topScroll.setStyle("-fx-background-color: transparent; -fx-background: transparent;");

        // Second row: actions for students, contacts, assignments, scores, and categories.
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

        Button editAssignmentBtn = new Button("Edit Assignment");
        editAssignmentBtn.setOnAction(e -> openEditAssignmentDialog());

        Button deleteAssignmentBtn = new Button("- Delete Assignment");
        deleteAssignmentBtn.setOnAction(e -> handleDeleteAssignmentDialog());

        Button editScoreBtn = new Button("Edit Score / Weight / Exclude");
        editScoreBtn.setOnAction(e -> openEditScoreDialog());

        Button editCategoriesBtn = new Button("Edit Categories & Weights");
        editCategoriesBtn.setOnAction(e -> openCategoryEditorDialog());

        actionBar.getChildren().addAll(
                addStudentBtn, editStudentBtn, deleteStudentBtn, contactsBtn, new Separator(),
                addAssignmentBtn, editAssignmentBtn, deleteAssignmentBtn, new Separator(),
                editScoreBtn, editCategoriesBtn
        );

        return new VBox(4, topScroll, actionBar);
    }

    /**
     * Creates the central gradebook area containing the main TableView inside a ScrollPane.
     *
     * @return VBox configured to expand with the window.
     */
    private VBox buildMainGradebookArea() {
        gradeTable = new TableView<>();
        // Keep column widths explicit so wide gradebooks scroll horizontally cleanly.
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
     * Creates the bottom bar showing class mean/median, item counts, and status messages.
     *
     * @return HBox representing the bottom summary bar.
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
     * Toggles the main window between maximized full-tab view and normal window size.
     */
    private void toggleFullTabMode() {
        boolean enteringFullTab = !primaryStage.isMaximized();
        primaryStage.setMaximized(enteringFullTab);
        fullTabButton.setText(enteringFullTab ? "Window Tab View" : "Full Tab View");
        setStatus(enteringFullTab ? "Switched to Full Tab view." : "Switched to Window Tab view.");
    }

    /**
     * Prompts for confirmation and clears all students, assignments, and categories from the model.
     */
    private void handleClearAll() {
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
     * Opens a file chooser and imports a full gradebook CSV either by overriding
     * existing data or merging with it.
     *
     * @param overrideExisting true to replace existing data; false to merge into it.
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
     * Opens a save dialog and exports the full gradebook in the chosen CSV format.
     *
     * @param format selected export format name.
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
     * Exports the currently selected student's marks as a single CSV file in the
     * format currently selected in the format dropdown.
     *
     * @param format selected export format name.
     */
    private void handleSingleStudentExport(String format) {
        if (model.getStudents().isEmpty()) {
            showError("No Students", "There are no students available to export.");
            return;
        }

        // Only export when the user has explicitly selected a student row in the table.
        Student target = gradeTable.getSelectionModel().getSelectedItem();
        if (target == null) {
            showError("No Student Selected", "Select a student row in the table first to export 1 student.");
            return;
        }

        String activeFormat = GradebookModel.normalizeExportFormat(format);
        String fileSlug = activeFormat.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_");
        String safeId = target.getStudentId().replaceAll("[^a-zA-Z0-9._-]+", "_");

        FileChooser chooser = new FileChooser();
        chooser.setTitle("Export 1 Student (" + activeFormat + ")");
        chooser.setInitialFileName(safeId + "_" + fileSlug + ".csv");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files (*.csv)", "*.csv"));
        File file = chooser.showSaveDialog(primaryStage);
        if (file == null) {
            return;
        }

        try {
            model.exportSingleStudentCsv(file, activeFormat, target);
            setStatus("Exported " + target.getFullName() + " (" + activeFormat + ") to " + file.getName() + ".");
        } catch (IOException ex) {
            showError("Single Student Export Error", "Could not export student CSV: " + ex.getMessage());
        }
    }

    /**
     * Prompts the user to select a folder and exports every student to an individual
     * CSV file named {@code <studentId>.csv} using the currently selected format.
     *
     * @param format selected export format name.
     */
    private void handleExportAllStudentsById(String format) {
        if (model.getStudents().isEmpty()) {
            showError("No Students", "There are no students available to export.");
            return;
        }

        String activeFormat = GradebookModel.normalizeExportFormat(format);

        DirectoryChooser dirChooser = new DirectoryChooser();
        dirChooser.setTitle("Choose Folder to Export Every Student by ID (" + activeFormat + ")");
        File dir = dirChooser.showDialog(primaryStage);
        if (dir == null) {
            return;
        }

        try {
            List<File> exported = model.exportAllStudentsIndividuallyById(dir, activeFormat);
            setStatus("Exported " + exported.size() + " student CSV file(s) (" + activeFormat + ") to " + dir.getName() + ".");
        } catch (IOException ex) {
            showError("Export All by ID Error", "Could not export student CSV files: " + ex.getMessage());
        }
    }

    /**
     * Opens a file chooser and imports a single student's profile and marks from a CSV file.
     */
    private void handleSingleStudentImport() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Import 1 Student CSV");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files (*.csv)", "*.csv"));
        File file = chooser.showOpenDialog(primaryStage);
        if (file == null) {
            return;
        }

        try {
            String summary = model.importSingleStudentCsv(file);
            rebuildTableColumnsAndData();
            refreshSummaryStats();
            setStatus(summary);
        } catch (IOException ex) {
            showError("Single Student Import Error", "Could not import student CSV: " + ex.getMessage());
        }
    }

    /**
     * Lets the user pick one assignment and exports its scores as a CSV file.
     *
     * @param format selected export format name.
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
     * Lets the user select a target assignment and import scores for it from a CSV file.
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
     * Shows an alert dialog if the student has a non-empty birthday warning message.
     *
     * @param student student whose birthday warning should be checked.
     */
    private void showBirthdayWarningIfAny(Student student) {
        if (student != null && student.getBirthdayWarning() != null && !student.getBirthdayWarning().isEmpty()) {
            showError("Birthday Notice", student.getBirthdayWarning() + " (" + student.getDateOfBirth() + ")");
        }
    }

    /**
     * Trims and validates a student email address, throwing an IllegalArgumentException if invalid.
     *
     * @param rawEmail raw email text from a form field.
     * @return trimmed valid email address.
     */
    private String requireValidEmail(String rawEmail) {
        String trimmed = rawEmail == null ? "" : rawEmail.trim();
        if (!Student.isValidEmail(trimmed)) {
            throw new IllegalArgumentException("please enter a valid email");
        }
        return trimmed;
    }

    /**
     * Opens a dialog to add a new student (and optionally an initial contact person),
     * handling duplicate student IDs either by merging or rejecting.
     */
    @SuppressWarnings("unused")
    private void openAddStudentDialog() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Add Student");
        dialog.setHeaderText("Enter new student details (Today: " + LocalDate.now() + " | Ages 0–17 require a contact)");

        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(8);
        grid.setPadding(new Insets(12));

        TextField firstField = new TextField();
        TextField middleField = new TextField();
        TextField lastField = new TextField();
        TextField idField = new TextField();

        LocalDate today = LocalDate.now();
        DatePicker dobPicker = new DatePicker(today);
        dobPicker.setPromptText("YYYY-MM-DD");

        // Update the age label live as the user picks or types a birth date.
        Label agePreviewLabel = new Label("Age: " + Period.between(today, today).getYears() + " yrs (Contact required for 0–17)");
        dobPicker.valueProperty().addListener((obs, o, n) -> {
            if (n == null || n.isAfter(LocalDate.now())) {
                agePreviewLabel.setText("Age: --");
            } else {
                int yrs = Period.between(n, LocalDate.now()).getYears();
                agePreviewLabel.setText("Age: " + yrs + " yrs" + (yrs <= 17 ? " (Contact required)" : ""));
            }
        });

        HBox dobRow = new HBox(8, dobPicker, agePreviewLabel);
        dobRow.setAlignment(Pos.CENTER_LEFT);

        TextField stuEmailField = new TextField();
        stuEmailField.setPromptText("student@school.edu (required)");
        TextField stuPhoneField = new TextField();
        stuPhoneField.setPromptText("Optional");

        CheckBox addContactCheck = new CheckBox("Add parent / guardian / emergency contact (required for ages 0–17)");
        addContactCheck.setSelected(true);

        ComboBox<String> roleBox = new ComboBox<>(FXCollections.observableArrayList(
                ContactPerson.ROLE_PARENT,
                ContactPerson.ROLE_GUARDIAN,
                ContactPerson.ROLE_EMERGENCY
        ));
        roleBox.setEditable(true);
        roleBox.setValue(ContactPerson.ROLE_PARENT);

        TextField contactNameField = new TextField();
        TextField contactEmailField = new TextField();
        contactEmailField.setPromptText("Email or Phone required (or both)");
        TextField contactPhoneField = new TextField();
        contactPhoneField.setPromptText("Email or Phone required (or both)");

        // Disable contact inputs whenever the user unchecks adding an initial contact.
        roleBox.disableProperty().bind(addContactCheck.selectedProperty().not());
        contactNameField.disableProperty().bind(addContactCheck.selectedProperty().not());
        contactEmailField.disableProperty().bind(addContactCheck.selectedProperty().not());
        contactPhoneField.disableProperty().bind(addContactCheck.selectedProperty().not());

        grid.add(new Label("First Name:"), 0, 0); grid.add(firstField, 1, 0);
        grid.add(new Label("Middle Name:"), 0, 1); grid.add(middleField, 1, 1);
        grid.add(new Label("Last Name:"), 0, 2); grid.add(lastField, 1, 2);
        grid.add(new Label("Student ID:"), 0, 3); grid.add(idField, 1, 3);
        grid.add(new Label("Date of Birth* (YYYY-MM-DD):"), 0, 4); grid.add(dobRow, 1, 4);
        grid.add(new Label("Student Email*:"), 0, 5); grid.add(stuEmailField, 1, 5);
        grid.add(new Label("Student Phone (Optional):"), 0, 6); grid.add(stuPhoneField, 1, 6);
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
                DateInputResult dobResult = readDatePickerOrEditor(dobPicker);
                String validEmail = requireValidEmail(stuEmailField.getText());
                String optionalPhone = stuPhoneField.getText() == null ? "" : stuPhoneField.getText().trim();
                String roleText = roleBox.isEditable() ? roleBox.getEditor().getText() : roleBox.getValue();

                List<ContactPerson> initialContacts = addContactCheck.isSelected()
                        ? Collections.singletonList(new ContactPerson(contactNameField.getText(), roleText, contactEmailField.getText(), contactPhoneField.getText()))
                        : Collections.emptyList();

                Student.validateMinorContactRequirement(dobResult.date, initialContacts);
                String cleanId = idField.getText() == null ? "" : idField.getText().trim();

                // Ask whether to merge if a student with this ID already exists.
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
                            cleanId, dobResult.date, validEmail, optionalPhone, initialContacts);
                    model.findStudentById(cleanId).ifPresent(s -> {
                        if (!dobResult.warning.isEmpty()) {
                            s.setBirthdayWarning(dobResult.warning);
                        }
                        showBirthdayWarningIfAny(s);
                    });
                    rebuildTableColumnsAndData();
                    refreshSummaryStats();
                    setStatus("Merged details into existing student " + cleanId + ".");
                    return;
                }

                if (!model.addStudent(firstField.getText(), middleField.getText(), lastField.getText(), cleanId, dobResult.date, validEmail, optionalPhone, initialContacts)) {
                    showError("Duplicate Student ID", "A student with that ID already exists.");
                    return;
                }

                model.findStudentById(cleanId).ifPresent(s -> {
                    if (!dobResult.warning.isEmpty()) {
                        s.setBirthdayWarning(dobResult.warning);
                    }
                    showBirthdayWarningIfAny(s);
                });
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

        LocalDate initialDob = selected.getDateOfBirth() == null ? LocalDate.now() : selected.getDateOfBirth();
        DatePicker dobPicker = new DatePicker(initialDob);
        dobPicker.setPromptText("YYYY-MM-DD");

        Label agePreviewLabel = new Label("Age: " + (selected.getAge() == null ? "--" : selected.getAge() + " yrs"));
        dobPicker.valueProperty().addListener((obs, o, n) -> agePreviewLabel.setText(
                n == null || n.isAfter(LocalDate.now()) ? "Age: --" : "Age: " + Period.between(n, LocalDate.now()).getYears() + " yrs"
        ));

        HBox dobRow = new HBox(8, dobPicker, agePreviewLabel);
        dobRow.setAlignment(Pos.CENTER_LEFT);

        TextField stuEmailField = new TextField(selected.getStudentEmail());
        TextField stuPhoneField = new TextField(selected.getStudentPhone());
        stuPhoneField.setPromptText("Optional");

        grid.add(new Label("First Name:"), 0, 0); grid.add(firstField, 1, 0);
        grid.add(new Label("Middle Name:"), 0, 1); grid.add(middleField, 1, 1);
        grid.add(new Label("Last Name:"), 0, 2); grid.add(lastField, 1, 2);
        grid.add(new Label("Student ID:"), 0, 3); grid.add(idField, 1, 3);
        grid.add(new Label("Date of Birth* (YYYY-MM-DD):"), 0, 4); grid.add(dobRow, 1, 4);
        grid.add(new Label("Student Email*:"), 0, 5); grid.add(stuEmailField, 1, 5);
        grid.add(new Label("Student Phone (Optional):"), 0, 6); grid.add(stuPhoneField, 1, 6);

        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        Optional<ButtonType> res = dialog.showAndWait();
        if (res.isPresent() && res.get() == ButtonType.OK) {
            try {
                DateInputResult dobResult = readDatePickerOrEditor(dobPicker);
                String validEmail = requireValidEmail(stuEmailField.getText());
                String optionalPhone = stuPhoneField.getText() == null ? "" : stuPhoneField.getText().trim();

                // Make sure updating the birth date doesn't violate minor contact rules for existing contacts.
                Student.validateMinorContactRequirement(dobResult.date, selected.getContacts());

                if (!model.updateStudent(selected, firstField.getText(), middleField.getText(), lastField.getText(),
                        idField.getText(), dobResult.date, validEmail, optionalPhone)) {
                    showError("Duplicate Student ID", "Another student already uses that ID.");
                    return;
                }

                if (!dobResult.warning.isEmpty()) {
                    selected.setBirthdayWarning(dobResult.warning);
                }

                rebuildTableColumnsAndData();
                refreshSummaryStats();
                setStatus("Updated student " + selected.getFullName() + " (" + selected.getStudentId() + ").");
                showBirthdayWarningIfAny(selected);
            } catch (IllegalArgumentException ex) {
                showError("Invalid Student Input", ex.getMessage());
            }
        }
    }

    /**
     * Opens a dialog to view, add, edit, or remove parents, guardians, and emergency
     * contacts for the currently selected student.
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

        ComboBox<String> roleBox = new ComboBox<>(FXCollections.observableArrayList(
                ContactPerson.ROLE_PARENT,
                ContactPerson.ROLE_GUARDIAN,
                ContactPerson.ROLE_EMERGENCY
        ));
        roleBox.setEditable(true);
        roleBox.setValue(ContactPerson.ROLE_PARENT);

        TextField nameField = new TextField();
        TextField emailField = new TextField();
        emailField.setPromptText("Email or Phone required (or both)");
        TextField phoneField = new TextField();
        phoneField.setPromptText("Email or Phone required (or both)");

        // Populate the form fields whenever a contact row is clicked.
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
            try {
                ContactPerson removed = selected.getContacts().get(idx);
                selected.removeContact(idx);
                items.setAll(selected.getContacts());
                nameField.clear();
                emailField.clear();
                phoneField.clear();
                setStatus("Removed contact \"" + removed.getName() + "\".");
            } catch (IllegalArgumentException ex) {
                showError("Contact Required", ex.getMessage());
            }
        });

        editGrid.add(new Label("Role:"), 0, 0); editGrid.add(roleBox, 1, 0);
        editGrid.add(new Label("Name:"), 0, 1); editGrid.add(nameField, 1, 1);
        editGrid.add(new Label("Email:"), 0, 2); editGrid.add(emailField, 1, 2);
        editGrid.add(new Label("Phone:"), 0, 3); editGrid.add(phoneField, 1, 3);

        VBox body = new VBox(8, new Label("Parents, Guardians & Emergency Contacts:"), contactList, editGrid,
                new HBox(8, addContactBtn, saveEditBtn, removeContactBtn));
        body.setPadding(new Insets(12));
        body.setPrefSize(560, 430);

        dialog.getDialogPane().setContent(body);
        dialog.getDialogPane().getButtonTypes().add(new ButtonType("Close", ButtonBar.ButtonData.CANCEL_CLOSE));
        dialog.showAndWait();
    }

    /**
     * Reads a DatePicker's text field or selected value and validates that it is a
     * non-future YYYY-MM-DD date, falling back to today with a warning if invalid.
     *
     * @param picker JavaFX DatePicker control to read from.
     * @return DateInputResult holding the resolved LocalDate and any warning message.
     */
    private DateInputResult readDatePickerOrEditor(DatePicker picker) {
        LocalDate today = LocalDate.now();
        String editorText = picker.getEditor() == null || picker.getEditor().getText() == null
                ? "" : picker.getEditor().getText().trim();

        // Check typed text first so invalid manual edits aren't silently ignored.
        if (!editorText.isEmpty()) {
            if (!editorText.matches("\\d{4}-\\d{2}-\\d{2}")) {
                return new DateInputResult(today,
                        "Birthday \"" + editorText + "\" is not in YYYY-MM-DD format; set to today (" + today + ").");
            }
            try {
                LocalDate parsed = LocalDate.parse(editorText, STRICT_ISO_DATE);
                if (parsed.isAfter(today)) {
                    return new DateInputResult(today,
                            "Birthday cannot be in the future; set to today (" + today + ").");
                }
                return new DateInputResult(parsed, "");
            } catch (DateTimeParseException ex) {
                return new DateInputResult(today,
                        "Birthday \"" + editorText + "\" is not a valid YYYY-MM-DD date; set to today (" + today + ").");
            }
        }

        if (picker.getValue() != null) {
            LocalDate val = picker.getValue();
            if (val.isAfter(today)) {
                return new DateInputResult(today,
                        "Birthday cannot be in the future; set to today (" + today + ").");
            }
            return new DateInputResult(val, "");
        }

        return new DateInputResult(today,
                "Birthday is mandatory and was blank; set to today (" + today + ").");
    }

    /**
     * Small helper container pairing a parsed birth date with any adjustment warning.
     * Kept private so date-parsing helpers can return both values together without needing a custom public class.
     */
    private static final class DateInputResult {
        /** The resolved birth date (or a fallback date if the raw input couldn't be used as-is). */
        final LocalDate date;
        /** Message explaining what was adjusted or defaulted, or empty when valid. */
        final String warning;

        /**
         * Stores a parsed birth date together with any warning produced during validation.
         *
         * @param date the resolved birth date
         * @param warning adjustment notice, or empty string if no warning applies
         */
        DateInputResult(LocalDate date, String warning) {
            this.date = date;
            this.warning = warning;
        }
    }

    /**
     * Deletes the currently selected student from the gradebook and refreshes the UI.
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
                Assignment created = model.addAssignment(
                        titleField.getText(),
                        categoryBox.getEditor().getText(),
                        Double.parseDouble(rawTotalField.getText().trim()),
                        Double.parseDouble(multiplierField.getText().trim())
                );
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
     * Prompts the user to pick an assignment and deletes it from the gradebook.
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
     * Opens a dialog to update a selected student's earned mark and exclusion flag,
     * as well as the assignment's raw total and weight multiplier.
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
     * Opens a dialog to view existing categories, update weights, reassign/delete or
     * delete categories, and add new categories.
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
     * Rebuilds the rows inside the category editor list while preserving scroll position.
     *
     * @param listBox    container VBox holding each category row.
     * @param listScroll enclosing ScrollPane whose vertical scroll position is restored.
     */
    @SuppressWarnings("unused")
    private void refreshCategoryList(VBox listBox, ScrollPane listScroll) {
        double prevVvalue = listScroll.getVvalue();
        listBox.getChildren().clear();

        for (Category c : model.getCategories()) {
            HBox row = new HBox(8);
            row.setAlignment(Pos.CENTER_LEFT);

            Label nameLbl = new Label(c.getName());
            nameLbl.setPrefWidth(190);

            TextField weightField = new TextField(Double.toString(c.getWeightPercentage()));
            weightField.setPrefWidth(75);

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

            // Only enable Reassign & Delete when at least one assignment uses this category.
            Button reassignDelBtn = new Button("Reassign & Delete");
            reassignDelBtn.setDisable(!model.hasAssignmentsInCategory(c.getName()));
            reassignDelBtn.setOnAction(e -> openReassignAndDeleteCategoryDialog(c.getName(), listBox, listScroll));

            Button delBtn = new Button("Delete");
            delBtn.setOnAction(e -> {
                try {
                    model.deleteCategory(c.getName());
                    rebuildTableColumnsAndData();
                    refreshSummaryStats();
                    refreshCategoryList(listBox, listScroll);
                    setStatus("Deleted category \"" + c.getName() + "\".");
                } catch (IllegalStateException ex) {
                    showError("Category In Use", ex.getMessage());
                }
            });

            row.getChildren().addAll(nameLbl, new Label("Weight %:"), weightField, updateBtn, reassignDelBtn, delBtn);
            listBox.getChildren().add(row);
        }

        listScroll.layout();
        listScroll.setVvalue(prevVvalue);
    }

    /**
     * Prompts the user for a target category and moves all assignments from
     * sourceCategory into that target before deleting sourceCategory.
     *
     * @param sourceCategory category being removed.
     * @param listBox        category list container to refresh after deletion.
     * @param listScroll     enclosing scroll pane for the category list.
     */
    private void openReassignAndDeleteCategoryDialog(String sourceCategory, VBox listBox, ScrollPane listScroll) {
        List<String> targetChoices = new ArrayList<>();
        for (Category other : model.getCategories()) {
            if (!other.getName().equalsIgnoreCase(sourceCategory)) {
                targetChoices.add(other.getName());
            }
        }

        String defaultChoice = targetChoices.isEmpty() ? "General" : targetChoices.get(0);
        ChoiceDialog<String> dialog = new ChoiceDialog<>(defaultChoice, targetChoices);
        dialog.setTitle("Reassign & Delete Category");
        dialog.setHeaderText("Move assignments from \"" + sourceCategory + "\" before deleting");
        dialog.setContentText("Target Category:");

        // Allow typing a brand-new target category name in addition to picking an existing one.
        ComboBox<String> combo = (ComboBox<String>) dialog.getDialogPane().lookup(".combo-box");
        if (combo != null) {
            combo.setEditable(true);
            if (combo.getValue() == null || combo.getValue().trim().isEmpty()) {
                combo.setValue(defaultChoice);
            }
        }

        Optional<String> chosen = dialog.showAndWait();
        if (chosen.isEmpty()) {
            return;
        }

        try {
            int moved = model.reassignAndDeleteCategory(sourceCategory, chosen.get());
            rebuildTableColumnsAndData();
            refreshSummaryStats();
            refreshCategoryList(listBox, listScroll);
            setStatus("Reassigned " + moved + " assignment(s) to \"" + chosen.get().trim() + "\" and deleted \"" + sourceCategory + "\".");
        } catch (IllegalArgumentException | IllegalStateException ex) {
            showError("Reassign & Delete Failed", ex.getMessage());
        }
    }

    /**
     * Rebuilds all columns and rows of the gradebook table based on the current
     * students, assignments, and categories in the model.
     */
    @SuppressWarnings({ "unchecked", "unused" })
    private void rebuildTableColumnsAndData() {
        gradeTable.getColumns().clear();

        // Fixed student profile columns at the left of the table.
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

        // Dynamic assignment columns; clicking a header toggles ascending/descending sort by that assignment.
        for (Assignment a : model.getAssignments()) {
            String sortOrder = model.getAssignmentSortOrder();
            String sortIndicator = a.getId().equals(model.getSortedAssignmentId())
                    ? (GradebookModel.SORT_DESCENDING.equals(sortOrder) ? " [High->Low]" : " [Low->High]") : "";
            TableColumn<Student, String> assignCol = new TableColumn<>(a.getTitle() + " (w=" + a.getWeightMultiplier() + ")" + sortIndicator);
            assignCol.setPrefWidth(195);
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
                return new SimpleStringProperty(String.format("%.1f/%.1f (w %.2f/%.2f, %.1f%%)",
                        se.getRawEarned(), a.getRawTotal(),
                        se.getEarnedWeightPoints(a), se.getTotalWeightPoints(a),
                        pct == null ? 0.0 : pct));
            });
            gradeTable.getColumns().add(assignCol);
        }

        // Dynamic category summary columns showing percentage, weighted points, and earned course weight.
        for (Category cat : model.getCategories()) {
            TableColumn<Student, String> catCol = new TableColumn<>(cat.getName() + " (" + String.format("%.0f%%", cat.getWeightPercentage()) + ")");
            catCol.setPrefWidth(210);
            catCol.setCellValueFactory(d -> {
                Student s = d.getValue();
                Double catPct = s.getCategoryPercentage(cat.getName(), model.getAssignments());
                if (catPct == null) {
                    return new SimpleStringProperty("N/A (0.00 / 0.00 w)");
                }
                return new SimpleStringProperty(String.format("%.1f%% (%.2f/%.2f w | %.2f/%.1f%%)",
                        catPct,
                        s.getCategoryEarnedWeight(cat.getName(), model.getAssignments()),
                        s.getCategoryTotalWeight(cat.getName(), model.getAssignments()),
                        s.getEarnedCoursePointsFromCategory(cat, model.getAssignments()),
                        cat.getWeightPercentage()));
            });
            gradeTable.getColumns().add(catCol);
        }

        // Final overall course percentage column at the far right.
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
     * Refreshes the class mean and median labels and updates the bottom item counts.
     */
    private void refreshSummaryStats() {
        Double mean = model.getClassMeanPercentage();
        Double median = model.getClassMedianPercentage();
        classStatsLabel.setText("Class Mean: " + (mean == null ? "--%" : String.format("%.2f%%", mean))
                + "  |  Class Median: " + (median == null ? "--%" : String.format("%.2f%%", median)));
        refreshModelCounts();
    }

    /**
     * Updates the label showing how many students, assignments, and categories are in the model.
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
     * Updates the status message shown on the right side of the bottom bar.
     *
     * @param message status text to display.
     */
    private void setStatus(String message) {
        statusLabel.setText(message);
    }

    /**
     * Displays a modal error alert dialog with the given title and message.
     *
     * @param title   window title for the error dialog.
     * @param message error explanation shown to the user.
     */
    private void showError(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    /**
     * Opens a dialog to pick an assignment and edit its title, category, raw total,
     * and weight multiplier.
     */
    @SuppressWarnings("unused")
    private void openEditAssignmentDialog() {
        if (model.getAssignments().isEmpty()) {
            showError("No Assignments", "There are no assignments to edit.");
            return;
        }

        ChoiceDialog<Assignment> pickDialog = new ChoiceDialog<>(model.getAssignments().get(0), model.getAssignments());
        pickDialog.setTitle("Select Assignment");
        pickDialog.setHeaderText("Choose an assignment to edit");
        pickDialog.setContentText("Assignment:");
        Optional<Assignment> chosen = pickDialog.showAndWait();
        if (chosen.isEmpty()) {
            return;
        }

        Assignment target = chosen.get();
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Edit Assignment");
        dialog.setHeaderText("Update assignment settings for \"" + target.getTitle() + "\"");

        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(8);
        grid.setPadding(new Insets(12));

        TextField titleField = new TextField(target.getTitle());
        ComboBox<String> categoryBox = new ComboBox<>();
        for (Category c : model.getCategories()) {
            categoryBox.getItems().add(c.getName());
        }
        categoryBox.setEditable(true);
        categoryBox.setValue(target.getCategoryName());

        TextField rawTotalField = new TextField(Double.toString(target.getRawTotal()));
        TextField multiplierField = new TextField(Double.toString(target.getWeightMultiplier()));

        grid.add(new Label("Title:"), 0, 0); grid.add(titleField, 1, 0);
        grid.add(new Label("Category:"), 0, 1); grid.add(categoryBox, 1, 1);
        grid.add(new Label("Raw Total Marks:"), 0, 2); grid.add(rawTotalField, 1, 2);
        grid.add(new Label("Weight Multiplier:"), 0, 3); grid.add(multiplierField, 1, 3);

        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        Optional<ButtonType> res = dialog.showAndWait();
        if (res.isPresent() && res.get() == ButtonType.OK) {
            try {
                // Read from the text editor when editable so typed new categories are captured.
                String categoryText = categoryBox.isEditable()
                        ? categoryBox.getEditor().getText()
                        : categoryBox.getValue();
                double newRawTotal = Double.parseDouble(rawTotalField.getText().trim());
                double newMultiplier = Double.parseDouble(multiplierField.getText().trim());

                model.updateAssignment(target, titleField.getText(), categoryText, newRawTotal, newMultiplier);
                rebuildTableColumnsAndData();
                refreshSummaryStats();
                setStatus("Updated assignment \"" + target.getTitle() + "\".");
            } catch (NumberFormatException ex) {
                showError("Invalid Number", "Raw total and weight multiplier must be valid numbers.");
            } catch (IllegalArgumentException ex) {
                showError("Invalid Assignment", ex.getMessage());
            }
        }
    }
}