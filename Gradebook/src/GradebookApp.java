import java.io.File;
import java.io.IOException;
import java.util.Optional;
import javafx.application.Application;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

/**
 * Date: December 26, 2026
 * Author: Stanley Weng
 * Description: JavaFX user interface for the ICS4U classroom gradebook, providing
 * category and assignment management, student roster and contact editing, raw mark
 * and exclusion controls, assignment column sort toggling, full and single-assignment
 * PowerSchool, Brightspace, and Google Classroom CSV import and export, scrollable
 * table viewing, and full-screen or windowed view toggling.
 */
public class GradebookApp extends Application {

    private GradebookModel model;
    private Stage primaryStage;
    private TableView<Student> gradeTable;
    private Label classStatsLabel;
    private Label statusLabel;
    private Button fullTabButton;

    /**
     * Launches the JavaFX application runtime and opens the gradebook window.
     *
     * @param args command-line arguments passed when starting the application.
     */
    public static void main(String[] args) {
        // Application.launch(...) starts the JavaFX thread and automatically calls start(Stage).
        launch(args);
    }

    /**
     * Initializes the gradebook model with sample ICS4U data, builds the primary
     * window layout, populates the table and summary bar, and displays the stage.
     *
     * @param stage the primary JavaFX stage for the application window.
     */
    @Override
    public void start(Stage stage) {
        // Save references to the stage and model so helper methods and button handlers can access them.
        this.primaryStage = stage;
        this.model = new GradebookModel();
        // Pre-populate sample data on startup so the UI is immediately usable and testable.
        this.model.loadSampleData();

        primaryStage.setTitle("Classroom Gradebook");

        // BorderPane naturally places the toolbar at top, the gradebook table in the center, and stats at bottom.
        BorderPane root = new BorderPane();
        root.setPadding(new Insets(12));
        root.setTop(buildTopToolbar());
        root.setCenter(buildMainGradebookArea());
        root.setBottom(buildBottomSummaryBar());

        // Build columns/rows and compute initial class averages before showing the window.
        rebuildTableColumnsAndData();
        refreshSummaryStats();

        Scene scene = new Scene(root, 1280, 760);
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    /**
     * Builds the two-row top toolbar containing CSV import/export controls (full and
     * single-assignment), sample and clear buttons, view mode toggle, and roster,
     * assignment, score, and category actions.
     *
     * @return a vertical layout container holding both toolbar rows.
     */
    private VBox buildTopToolbar() {
        // First row groups file/CSV actions, sample/clear controls, and the window-size toggle.
        HBox fileBar = new HBox(8);
        fileBar.setAlignment(Pos.CENTER_LEFT);

        Button uploadOverrideBtn = new Button("Upload CSV (Override)");
        // Pass true so importing replaces existing gradebook data rather than merging.
        uploadOverrideBtn.setOnAction(e -> handleCsvUpload(true));

        Button uploadAddOnBtn = new Button("Upload CSV (Add-On / Merge)");
        // Pass false so importing merges new/updated rows by student ID while keeping existing data.
        uploadAddOnBtn.setOnAction(e -> handleCsvUpload(false));

        // Populate the format dropdown directly from ExportFormat enum values so options stay in sync with the model.
        ComboBox<GradebookModel.ExportFormat> exportFormatBox = new ComboBox<>(
                FXCollections.observableArrayList(GradebookModel.ExportFormat.values()));
        exportFormatBox.setValue(GradebookModel.ExportFormat.POWERSCHOOL);

        Button exportCsvBtn = new Button("Export Full CSV");
        exportCsvBtn.setOnAction(e -> handleCsvExport(exportFormatBox.getValue()));

        Button exportSingleBtn = new Button("Export 1 Assignment");
        // Share the selected ExportFormat with single-assignment export so the format stays consistent.
        exportSingleBtn.setOnAction(e -> handleSingleAssignmentExport(exportFormatBox.getValue()));

        Button importSingleBtn = new Button("Import 1 Assignment");
        importSingleBtn.setOnAction(e -> handleSingleAssignmentImport());

        Button sampleBtn = new Button("Load Sample");
        sampleBtn.setOnAction(e -> {
            model.loadSampleData();
            // Refresh both the table and summary bar because sample data changes students, marks, and weights.
            rebuildTableColumnsAndData();
            refreshSummaryStats();
            setStatus("Loaded sample ICS4U gradebook data.");
        });

        Button clearAllBtn = new Button("Clear All");
        // Style Clear All in red so destructive data removal is visually distinct.
        clearAllBtn.setStyle("-fx-background-color: #c62828; -fx-text-fill: white; -fx-font-weight: bold;");
        clearAllBtn.setOnAction(e -> handleClearAll());

        // An expanding Region pushes fullTabButton to the far right edge of the file bar.
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        fullTabButton = new Button("Full Tab View");
        fullTabButton.setOnAction(e -> toggleFullTabMode());

        fileBar.getChildren().addAll(
                uploadOverrideBtn,
                uploadAddOnBtn,
                new Separator(),
                new Label("Format:"),
                exportFormatBox,
                exportCsvBtn,
                exportSingleBtn,
                importSingleBtn,
                new Separator(),
                sampleBtn,
                clearAllBtn,
                spacer,
                fullTabButton
        );

        // Wrap the top toolbar in a horizontal ScrollPane so toolbar buttons remain accessible on smaller screens.
        ScrollPane topScroll = new ScrollPane(fileBar);
        topScroll.setFitToHeight(true);
        topScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        // Disable vertical scrollbars on the single-row file bar since it only holds one row of buttons.
        topScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        // Make the ScrollPane background transparent so it blends cleanly into the top toolbar.
        topScroll.setStyle("-fx-background-color: transparent; -fx-background: transparent;");

        // Second row groups editing and management actions for students, assignments, scores, and categories.
        HBox actionBar = new HBox(8);
        actionBar.setAlignment(Pos.CENTER_LEFT);
        actionBar.setPadding(new Insets(8, 0, 4, 0));

        Button addStudentBtn = new Button("+ Add Student");
        addStudentBtn.setOnAction(e -> openAddStudentDialog());

        Button editStudentBtn = new Button("Edit Student");
        editStudentBtn.setOnAction(e -> openEditStudentDialog());

        Button deleteStudentBtn = new Button("- Delete Student");
        deleteStudentBtn.setOnAction(e -> handleDeleteSelectedStudent());

        Button addAssignmentBtn = new Button("+ Add Assignment");
        addAssignmentBtn.setOnAction(e -> openAddAssignmentDialog());

        Button deleteAssignmentBtn = new Button("- Delete Assignment");
        deleteAssignmentBtn.setOnAction(e -> handleDeleteAssignmentDialog());

        Button editScoreBtn = new Button("Edit Score / Weight / Exclude");
        editScoreBtn.setOnAction(e -> openEditScoreDialog());

        Button editCategoriesBtn = new Button("Edit Categories & Weights");
        editCategoriesBtn.setOnAction(e -> openCategoryEditorDialog());

        actionBar.getChildren().addAll(
                addStudentBtn,
                editStudentBtn,
                deleteStudentBtn,
                new Separator(),
                addAssignmentBtn,
                deleteAssignmentBtn,
                new Separator(),
                editScoreBtn,
                editCategoriesBtn
        );

        // Stack fileBar and actionBar vertically with a small gap so both rows remain visible at once.
        VBox topBox = new VBox(4, topScroll, actionBar);
        return topBox;
    }

    /**
     * Creates the central area holding the main gradebook table inside a ScrollPane
     * so large gradebook charts and wide column sets scroll smoothly in all directions.
     *
     * @return a vertical container wrapping the scrollable gradebook table.
     */
    private VBox buildMainGradebookArea() {
        gradeTable = new TableView<>();
        // Keep column widths unconstrained so horizontal scrolling works cleanly with many columns.
        gradeTable.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);
        // Allow gradeTable to expand vertically to fill available center space.
        VBox.setVgrow(gradeTable, Priority.ALWAYS);

        // Wrapping the table in a ScrollPane gives explicit scrollbars even when a big chart/table expands.
        ScrollPane tableScrollPane = new ScrollPane(gradeTable);
        // Let the ScrollPane size its content to the viewport width/height when content is smaller, while scrolling when larger.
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
     * Builds the bottom bar displaying class mean and median percentages on the left and
     * status updates on the right.
     *
     * @return a horizontal bar containing class summary statistics and status text.
     */
    private HBox buildBottomSummaryBar() {
        classStatsLabel = new Label("Class Mean: --% | Class Median: --%");
        // Bold and slightly larger font draws attention to key class-wide statistics.
        classStatsLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 13px;");

        statusLabel = new Label("Ready.");
        // Muted slate text keeps status feedback readable without competing with class stats.
        statusLabel.setStyle("-fx-text-fill: #37474f;");

        // Flexible spacer separates left-aligned statistics from right-aligned status messages.
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox bottomBar = new HBox(12, classStatsLabel, spacer, statusLabel);
        bottomBar.setAlignment(Pos.CENTER_LEFT);
        bottomBar.setPadding(new Insets(6, 4, 2, 4));
        return bottomBar;
    }

    /**
     * Toggles the primary window between maximized and normal size and updates the
     * toggle button label and status bar message.
     */
    private void toggleFullTabMode() {
        // Flip the current maximized state so calling this method always switches modes.
        boolean enteringFullTab = !primaryStage.isMaximized();
        primaryStage.setMaximized(enteringFullTab);
        // Update button text to describe the action that clicking it again will perform.
        fullTabButton.setText(enteringFullTab ? "Window Tab View" : "Full Tab View");
        setStatus(enteringFullTab ? "Switched to Full Tab view." : "Switched to Window Tab view.");
    }

    /**
     * Prompts for confirmation before clearing all students, assignments, and categories
     * from the gradebook and refreshing the display.
     */
    private void handleClearAll() {
        // Use a confirmation dialog so an accidental click on Clear All does not wipe data immediately.
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Clear Gradebook");
        alert.setHeaderText("Clear all students, assignments, and categories?");
        alert.setContentText("This action removes all current gradebook data.");
        Optional<ButtonType> result = alert.showAndWait();
        // Only clear data when the user explicitly confirms with OK.
        if (result.isPresent() && result.get() == ButtonType.OK) {
            model.clearAll();
            rebuildTableColumnsAndData();
            refreshSummaryStats();
            setStatus("Cleared all gradebook data.");
        }
    }

    /**
     * Opens a CSV file chooser and imports records in override mode (replacing existing
     * data) or add-on/merge mode (merging by student ID without wiping existing data).
     *
     * @param overrideExisting true to clear existing gradebook data first, false to merge.
     */
    private void handleCsvUpload(boolean overrideExisting) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(overrideExisting ? "Import CSV (Override Existing)" : "Import CSV (Add-On / Merge)");
        // Restrict file selection to .csv files so users do not accidentally pick unsupported files.
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files (*.csv)", "*.csv"));
        File file = chooser.showOpenDialog(primaryStage);
        // Return quietly if the user cancels the file chooser dialog.
        if (file == null) {
            return;
        }

        try {
            String summary = model.importCsv(file, overrideExisting);
            rebuildTableColumnsAndData();
            refreshSummaryStats();
            setStatus(summary);
        } catch (IOException ex) {
            // Surface file-reading or parsing failures in a clear alert rather than crashing the UI.
            showError("CSV Import Error", "Could not import CSV file: " + ex.getMessage());
        }
    }

