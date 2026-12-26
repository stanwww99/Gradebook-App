package com.ics4u.gradebook.util;

import com.ics4u.gradebook.model.Assignment;
import com.ics4u.gradebook.model.GradebookModel;
import com.ics4u.gradebook.model.Student;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Handles importing from and exporting to the gradebook CSV format.
 *
 * <p>CSV Header Format:
 * {@code StudentID,FirstName,MiddleName,LastName,Category,CategoryWeightPct,AssignmentID,AssignmentTitle,RawEarned,RawTotal,WeightMultiplier}</p>
 *
 * @author ICS4U Gradebook System
 * @version 1.0
 */
public class CsvGradebookService {

    /**
     * Standard CSV column header expected on import and written on export.
     */
    public static final String CSV_HEADER =
        "StudentID,FirstName,MiddleName,LastName,Category,CategoryWeightPct,AssignmentID,AssignmentTitle,RawEarned,RawTotal,WeightMultiplier";

    /**
     * Loads student marks, assignments, and category weights from a CSV file into a new {@link GradebookModel}.
     *
     * @param filePath    path to the CSV file
     * @param courseTitle title to assign to the loaded gradebook
     * @return populated {@link GradebookModel}
     * @throws IOException              if an I/O error occurs reading the file
     * @throws IllegalArgumentException if a row is malformed or contains invalid numbers
     */
    public GradebookModel importFromCsv(Path filePath, String courseTitle) throws IOException {
        GradebookModel model = new GradebookModel(courseTitle);
        try (BufferedReader reader = Files.newBufferedReader(filePath, StandardCharsets.UTF_8)) {
            String line;
            int lineNumber = 0;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                if (line.isBlank()) {
                    continue;
                }
                if (lineNumber == 1 && line.trim().equalsIgnoreCase(CSV_HEADER)) {
                    continue;
                }
                String[] cols = line.split(",", -1);
                if (cols.length != 11) {
                    throw new IllegalArgumentException(
                        String.format(Locale.ROOT, "Line %d: expected 11 CSV columns, found %d.", lineNumber, cols.length)
                    );
                }

                String studentId = cols[0].trim();
                String firstName = cols[1].trim();
                String middleName = cols[2].trim();
                String lastName = cols[3].trim();
                String category = cols[4].trim();
                double categoryWeightPct = Double.parseDouble(cols[5].trim());
                String assignmentId = cols[6].trim();
                String assignmentTitle = cols[7].trim();
                double rawEarned = Double.parseDouble(cols[8].trim());
                double rawTotal = Double.parseDouble(cols[9].trim());
                double weightMultiplier = Double.parseDouble(cols[10].trim());

                model.addOrUpdateCategory(category, categoryWeightPct);
                Assignment assignment = new Assignment(
                    assignmentId, assignmentTitle, category, rawTotal, weightMultiplier
                );
                model.addAssignment(assignment);

                Student student = model.getStudents().stream()
                    .filter(s -> s.getStudentId().equals(studentId))
                    .findFirst()
                    .orElseGet(() -> new Student(studentId, firstName, middleName, lastName));
                student.setRawMark(assignmentId, rawEarned);
                model.addOrUpdateStudent(student);
            }
        }
        return model;
    }

    /**
     * Exports all student assignment entries and category weight metadata to a CSV file.
     *
     * @param model    the gradebook model to export
     * @param filePath destination path for the CSV file
     * @throws IOException if an I/O error occurs writing the file
     */
    public void exportToCsv(GradebookModel model, Path filePath) throws IOException {
        try (BufferedWriter writer = Files.newBufferedWriter(filePath, StandardCharsets.UTF_8)) {
            writer.write(CSV_HEADER);
            writer.newLine();

            for (Student student : model.getStudents()) {
                for (Assignment assignment : model.getAssignments()) {
                    Double rawEarned = student.getRawMark(assignment.getId());
                    if (rawEarned == null) {
                        continue;
                    }
                    double catWeightPct = model.findCategory(assignment.getCategoryName())
                        .map(cw -> cw.getWeightPercentage())
                        .orElse(0.0);

                    String row = String.join(",",
                        escapeCsv(student.getStudentId()),
                        escapeCsv(student.getFirstName()),
                        escapeCsv(student.getMiddleName()),
                        escapeCsv(student.getLastName()),
                        escapeCsv(assignment.getCategoryName()),
                        String.format(Locale.ROOT, "%.2f", catWeightPct),
                        escapeCsv(assignment.getId()),
                        escapeCsv(assignment.getTitle()),
                        String.format(Locale.ROOT, "%.2f", rawEarned),
                        String.format(Locale.ROOT, "%.2f", assignment.getRawTotal()),
                        String.format(Locale.ROOT, "%.2f", assignment.getWeightMultiplier())
                    );
                    writer.write(row);
                    writer.newLine();
                }
            }
        }
    }

    private String escapeCsv(String value) {
        if (value == null) return "";
        return value.replace(",", " ").trim();
    }
}