import java.io.File;
import java.io.IOException;
import java.util.Locale;


/**
 * JavaFX 25 desktop GUI for the ICS4U PowerSchool-style Gradebook.
 * Supports entering raw marks, raw totals, and weight multipliers, toggling
 * assignment score sorting (highest-to-lowest / lowest-to-highest), viewing
 * category weight totals and class mean/median statistics, and CSV import/export.
 *
 * @author ICS4U Gradebook System
 * @version 1.0
 */
public class GradebookApp extends Application {

    private GradebookModel model;
    private final CsvGradebookService csvService = new CsvGradebookService();

    private TableView<Student> tableView;
    private ComboBox<Assignment> assignmentCombo;
    private ComboBox<String> categoryFilterCombo;
    private TextField studentIdField;
    private TextField firstNameField;
    private TextField middleNameField;
    private TextField lastNameField;
    private TextField rawMarkField;
    private TextField rawTotalField;
    private TextField weightField;
    private Label statsLabel;
    private Label categorySummaryLabel;

    @Override
    public void start(Stage primaryStage) {
        model = new GradebookModel("ICS4U-01 Computer Science");
        seedSampleClassroom();

        BorderPane root = new BorderPane();
        root.setPadding(new Insets(12));

        root.setTop(buildTopBar(primaryStage));
        root.setCenter(buildGradeTable());
        root.setBottom(buildBottomPanel());

        refreshAllViews();

        Scene scene = new Scene(root, 1280, 720);
        primaryStage.setTitle("ICS4U Gradebook — JavaFX 25");
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    private VBox buildTopBar(Stage stage) {
        HBox fileBar = new HBox(10);
        fileBar.setPadding(new Insets(0, 0, 8, 0));

        Button importBtn = new Button("Import CSV");
        importBtn.setOnAction(e -> handleImportCsv(stage));

        Button exportBtn = new Button("Export CSV");
        exportBtn.setOnAction(e -> handleExportCsv(stage));

        assignmentCombo = new ComboBox<>();
        assignmentCombo.setOnAction(e -> syncInputsWithSelectedAssignment());

        Button toggleSortBtn = new Button("Toggle Assignment Sort (High -> Low)");
        toggleSortBtn.setOnAction(e -> {
            Assignment selected = assignmentCombo.getValue();
            if (selected != null) {
                model.toggleSortByAssignment(selected.getId());
                String dir = model.isSortDescending() ? "High -> Low" : "Low -> High";
                toggleSortBtn.setText("Toggle Assignment Sort (" + dir + ")");
                refreshAllViews();
            }
        });

        categoryFilterCombo = new ComboBox<>();
        for (CategoryWeight cw : model.getCategories()) {
            categoryFilterCombo.getItems().add(cw.getName());
        }
        categoryFilterCombo.getSelectionModel().selectFirst();
        categoryFilterCombo.setOnAction(e -> refreshCategorySummary());

        fileBar.getChildren().addAll(
            importBtn, exportBtn,
            new Label("Assignment:"), assignmentCombo, toggleSortBtn,
            new Label("Category Breakdown:"), categoryFilterCombo
        );

        HBox entryBar = new HBox(8);
        studentIdField = new TextField();
        studentIdField.setPromptText("Student ID");
        studentIdField.setPrefWidth(95);

        firstNameField = new TextField();
        firstNameField.setPromptText("First Name");
        firstNameField.setPrefWidth(110);

        middleNameField = new TextField();
        middleNameField.setPromptText("Middle Name");
        middleNameField.setPrefWidth(110);

        lastNameField = new TextField();
        lastNameField.setPromptText("Last Name");
        lastNameField.setPrefWidth(115);

        rawMarkField = new TextField();
        rawMarkField.setPromptText("Raw Earned");
        rawMarkField.setPrefWidth(95);

        rawTotalField = new TextField();
        rawTotalField.setPromptText("Raw Total");
        rawTotalField.setPrefWidth(95);

        weightField = new TextField();
        weightField.setPromptText("Weight Mult.");
        weightField.setPrefWidth(95);

        Button saveMarkBtn = new Button("Save Mark & Weight");
        saveMarkBtn.setOnAction(e -> handleSaveMark());

        entryBar.getChildren().addAll(
            studentIdField, firstNameField, middleNameField, lastNameField,
            rawMarkField, rawTotalField, weightField, saveMarkBtn
        );

        return new VBox(6, fileBar, entryBar);
    }

    private TableView<Student> buildGradeTable() {
        tableView = new TableView<>();

        TableColumn<Student, String> idCol = new TableColumn<>("Student ID");
        idCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getStudentId()));