    /**
     * Opens a save dialog for the selected export format and writes the full gradebook
     * to a CSV file.
     *
     * @param format the target export format chosen in the toolbar.
     */
    private void handleCsvExport(GradebookModel.ExportFormat format) {
        if (format == null) {
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Export " + format + " CSV");
        // Suggest a descriptive default filename that includes the chosen LMS/SIS format.
        chooser.setInitialFileName("gradebook_" + format.name().toLowerCase() + ".csv");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files (*.csv)", "*.csv"));
        File file = chooser.showSaveDialog(primaryStage);
        if (file == null) {
            return;
        }

        try {
            model.exportCsv(file, format);
            setStatus("Exported " + format + " CSV to " + file.getName() + ".");
        } catch (IOException ex) {
            showError("CSV Export Error", "Could not export CSV file: " + ex.getMessage());
        }
    }

    /**
     * Lets the user pick a single assignment and export only that assignment's CSV
     * in PowerSchool, Brightspace, or Google Classroom format.
     *
     * @param format the target export format chosen in the toolbar.
     */
    private void handleSingleAssignmentExport(GradebookModel.ExportFormat format) {
        // Guard against opening an empty ChoiceDialog when there are no assignments to export.
        if (model.getAssignments().isEmpty()) {
            showError("No Assignments", "There are no assignments available to export.");
            return;
        }
        GradebookModel.ExportFormat activeFormat = format == null ? GradebookModel.ExportFormat.POWERSCHOOL : format;

        // Default to the first assignment so the user can either accept it or pick another from the list.
        ChoiceDialog<Assignment> assignDialog = new ChoiceDialog<>(model.getAssignments().get(0), model.getAssignments());
        assignDialog.setTitle("Export Single Assignment");
        assignDialog.setHeaderText("Select an assignment to export as " + activeFormat + " CSV");
        assignDialog.setContentText("Assignment:");

        Optional<Assignment> chosen = assignDialog.showAndWait();
        if (chosen.isEmpty()) {
            return;
        }

        Assignment target = chosen.get();
        // Sanitize the assignment title into a clean snake_case filename prefix.
        String safeTitle = target.getTitle().toLowerCase().replaceAll("[^a-z0-9]+", "_");
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Export Single Assignment (" + activeFormat + ")");
        chooser.setInitialFileName(safeTitle + "_" + activeFormat.name().toLowerCase() + ".csv");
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
     * Lets the user choose a target assignment and import scores for that single assignment
     * from a PowerSchool, Brightspace, or Google Classroom CSV, merging by student ID.
     */
    private void handleSingleAssignmentImport() {
        // Require at least one existing assignment so imported scores have a clear destination column.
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
            // Pass the chosen assignment to the model so scores merge into that exact assignment.
            String summary = model.importSingleAssignmentCsv(file, chosen.get());
            rebuildTableColumnsAndData();
            refreshSummaryStats();
            setStatus(summary);
        } catch (IOException ex) {
            showError("Single Assignment Import Error", "Could not import single assignment CSV: " + ex.getMessage());
        }
    }

    /**
     * Opens a dialog to add a new student (including student and parent contact details)
     * and validates fields and duplicate student IDs.
     */
    private void openAddStudentDialog() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Add Student");
        dialog.setHeaderText("Enter new student and contact details");

        // GridPane aligns form labels on column 0 and text inputs neatly on column 1.
        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(8);
        grid.setPadding(new Insets(12));

        TextField firstField = new TextField();
        TextField middleField = new TextField();
        TextField lastField = new TextField();
        TextField idField = new TextField();
        TextField stuEmailField = new TextField();
        TextField stuPhoneField = new TextField();
        TextField parEmailField = new TextField();
        TextField parPhoneField = new TextField();

        grid.add(new Label("First Name:"), 0, 0);
        grid.add(firstField, 1, 0);
        grid.add(new Label("Middle Name:"), 0, 1);
        grid.add(middleField, 1, 1);
        grid.add(new Label("Last Name:"), 0, 2);
        grid.add(lastField, 1, 2);
        grid.add(new Label("Student ID:"), 0, 3);
        grid.add(idField, 1, 3);
        grid.add(new Label("Student Email:"), 0, 4);
        grid.add(stuEmailField, 1, 4);
        grid.add(new Label("Student Phone:"), 0, 5);
        grid.add(stuPhoneField, 1, 5);
        grid.add(new Label("Parent Email:"), 0, 6);
        grid.add(parEmailField, 1, 6);
        grid.add(new Label("Parent Phone:"), 0, 7);
        grid.add(parPhoneField, 1, 7);

        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        Optional<ButtonType> res = dialog.showAndWait();
        if (res.isPresent() && res.get() == ButtonType.OK) {
            try {
                boolean added = model.addStudent(
                        firstField.getText(),
                        middleField.getText(),
                        lastField.getText(),
                        idField.getText(),
                        stuEmailField.getText(),
                        stuPhoneField.getText(),
                        parEmailField.getText(),
                        parPhoneField.getText()
                );
                // model.addStudent returns false when the student ID already belongs to someone else.
                if (!added) {
                    showError("Duplicate Student ID", "A student with that ID already exists.");
                    return;
                }
                rebuildTableColumnsAndData();
                refreshSummaryStats();
                setStatus("Added student " + idField.getText().trim() + ".");
            } catch (IllegalArgumentException ex) {
                // Catch validation errors (such as missing required name or ID) and show a friendly alert.
                showError("Invalid Student Input", ex.getMessage());
            }
        }
    }

    /**
     * Opens a dialog pre-filled with the selected student's name, ID, and student/parent
     * contact details so they can be updated safely.
     */
    private void openEditStudentDialog() {
        Student selected = gradeTable.getSelectionModel().getSelectedItem();
        // Require an active table selection so the dialog knows which student record to edit.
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

        // Pre-populate each field with the student's existing value so blank edits are intentional.
        TextField firstField = new TextField(selected.getFirstName());
        TextField middleField = new TextField(selected.getMiddleName());
        TextField lastField = new TextField(selected.getLastName());
        TextField idField = new TextField(selected.getStudentId());
        TextField stuEmailField = new TextField(selected.getStudentEmail());
        TextField stuPhoneField = new TextField(selected.getStudentPhone());
        TextField parEmailField = new TextField(selected.getParentEmail());
        TextField parPhoneField = new TextField(selected.getParentPhone());

        grid.add(new Label("First Name:"), 0, 0);
        grid.add(firstField, 1, 0);
        grid.add(new Label("Middle Name:"), 0, 1);
        grid.add(middleField, 1, 1);
        grid.add(new Label("Last Name:"), 0, 2);
        grid.add(lastField, 1, 2);
        grid.add(new Label("Student ID:"), 0, 3);
        grid.add(idField, 1, 3);
        grid.add(new Label("Student Email:"), 0, 4);
        grid.add(stuEmailField, 1, 4);
        grid.add(new Label("Student Phone:"), 0, 5);
        grid.add(stuPhoneField, 1, 5);
        grid.add(new Label("Parent Email:"), 0, 6);
        grid.add(parEmailField, 1, 6);
        grid.add(new Label("Parent Phone:"), 0, 7);
        grid.add(parPhoneField, 1, 7);

        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        Optional<ButtonType> res = dialog.showAndWait();
        if (res.isPresent() && res.get() == ButtonType.OK) {
            try {
                boolean updated = model.updateStudent(
                        selected,
                        firstField.getText(),
                        middleField.getText(),
                        lastField.getText(),
                        idField.getText(),
                        stuEmailField.getText(),
                        stuPhoneField.getText(),
                        parEmailField.getText(),
                        parPhoneField.getText()
                );
                // Reject ID changes that would collide with another student already in the roster.
                if (!updated) {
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
     * Deletes the currently selected student row from the gradebook and refreshes the table
     * and summary statistics.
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
        setStatus("Removed student " + selected.getFullName() + " (" + selected.getStudentId() + ").");
    }

    /**
     * Opens a dialog to create a new assignment with a title, category, raw total points,
     * and weight multiplier.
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
        // Allow typing a new category name if the user wants one not yet in the list.
        categoryBox.setEditable(true);
        if (!categoryBox.getItems().isEmpty()) {
            categoryBox.setValue(categoryBox.getItems().get(0));
        }

        // Provide sensible default values ("20" raw marks and "1.0" weight) to speed up entry.
        TextField rawTotalField = new TextField("20");
        TextField multiplierField = new TextField("1.0");

        grid.add(new Label("Title:"), 0, 0);
        grid.add(titleField, 1, 0);
        grid.add(new Label("Category:"), 0, 1);
        grid.add(categoryBox, 1, 1);
        grid.add(new Label("Raw Total Marks:"), 0, 2);
        grid.add(rawTotalField, 1, 2);
        grid.add(new Label("Weight Multiplier:"), 0, 3);
        grid.add(multiplierField, 1, 3);

        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        Optional<ButtonType> res = dialog.showAndWait();
        if (res.isPresent() && res.get() == ButtonType.OK) {
            try {
                // Use categoryBox.getEditor().getText() because an editable ComboBox may hold newly typed text.
                double rawTotal = Double.parseDouble(rawTotalField.getText().trim());
                double mult = Double.parseDouble(multiplierField.getText().trim());
                Assignment created = model.addAssignment(titleField.getText(), categoryBox.getEditor().getText(), rawTotal, mult);
                rebuildTableColumnsAndData();
                refreshSummaryStats();
                setStatus("Added assignment \"" + created.getTitle() + "\".");
            } catch (NumberFormatException ex) {
                // Separate NumberFormatException from IllegalArgumentException so non-numeric text gives a clear hint.
                showError("Invalid Number", "Raw total and weight multiplier must be valid numbers.");
            } catch (IllegalArgumentException ex) {
                showError("Invalid Assignment", ex.getMessage());
            }
        }
    }

    /**
     * Prompts the user to pick an existing assignment and removes it from the gradebook.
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
            Assignment target = chosen.get();
            model.deleteAssignment(target.getId());
            rebuildTableColumnsAndData();
            refreshSummaryStats();
            setStatus("Deleted assignment \"" + target.getTitle() + "\".");
        }
    }

    /**
     * Opens dialogs for the selected student to choose an assignment and edit raw earned
     * marks, assignment raw total, weight multiplier, and exclusion status.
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

        // First dialog asks which assignment score to edit for the selected student.
        ChoiceDialog<Assignment> assignDialog = new ChoiceDialog<>(model.getAssignments().get(0), model.getAssignments());
        assignDialog.setTitle("Select Assignment");
        assignDialog.setHeaderText("Editing score for " + student.getFullName() + " (" + student.getStudentId() + ")");
        assignDialog.setContentText("Assignment:");

        Optional<Assignment> chosenAssign = assignDialog.showAndWait();
        if (chosenAssign.isEmpty()) {
            return;
        }

        Assignment assignment = chosenAssign.get();
        // getOrCreateScore ensures a ScoreEntry exists even if this student had no entry yet.
        ScoreEntry entry = student.getOrCreateScore(assignment.getId());

        // Second dialog lets the user adjust earned marks, assignment total/weight, and exclusion together.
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

        grid.add(new Label("Raw Earned Marks:"), 0, 0);
        grid.add(rawEarnedField, 1, 0);
        grid.add(new Label("Assignment Raw Total:"), 0, 1);
        grid.add(rawTotalField, 1, 1);
        grid.add(new Label("Weight Multiplier:"), 0, 2);
        grid.add(weightMultField, 1, 2);
        grid.add(excludeCheck, 0, 3, 2, 1);

        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        Optional<ButtonType> res = dialog.showAndWait();
        if (res.isPresent() && res.get() == ButtonType.OK) {
            try {
                double earned = Double.parseDouble(rawEarnedField.getText().trim());
                double total = Double.parseDouble(rawTotalField.getText().trim());
                double mult = Double.parseDouble(weightMultField.getText().trim());

                // Update both the shared Assignment settings and this student's ScoreEntry.
                assignment.setRawTotal(total);
                assignment.setWeightMultiplier(mult);
                entry.setRawEarned(earned);
                entry.setExcluded(excludeCheck.isSelected());

                rebuildTableColumnsAndData();
                refreshSummaryStats();
                setStatus("Updated score for " + student.getFullName() + " on \"" + assignment.getTitle() + "\".");
            } catch (NumberFormatException ex) {
                showError("Invalid Number", "Enter numeric values for marks, total, and weight multiplier.");
            } catch (IllegalArgumentException ex) {
                showError("Invalid Value", ex.getMessage());
            }
        }
    }

    /**
     * Opens a dialog to add categories, update existing category weights, or delete
     * categories from the gradebook.
     */
    private void openCategoryEditorDialog() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Edit Categories & Weights");
        dialog.setHeaderText("Add, update, or remove grading categories and percentage weights");

        VBox listBox = new VBox(6);
        listBox.setPadding(new Insets(10));

        // Scroll the category list when there are many categories so the Add Category form stays reachable.
        ScrollPane listScroll = new ScrollPane(listBox);
        listScroll.setFitToWidth(true);
        listScroll.setPrefHeight(220);

        // Separate form at the bottom allows adding a new category and weight percentage.
        GridPane addGrid = new GridPane();
        addGrid.setHgap(8);
        addGrid.setVgap(8);
        addGrid.setPadding(new Insets(10));
        TextField newCatName = new TextField();
        newCatName.setPromptText("Category name");
        TextField newCatWeight = new TextField("15");
        newCatWeight.setPromptText("Weight %");
        Button addCatBtn = new Button("Add Category");
        addCatBtn.setOnAction(e -> {
            try {
                model.addOrUpdateCategory(newCatName.getText(), Double.parseDouble(newCatWeight.getText().trim()));
                rebuildTableColumnsAndData();
                refreshSummaryStats();
                // Refresh rows in place instead of closing and reopening the dialog so state is preserved.
                refreshCategoryList(listBox, listScroll);
                newCatName.clear();
                setStatus("Added or updated category.");
            } catch (Exception ex) {
                showError("Invalid Category", ex.getMessage());
            }
        });
        addGrid.add(new Label("New Category:"), 0, 0);
        addGrid.add(newCatName, 1, 0);
        addGrid.add(new Label("Weight %:"), 0, 1);
        addGrid.add(newCatWeight, 1, 1);
        addGrid.add(addCatBtn, 1, 2);

        refreshCategoryList(listBox, listScroll);

        VBox content = new VBox(10, listScroll, new Separator(), addGrid);
        content.setPrefSize(560, 440);
        dialog.getDialogPane().setContent(content);
        // Use CANCEL_CLOSE button data so clicking Close dismisses the dialog without extra confirmation.
        dialog.getDialogPane().getButtonTypes().add(new ButtonType("Close", ButtonBar.ButtonData.CANCEL_CLOSE));
        dialog.showAndWait();
    }

    /**
     * Rebuilds the category rows inside listBox in place while preserving scroll position
     * and dialog state after adding or deleting a category.
     *
     * @param listBox    the container holding category editor rows.
     * @param listScroll the scroll pane wrapping listBox.
     */
    private void refreshCategoryList(VBox listBox, ScrollPane listScroll) {
        double prevVvalue = listScroll.getVvalue();
        listBox.getChildren().clear();

        // Build one row per category so each weight can be saved or each category deleted independently.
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
                    setStatus("Updated weight for " + c.getName() + ".");
                } catch (Exception ex) {
                    showError("Invalid Weight", ex.getMessage());
                }
            });
            Button delBtn = new Button("Delete");
            delBtn.setOnAction(e -> {
                model.deleteCategory(c.getName());
                rebuildTableColumnsAndData();
                refreshSummaryStats();
                // Update rows in place so long category lists do not reset dialog state on deletion.
                refreshCategoryList(listBox, listScroll);
                setStatus("Deleted category \"" + c.getName() + "\".");
            });
            row.getChildren().addAll(nameLbl, new Label("Weight %:"), weightField, updateBtn, delBtn);
            listBox.getChildren().add(row);
        }
        listScroll.layout();
        listScroll.setVvalue(prevVvalue);
    }

    /**
     * Rebuilds all columns and rows in the gradebook table to reflect current students,
     * contact details, assignments, categories, and active sort indicators.
     */
    private void rebuildTableColumnsAndData() {
        // Clear existing columns first so adding/deleting assignments or categories never duplicates columns.
        gradeTable.getColumns().clear();

        // Fixed student identity columns come first for easy row scanning.
        TableColumn<Student, String> idCol = new TableColumn<>("ID");
        idCol.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getStudentId()));
        idCol.setPrefWidth(80);

        TableColumn<Student, String> firstCol = new TableColumn<>("First Name");
        firstCol.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getFirstName()));
        firstCol.setPrefWidth(100);

        TableColumn<Student, String> middleCol = new TableColumn<>("Middle Name");
        middleCol.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getMiddleName()));
        middleCol.setPrefWidth(100);

        TableColumn<Student, String> lastCol = new TableColumn<>("Last Name");
        lastCol.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getLastName()));
        lastCol.setPrefWidth(110);

        // Student and parent contact columns sit right beside the roster columns for quick reference.
        TableColumn<Student, String> stuEmailCol = new TableColumn<>("Student Email");
        stuEmailCol.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getStudentEmail()));
        stuEmailCol.setPrefWidth(175);

        TableColumn<Student, String> stuPhoneCol = new TableColumn<>("Student Phone");
        stuPhoneCol.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getStudentPhone()));
        stuPhoneCol.setPrefWidth(125);

        TableColumn<Student, String> parEmailCol = new TableColumn<>("Parent Email");
        parEmailCol.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getParentEmail()));
        parEmailCol.setPrefWidth(175);

        TableColumn<Student, String> parPhoneCol = new TableColumn<>("Parent Phone");
        parPhoneCol.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getParentPhone()));
        parPhoneCol.setPrefWidth(125);

        gradeTable.getColumns().addAll(
                idCol, firstCol, middleCol, lastCol,
                stuEmailCol, stuPhoneCol, parEmailCol, parPhoneCol
        );

        // Dynamically generate one column per assignment so any number of assignments is supported.
        for (Assignment a : model.getAssignments()) {
            String sortIndicator = "";
            if (a.getId().equals(model.getSortedAssignmentId())) {
                sortIndicator = model.getAssignmentSortOrder() == GradebookModel.SortOrder.DESCENDING
                        ? " [High->Low]" : " [Low->High]";
            }

            TableColumn<Student, String> assignCol = new TableColumn<>(
                    a.getTitle() + " (w=" + a.getWeightMultiplier() + ")" + sortIndicator
            );
            assignCol.setPrefWidth(195);
            // Disable default column sorting so clicking the header toggles custom score sorting.
            assignCol.setSortable(false);

            // Attach a clickable Label as the column graphic so clicking the header sorts by assignment score.
            Label headerClickLabel = new Label(assignCol.getText());
            headerClickLabel.setOnMouseClicked(evt -> {
                GradebookModel.SortOrder nextOrder = model.toggleSortByAssignment(a.getId());
                rebuildTableColumnsAndData();
                String dirText = nextOrder == GradebookModel.SortOrder.DESCENDING ? "highest to lowest" : "lowest to highest";
                setStatus("Sorted \"" + a.getTitle() + "\" marks " + dirText + ".");
            });
            assignCol.setGraphic(headerClickLabel);
            // Blank out the column's own text because headerClickLabel already renders the label with click support.
            assignCol.setText("");

            assignCol.setCellValueFactory(data -> {
                Student s = data.getValue();
                ScoreEntry se = s.getScore(a.getId());
                if (se == null || se.isExcluded()) {
                    return new SimpleStringProperty("EXCLUDED");
                }
                double earnedW = se.getEarnedWeightPoints(a);
                double totalW = se.getTotalWeightPoints(a);
                Double pct = se.getAssignmentPercentage(a);
                String formatted = String.format(
                        "%.1f/%.1f (w %.2f/%.2f, %.1f%%)",
                        se.getRawEarned(),
                        a.getRawTotal(),
                        earnedW,
                        totalW,
                        pct == null ? 0.0 : pct
                );
                return new SimpleStringProperty(formatted);
            });

            gradeTable.getColumns().add(assignCol);
        }

        // Add category summary columns after individual assignments to show category % and course points.
        for (Category cat : model.getCategories()) {
            TableColumn<Student, String> catCol = new TableColumn<>(
                    cat.getName() + " (" + String.format("%.0f%%", cat.getWeightPercentage()) + ")"
            );
            catCol.setPrefWidth(210);
            catCol.setCellValueFactory(data -> {
                Student s = data.getValue();
                double earnedW = s.getCategoryEarnedWeight(cat.getName(), model.getAssignments());
                double totalW = s.getCategoryTotalWeight(cat.getName(), model.getAssignments());
                Double catPct = s.getCategoryPercentage(cat.getName(), model.getAssignments());
                double coursePts = s.getEarnedCoursePointsFromCategory(cat, model.getAssignments());

                // Show N/A when a student has no non-excluded weight in this category yet.
                if (catPct == null) {
                    return new SimpleStringProperty("N/A (0.00 / 0.00 w)");
                }
                return new SimpleStringProperty(String.format(
                        "%.1f%% (%.2f/%.2f w | %.2f/%.1f%%)",
                        catPct,
                        earnedW,
                        totalW,
                        coursePts,
                        cat.getWeightPercentage()
                ));
            });
            gradeTable.getColumns().add(catCol);
        }

        // Place the overall percentage column at the far right as the final summary column.
        TableColumn<Student, String> overallCol = new TableColumn<>("Overall Mark (%)");
        overallCol.setPrefWidth(130);
        overallCol.setCellValueFactory(data -> {
            Double overall = data.getValue().getOverallPercentage(model.getCategories(), model.getAssignments());
            return new SimpleStringProperty(overall == null ? "N/A" : String.format("%.2f%%", overall));
        });
        gradeTable.getColumns().add(overallCol);

        // Wrap the model's student list in an ObservableList so JavaFX TableView can observe rows.
        gradeTable.setItems(FXCollections.observableArrayList(model.getStudents()));
    }

    /**
     * Refreshes the bottom summary label with the latest class mean and median marks.
     */
    private void refreshSummaryStats() {
        Double mean = model.getClassMeanPercentage();
        Double median = model.getClassMedianPercentage();
        // Display "--%" when no student has an active overall mark yet.
        String meanStr = mean == null ? "--%" : String.format("%.2f%%", mean);
        String medianStr = median == null ? "--%" : String.format("%.2f%%", median);
        classStatsLabel.setText("Class Mean: " + meanStr + "  |  Class Median: " + medianStr);
    }

    /**
     * Updates the status label with a message describing the latest action.
     *
     * @param message the status text to display in the bottom bar.
     */
    private void setStatus(String message) {
        statusLabel.setText(message);
    }

    /**
     * Displays an error alert dialog with the specified title and message.
     *
     * @param title   the title shown on the error dialog window.
     * @param message the error message displayed to the user.
     */
    private void showError(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        // Set headerText to null so the alert uses a compact single-body layout.
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}