        TableColumn<Student, String> firstCol = new TableColumn<>("First Name");
        firstCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getFirstName()));

        TableColumn<Student, String> middleCol = new TableColumn<>("Middle Name");
        middleCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getMiddleName()));

        TableColumn<Student, String> lastCol = new TableColumn<>("Last Name");
        lastCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getLastName()));

        TableColumn<Student, String> assignCol = new TableColumn<>("Assignment (Raw / EarnedWt / TotalWt / %)");
        assignCol.setCellValueFactory(c -> {
            Assignment selected = assignmentCombo.getValue();
            if (selected == null) return new SimpleStringProperty("-");
            Double raw = c.getValue().getRawMark(selected.getId());
            if (raw == null) return new SimpleStringProperty("N/A");
            double earnedWt = raw * selected.getWeightMultiplier();
            double totalWt = selected.getTotalWeightedPoints();
            double pct = (raw / selected.getRawTotal()) * 100.0;
            return new SimpleStringProperty(String.format(
                Locale.ROOT, "%.1f/%.1f | Wt %.1f/%.1f (%.1f%%)",
                raw, selected.getRawTotal(), earnedWt, totalWt, pct
            ));
        });

        TableColumn<Student, String> catCol = new TableColumn<>("Selected Category (EarnedWt/TotalWt | % | CoursePts)");
        catCol.setCellValueFactory(c -> {
            String cat = categoryFilterCombo.getValue();
            if (cat == null) return new SimpleStringProperty("-");
            double earnedWt = model.getCategoryEarnedWeight(c.getValue(), cat);
            double totalWt = model.getCategoryTotalWeight(c.getValue(), cat);
            double catPct = model.getCategoryPercentage(c.getValue(), cat);
            double coursePts = model.getCategoryWeightedCoursePoints(c.getValue(), cat);
            return new SimpleStringProperty(String.format(
                Locale.ROOT, "%.1f/%.1f (%.1f%%) | %.2f pts",
                earnedWt, totalWt, catPct, coursePts
            ));
        });

        TableColumn<Student, String> overallCol = new TableColumn<>("Overall Mark (%)");
        overallCol.setCellValueFactory(c -> new SimpleStringProperty(
            String.format(Locale.ROOT, "%.2f%%", model.getOverallPercentage(c.getValue()))
        ));

        tableView.getColumns().addAll(idCol, firstCol, middleCol, lastCol, assignCol, catCol, overallCol);
        tableView.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        return tableView;
    }

    private VBox buildBottomPanel() {
        statsLabel = new Label();
        statsLabel.setPadding(new Insets(10, 0, 4, 0));

        categorySummaryLabel = new Label();
        return new VBox(4, statsLabel, categorySummaryLabel);
    }

    private void handleSaveMark() {
        try {
            String id = studentIdField.getText();
            String first = firstNameField.getText();
            String middle = middleNameField.getText();
            String last = lastNameField.getText();
            double rawEarned = Double.parseDouble(rawMarkField.getText().trim());
            double rawTotal = Double.parseDouble(rawTotalField.getText().trim());
            double weight = Double.parseDouble(weightField.getText().trim());

            Assignment selected = assignmentCombo.getValue();
            if (selected == null) {
                showError("Please select an assignment first.");
                return;
            }
            selected.setRawTotal(rawTotal);
            selected.setWeightMultiplier(weight);

            Student student = model.getStudents().stream()
                .filter(s -> s.getStudentId().equalsIgnoreCase(id.trim()))
                .findFirst()
                .orElseGet(() -> new Student(id, first, middle, last));
            student.setRawMark(selected.getId(), rawEarned);
            model.addOrUpdateStudent(student);
            refreshAllViews();
        } catch (NumberFormatException ex) {
            showError("Raw earned, raw total, and weight multiplier must be valid numbers.");
        } catch (IllegalArgumentException ex) {
            showError(ex.getMessage());
        }
    }

    private void handleImportCsv(Stage stage) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Import Gradebook CSV");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files", "*.csv"));
        File file = chooser.showOpenDialog(stage);
        if (file != null) {
            try {
                model = csvService.importFromCsv(file.toPath(), model.getCourseTitle());
                rebuildAssignmentCombo();
                refreshAllViews();
            } catch (IOException | IllegalArgumentException ex) {
                showError("CSV Import Error: " + ex.getMessage());
            }
        }
    }

    private void handleExportCsv(Stage stage) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Export Gradebook CSV");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files", "*.csv"));
        chooser.setInitialFileName("gradebook_export.csv");
        File file = chooser.showSaveDialog(stage);
        if (file != null) {
            try {
                csvService.exportToCsv(model, file.toPath());
            } catch (IOException ex) {
                showError("CSV Export Error: " + ex.getMessage());
            }
        }
    }

    private void syncInputsWithSelectedAssignment() {
        Assignment selected = assignmentCombo.getValue();
        if (selected != null) {
            rawTotalField.setText(String.format(Locale.ROOT, "%.2f", selected.getRawTotal()));
            weightField.setText(String.format(Locale.ROOT, "%.2f", selected.getWeightMultiplier()));
        }
        refreshAllViews();
    }

    private void rebuildAssignmentCombo() {
        Assignment previous = assignmentCombo.getValue();
        assignmentCombo.setItems(FXCollections.observableArrayList(model.getAssignments()));
        if (previous != null) {
            model.findAssignmentById(previous.getId()).ifPresent(assignmentCombo::setValue);
        }
        if (assignmentCombo.getValue() == null && !model.getAssignments().isEmpty()) {
            assignmentCombo.getSelectionModel().selectFirst();
        }
    }

    private void refreshAllViews() {
        tableView.setItems(FXCollections.observableArrayList(model.getStudents()));
        statsLabel.setText(String.format(
            Locale.ROOT,
            "Class Mean: %.2f%%   |   Class Median: %.2f%%   |   Students: %d",
            model.getClassMeanPercentage(),
            model.getClassMedianPercentage(),
            model.getStudents().size()
        ));
        refreshCategorySummary();
        tableView.refresh();
    }

    private void refreshCategorySummary() {
        String cat = categoryFilterCombo.getValue();
        if (cat == null) return;
        double catWeightPct = model.findCategory(cat)
            .map(CategoryWeight::getWeightPercentage)
            .orElse(0.0);
        double classTotalCatWeight = model.getAssignments().stream()
            .filter(a -> a.getCategoryName().equalsIgnoreCase(cat))
            .mapToDouble(Assignment::getTotalWeightedPoints)
            .sum();
        categorySummaryLabel.setText(String.format(
            Locale.ROOT,
            "Category '%s' Weight Share: %.1f%%   |   Assignment Weighted Points Pool: %.2f",
            cat, catWeightPct, classTotalCatWeight
        ));
    }

    private void seedSampleClassroom() {
        Assignment a1 = new Assignment("A1", "Recursion Lab", "Thinking", 20.0, 1.5);
        Assignment a2 = new Assignment("A2", "OOP Design Test", "Knowledge", 40.0, 1.0);
        model.addAssignment(a1);
        model.addAssignment(a2);

        Student s1 = new Student("100401", "Maya", "Lee", "Patel");
        s1.setRawMark("A1", 18.0);
        s1.setRawMark("A2", 36.0);

        Student s2 = new Student("100402", "Liam", "", "Chen");
        s2.setRawMark("A1", 15.5);
        s2.setRawMark("A2", 32.0);

        Student s3 = new Student("100403", "Noah", "James", "Taylor");
        s3.setRawMark("A1", 19.5);
        s3.setRawMark("A2", 38.0);

        model.addOrUpdateStudent(s1);
        model.addOrUpdateStudent(s2);
        model.addOrUpdateStudent(s3);

        rebuildAssignmentCombo();
    }

    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Gradebook Error");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    /**
     * Application entry point.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        launch(args);
    }
}