import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Date: December 26, 2026
 * Author: Stanley Weng
 * Description: Core domain and data-management class for the ICS4U gradebook,
 * responsible for storing categories, assignments, and students, computing class
 * summary statistics, toggling assignment column sorting, and importing or exporting
 * full and single-assignment gradebook CSV files for PowerSchool, Brightspace, and
 * Google Classroom while merging student and contact records safely.
 */
/*
 * Exported CSV Format Examples (Header + Sample Row):
 *
 * 1. PowerSchool (Full):
 *    Header: Student ID,Last Name,First Name,Middle Name,Student Email,Student Phone,Parent Email,Parent Phone,<Assignment (pts, w=...)>,Final Grade (%)
 *    Row:    104821,Chen,Maya,Lin,maya.chen@school.edu,416-555-0141,parent.chen@example.com,416-555-0142,18,EX,92.50
 *
 * 2. Brightspace (Full):
 *    Header: OrgDefinedID,Username,Last Name,First Name,Student Email,Student Phone,Parent Email,Parent Phone,<Assignment Points Grade>,Weighted Grade,End-of-Line Indicator
 *    Row:    104821,maya.chen,Chen,Maya,maya.chen@school.edu,,,,18,,92.50,#
 *    (Note: Brightspace exports typically only include OrgDefinedID, Username, Last Name, First Name,
 *     and grades, so phone numbers and parent contact fields often have to be manually added or merged.)
 *
 * 3. Google Classroom (Full):
 *    Header: Last Name,First Name,Email Address,Student Phone,Parent Email,Parent Phone,<Assignment>,Overall Grade (%)
 *    Row:    Chen,Maya,maya.chen@school.edu,,,,18,,92.50
 *    (Note: Google Classroom exports usually provide name and student email, while Student ID,
 *     Student Phone, Parent Email, and Parent Phone may need to be manually added or merged.)
 */
public class GradebookModel {

    /**
     * Enumerates the supported learning management and student information CSV formats
     * used when exporting gradebook records.
     */
    public enum ExportFormat {
        POWERSCHOOL("PowerSchool"),
        BRIGHTSPACE("Brightspace"),
        GOOGLE_CLASSROOM("Google Classroom");

        private final String displayName;

        /**
         * Creates an export format constant with a human-readable display label.
         *
         * @param displayName the label shown in UI controls.
         */
        ExportFormat(String displayName) {
            // Store a friendly label so ComboBoxes and status messages show readable names instead of ENUM_CAPS.
            this.displayName = displayName;
        }

        /**
         * Returns the human-readable name for this export format.
         *
         * @return the display name string.
         */
        @Override
        public String toString() {
            // Overriding toString() lets JavaFX controls display displayName automatically.
            return displayName;
        }
    }

    /**
     * Represents the active sort direction when ordering students by an assignment column.
     */
    public enum SortOrder {
        NONE,
        DESCENDING,
        ASCENDING
    }

    // Use List implementations (ArrayList) so items keep a predictable display order in the UI and CSVs.
    private final List<Category> categories;
    private final List<Assignment> assignments;
    private final List<Student> students;
    private SortOrder assignmentSortOrder;
    private String sortedAssignmentId;

    /**
     * Constructs an empty gradebook model with no active assignment sort column.
     */
    public GradebookModel() {
        // Initialize empty lists so methods can safely add or iterate over data right after construction.
        this.categories = new ArrayList<>();
        this.assignments = new ArrayList<>();
        this.students = new ArrayList<>();
        // Start unsorted so the table preserves insertion/import order until a user clicks an assignment header.
        this.assignmentSortOrder = SortOrder.NONE;
        this.sortedAssignmentId = null;
    }

    /**
     * Populates the gradebook with sample ICS4U categories, assignments, and students
     * so users can test calculations, exclusions, sorting, contact fields, and CSV exports immediately.
     */
    public void loadSampleData() {
        // Wipe any prior state first so calling loadSampleData() twice never duplicates sample rows.
        clearAll();

        // Standard Ontario ICS4U achievement chart categories totaling 100%.
        categories.add(new Category("Knowledge & Understanding", 25.0));
        categories.add(new Category("Thinking & Inquiry", 25.0));
        categories.add(new Category("Application", 30.0));
        categories.add(new Category("Communication", 20.0));

        Assignment a1 = new Assignment("Java OOP Quiz 1", "Knowledge & Understanding", 20.0, 1.0);
        Assignment a2 = new Assignment("Recursion & Sorting Lab", "Thinking & Inquiry", 30.0, 1.5);
        Assignment a3 = new Assignment("Gradebook Data Model Project", "Application", 40.0, 2.0);
        Assignment a4 = new Assignment("Code Walkthrough & Javadoc", "Communication", 15.0, 1.0);

        assignments.addAll(Arrays.asList(a1, a2, a3, a4));

        // getOrCreateScore(...) creates a ScoreEntry on demand before setting the student's earned points.
        Student s1 = new Student("Maya", "Lin", "Chen", "104821",
                "maya.chen@school.edu", "416-555-0141", "wei.chen@example.com", "416-555-0142");
        s1.getOrCreateScore(a1.getId()).setRawEarned(18.0);
        s1.getOrCreateScore(a2.getId()).setRawEarned(27.0);
        s1.getOrCreateScore(a3.getId()).setRawEarned(37.0);
        s1.getOrCreateScore(a4.getId()).setRawEarned(14.0);

        Student s2 = new Student("Liam", "James", "Patel", "104822",
                "liam.patel@school.edu", "416-555-0151", "anita.patel@example.com", "416-555-0152");
        s2.getOrCreateScore(a1.getId()).setRawEarned(15.0);
        s2.getOrCreateScore(a2.getId()).setRawEarned(24.0);
        s2.getOrCreateScore(a3.getId()).setRawEarned(32.0);
        s2.getOrCreateScore(a4.getId()).setRawEarned(12.0);

        Student s3 = new Student("Noah", "", "Kim", "104823",
                "noah.kim@school.edu", "416-555-0161", "min.kim@example.com", "416-555-0162");
        s3.getOrCreateScore(a1.getId()).setRawEarned(19.0);
        s3.getOrCreateScore(a2.getId()).setRawEarned(28.5);
        s3.getOrCreateScore(a3.getId()).setRawEarned(39.0);
        s3.getOrCreateScore(a4.getId()).setRawEarned(14.5);

        Student s4 = new Student("Sophia", "Marie", "Garcia", "104824",
                "sophia.garcia@school.edu", "416-555-0171", "carlos.garcia@example.com", "416-555-0172");
        s4.getOrCreateScore(a1.getId()).setRawEarned(0.0);
        s4.getOrCreateScore(a2.getId()).setRawEarned(21.0);
        s4.getOrCreateScore(a3.getId()).setRawEarned(30.0);
        s4.getOrCreateScore(a4.getId()).setRawEarned(11.0);

        Student s5 = new Student("Ethan", "Ray", "Nguyen", "104825",
                "ethan.nguyen@school.edu", "416-555-0181", "lan.nguyen@example.com", "416-555-0182");
        s5.getOrCreateScore(a1.getId()).setRawEarned(17.0);
        s5.getOrCreateScore(a2.getId());
        // Mark this lab excluded rather than 0 so omitted work does not penalize the student's average.
        s5.getScore(a2.getId()).setExcluded(true);
        s5.getOrCreateScore(a3.getId()).setRawEarned(35.0);
        s5.getOrCreateScore(a4.getId()).setRawEarned(13.0);

        students.addAll(Arrays.asList(s1, s2, s3, s4, s5));
    }

    /**
     * Removes all categories, assignments, students, and active assignment sort state.
     */
    public void clearAll() {
        // Clear all three domain collections so no leftover records remain in memory.
        categories.clear();
        assignments.clear();
        students.clear();
        // Reset sort tracking because the previously sorted assignment no longer exists.
        assignmentSortOrder = SortOrder.NONE;
        sortedAssignmentId = null;
    }

    /**
     * Returns the list of grading categories in the gradebook.
     *
     * @return the list of Category objects.
     */
    public List<Category> getCategories() {
        return categories;
    }

    /**
     * Returns the list of assignments in the gradebook.
     *
     * @return the list of Assignment objects.
     */
    public List<Assignment> getAssignments() {
        return assignments;
    }

    /**
     * Returns the list of students in the gradebook.
     *
     * @return the list of Student objects.
     */
    public List<Student> getStudents() {
        return students;
    }

    /**
     * Adds a new grading category or updates the percentage weight of an existing
     * category with the same name.
     *
     * @param name             the display name of the category.
     * @param weightPercentage the non-negative percentage weight to assign.
     */
    public void addOrUpdateCategory(String name, double weightPercentage) {
        // Reuse an existing category if found so two categories with the same name do not coexist.
        Optional<Category> existing = findCategoryByName(name);
        if (existing.isPresent()) {
            existing.get().setWeightPercentage(weightPercentage);
        } else {
            categories.add(new Category(name, weightPercentage));
        }
    }

    /**
     * Deletes a category by name in a case-insensitive manner.
     *
     * @param categoryName the name of the category to remove.
     * @return true if a matching category was removed, false otherwise.
     */
    public boolean deleteCategory(String categoryName) {
        // removeIf cleanly deletes matching items while iterating without ConcurrentModificationException.
        return categories.removeIf(c -> c.getName().equalsIgnoreCase(categoryName));
    }

    /**
     * Finds a category matching the given name regardless of letter case or outer spaces.
     *
     * @param name the category name to look up.
     * @return an Optional containing the matching Category, if found.
     */
    public Optional<Category> findCategoryByName(String name) {
        // Return Optional.empty() instead of null so callers are reminded to handle missing matches safely.
        if (name == null) {
            return Optional.empty();
        }
        return categories.stream()
                .filter(c -> c.getName().equalsIgnoreCase(name.trim()))
                .findFirst();
    }

    /**
     * Adds a new assignment to the gradebook, creating a zero-weight placeholder category
     * if needed, and initializes default score entries for all existing students.
     *
     * @param title            the assignment title.
     * @param categoryName     the parent category name.
     * @param rawTotal         the maximum raw points available.
     * @param weightMultiplier the weight multiplier applied to the assignment.
     * @return the newly created Assignment.
     */
    public Assignment addAssignment(String title, String categoryName, double rawTotal, double weightMultiplier) {
        // Ensure every assignment points to a real category so category lookups never fail.
        if (findCategoryByName(categoryName).isEmpty()) {
            addOrUpdateCategory(categoryName, 0.0);
        }
        Assignment created = new Assignment(title, categoryName, rawTotal, weightMultiplier);
        assignments.add(created);
        // Pre-create a default ScoreEntry for every current student so every row has a slot for this assignment.
        for (Student s : students) {
            s.getOrCreateScore(created.getId());
        }
        return created;
    }

    /**
     * Deletes an assignment by ID, removes its score entries from all students, and resets
     * sort state if the deleted assignment was being used to sort the table.
     *
     * @param assignmentId the unique ID of the assignment to remove.
     * @return true if the assignment existed and was removed, false otherwise.
     */
    public boolean deleteAssignment(String assignmentId) {
        boolean removed = assignments.removeIf(a -> a.getId().equals(assignmentId));
        if (removed) {
            // Remove orphaned score entries from every student so deleted assignments do not linger in maps.
            for (Student s : students) {
                s.removeScore(assignmentId);
            }
            // Clear stale sort state so UI headers do not reference a removed column.
            if (assignmentId.equals(sortedAssignmentId)) {
                sortedAssignmentId = null;
                assignmentSortOrder = SortOrder.NONE;
            }
        }
        return removed;
    }

    /**
     * Adds a new student to the gradebook if their student ID is unique, initializing
     * score entries for all existing assignments.
     *
     * @param firstName  the student's first name.
     * @param middleName the student's middle name, or empty if none.
     * @param lastName   the student's last name.
     * @param studentId  the unique student identifier.
     * @return true if added, false if another student already uses that ID.
     */
    public boolean addStudent(String firstName, String middleName, String lastName, String studentId) {
        // Delegate to the 8-argument overload with blank contact fields to avoid duplicating logic.
        return addStudent(firstName, middleName, lastName, studentId, "", "", "", "");
    }

    /**
     * Adds a new student with contact information to the gradebook if their student ID is
     * unique, initializing score entries for all existing assignments.
     *
     * @param firstName    the student's first name.
     * @param middleName   the student's middle name, or empty if none.
     * @param lastName     the student's last name.
     * @param studentId    the unique student identifier.
     * @param studentEmail the student's email address, or empty if none.
     * @param studentPhone the student's phone number, or empty if none.
     * @param parentEmail  the parent's email address, or empty if none.
     * @param parentPhone  the parent's phone number, or empty if none.
     * @return true if added, false if another student already uses that ID.
     */
    public boolean addStudent(String firstName, String middleName, String lastName, String studentId,
                              String studentEmail, String studentPhone, String parentEmail, String parentPhone) {
        // Student ID is the primary key in this model, so reject duplicates before creating a Student.
        if (findStudentById(studentId).isPresent()) {
            return false;
        }
        Student student = new Student(firstName, middleName, lastName, studentId,
                studentEmail, studentPhone, parentEmail, parentPhone);
        // Initialize score entries for existing assignments so the new student appears cleanly in every column.
        for (Assignment a : assignments) {
            student.getOrCreateScore(a.getId());
        }
        students.add(student);
        return true;
    }

    /**
     * Updates an existing student's name and ID while preventing collisions with another
     * student record already in the gradebook.
     *
     * @param student       the student record to update.
     * @param newFirstName  the updated first name.
     * @param newMiddleName the updated middle name, or empty if none.
     * @param newLastName   the updated last name.
     * @param newStudentId  the updated student ID.
     * @return true if updated, false if student is null or another student owns the ID.
     */
    public boolean updateStudent(Student student, String newFirstName, String newMiddleName,
                                 String newLastName, String newStudentId) {
        if (student == null) {
            return false;
        }
        // Preserve existing contact details when calling the name/ID-only update helper.
        return updateStudent(student, newFirstName, newMiddleName, newLastName, newStudentId,
                student.getStudentEmail(), student.getStudentPhone(),
                student.getParentEmail(), student.getParentPhone());
    }

    /**
     * Updates an existing student's name, ID, and student/parent contact details while
     * preventing collisions with another student record already in the gradebook.
     *
     * @param student          the student record to update.
     * @param newFirstName     the updated first name.
     * @param newMiddleName    the updated middle name, or empty if none.
     * @param newLastName      the updated last name.
     * @param newStudentId     the updated student ID.
     * @param newStudentEmail  the updated student email address.
     * @param newStudentPhone  the updated student phone number.
     * @param newParentEmail   the updated parent email address.
     * @param newParentPhone   the updated parent phone number.
     * @return true if updated, false if student is null or another student owns the ID.
     */
    public boolean updateStudent(Student student, String newFirstName, String newMiddleName,
                                 String newLastName, String newStudentId,
                                 String newStudentEmail, String newStudentPhone,
                                 String newParentEmail, String newParentPhone) {
        if (student == null) {
            return false;
        }
        String trimmedId = newStudentId == null ? "" : newStudentId.trim();
        Optional<Student> existing = findStudentById(trimmedId);
        // Allow keeping the current student's own ID while blocking duplicates with others.
        if (existing.isPresent() && existing.get() != student) {
            return false;
        }
        student.setFirstName(newFirstName);
        student.setMiddleName(newMiddleName);
        student.setLastName(newLastName);
        student.setStudentId(trimmedId);
        student.setStudentEmail(newStudentEmail);
        student.setStudentPhone(newStudentPhone);
        student.setParentEmail(newParentEmail);
        student.setParentPhone(newParentPhone);
        return true;
    }

    /**
     * Deletes a student from the gradebook by student ID in a case-insensitive manner.
     *
     * @param studentId the student ID to remove.
     * @return true if a matching student was removed, false otherwise.
     */
    public boolean deleteStudent(String studentId) {
        // Guard against null studentId so calling deleteStudent(null) does not throw a NullPointerException.
        if (studentId == null) {
            return false;
        }
        return students.removeIf(s -> s.getStudentId().equalsIgnoreCase(studentId.trim()));
    }

    /**
     * Finds a student by student ID in a case-insensitive manner.
     *
     * @param studentId the student ID to search for.
     * @return an Optional containing the matching Student, if found.
     */
    public Optional<Student> findStudentById(String studentId) {
        if (studentId == null) {
            return Optional.empty();
        }
        return students.stream()
                .filter(s -> s.getStudentId().equalsIgnoreCase(studentId.trim()))
                .findFirst();
    }

    /**
     * Finds an existing student by student email address (case-insensitive) when a
     * CSV export such as Google Classroom omits student IDs.
     *
     * @param email the student email address to match.
     * @return an Optional containing the matching Student, if found.
     */
    private Optional<Student> findStudentByEmail(String email) {
        if (email == null || email.trim().isEmpty()) {
            return Optional.empty();
        }
        String target = email.trim().toLowerCase();
        return students.stream()
                .filter(s -> s.getStudentEmail() != null && s.getStudentEmail().trim().equalsIgnoreCase(target))
                .findFirst();
    }

    /**
     * Finds an assignment by title in a case-insensitive manner.
     *
     * @param title the assignment title to search for.
     * @return an Optional containing the matching Assignment, if found.
     */
    public Optional<Assignment> findAssignmentByTitle(String title) {
        if (title == null) {
            return Optional.empty();
        }
        return assignments.stream()
                .filter(a -> a.getTitle().equalsIgnoreCase(title.trim()))
                .findFirst();
    }

    /**
     * Toggles student sorting for a given assignment column between descending
     * (highest to lowest) and ascending (lowest to highest), placing excluded marks
     * at the bottom regardless of sort direction.
     *
     * @param assignmentId the unique ID of the assignment column to sort by.
     * @return the resulting SortOrder.
     */
    public SortOrder toggleSortByAssignment(String assignmentId) {
        Optional<Assignment> targetOpt = assignments.stream()
                .filter(a -> a.getId().equals(assignmentId))
                .findFirst();
        if (targetOpt.isEmpty()) {
            return SortOrder.NONE;
        }
        Assignment target = targetOpt.get();

        // Clicking a new assignment starts descending; clicking the active one alternates direction.
        if (!assignmentId.equals(sortedAssignmentId)) {
            sortedAssignmentId = assignmentId;
            assignmentSortOrder = SortOrder.DESCENDING;
        } else if (assignmentSortOrder == SortOrder.DESCENDING) {
            assignmentSortOrder = SortOrder.ASCENDING;
        } else {
            assignmentSortOrder = SortOrder.DESCENDING;
        }

        Comparator<Student> comparator = (s1, s2) -> {
            ScoreEntry e1 = s1.getScore(target.getId());
            ScoreEntry e2 = s2.getScore(target.getId());
            boolean ex1 = (e1 == null || e1.isExcluded());
            boolean ex2 = (e2 == null || e2.isExcluded());

            // Keep excluded entries at the bottom and tie-break deterministically by student ID.
            if (ex1 && ex2) {
                return s1.getStudentId().compareToIgnoreCase(s2.getStudentId());
            }
            if (ex1) {
                return 1;
            }
            if (ex2) {
                return -1;
            }

            Double p1 = e1.getAssignmentPercentage(target);
            Double p2 = e2.getAssignmentPercentage(target);
            int cmp = Double.compare(p1 == null ? 0.0 : p1, p2 == null ? 0.0 : p2);
            return assignmentSortOrder == SortOrder.DESCENDING ? -cmp : cmp;
        };

        // Sort the backing list in place so the UI table reflects the new order when rebuilt.
        students.sort(comparator);
        return assignmentSortOrder;
    }

    /**
     * Returns the current sort order applied to assignment columns.
     *
     * @return the active SortOrder.
     */
    public SortOrder getAssignmentSortOrder() {
        return assignmentSortOrder;
    }

    /**
     * Returns the ID of the assignment currently used for sorting, or null if none is active.
     *
     * @return the sorted assignment ID, or null.
     */
    public String getSortedAssignmentId() {
        return sortedAssignmentId;
    }

    /**
     * Computes the arithmetic mean overall percentage across students who have a
     * valid overall course mark.
     *
     * @return the class mean percentage, or null if no student has a valid mark.
     */
    public Double getClassMeanPercentage() {
        double sum = 0.0;
        int count = 0;
        for (Student s : students) {
            Double overall = s.getOverallPercentage(categories, assignments);
            // Only count students who actually have a valid mark so N/A rows do not distort the average.
            if (overall != null) {
                sum += overall;
                count++;
            }
        }
        return count == 0 ? null : sum / count;
    }

    /**
     * Computes the median overall percentage across students who have a valid overall
     * course mark, averaging the middle two values when the mark count is even.
     *
     * @return the class median percentage, or null if no student has a valid mark.
     */
    public Double getClassMedianPercentage() {
        List<Double> marks = new ArrayList<>();
        for (Student s : students) {
            Double overall = s.getOverallPercentage(categories, assignments);
            if (overall != null) {
                marks.add(overall);
            }
        }
        if (marks.isEmpty()) {
            return null;
        }
        // Median requires a sorted list so the middle index (or average of two middle indices) is meaningful.
        Collections.sort(marks);
        int mid = marks.size() / 2;
        if (marks.size() % 2 == 1) {
            return marks.get(mid);
        }
        return (marks.get(mid - 1) + marks.get(mid)) / 2.0;
    }

    /**
     * Imports roster, contact, and score records from a CSV file styled after PowerSchool,
     * Brightspace, or Google Classroom. When overrideExisting is false, matching student IDs
     * (or emails when IDs are omitted) are merged without wiping existing student details or
     * unrelated scores.
     *
     * @param file             the CSV file to read.
     * @param overrideExisting true to clear existing gradebook data first, false to merge/add-on.
     * @return a summary message stating how many student rows were imported or merged.
     * @throws IOException if the file cannot be read or contains no rows.
     */
    public String importCsv(File file, boolean overrideExisting) throws IOException {
        List<List<String>> rows = parseCsvRows(file);
        if (rows.isEmpty()) {
            throw new IOException("The selected CSV file is empty.");
        }

        if (overrideExisting) {
            // Override mode starts from a blank gradebook so old data is completely replaced.
            clearAll();
        }
        // Provide a default category so imported assignments have a valid container.
        if (categories.isEmpty()) {
            categories.add(new Category("General", 100.0));
        }

        List<String> headers = rows.get(0);
        // Map CSV column index -> Assignment ID so each cell lands in the right assignment column.
        Map<Integer, String> assignmentColumnMap = new LinkedHashMap<>();

        // Match flexible header variations across PowerSchool, Brightspace, Google Classroom, and contact CSVs.
        int idCol = findColumnIndex(headers, "student id", "studentid", "id", "orgdefinedid", "org defined id");
        int lastNameCol = findColumnIndex(headers, "last name", "lastname", "surname");
        int firstNameCol = findColumnIndex(headers, "first name", "firstname", "given name");
        int middleNameCol = findColumnIndex(headers, "middle name", "middlename");
        int fullNameCol = findColumnIndex(headers, "student name", "student", "name");
        int studentEmailCol = findColumnIndex(headers, "student email", "email address", "email");
        int studentPhoneCol = findColumnIndex(headers, "student phone", "phone", "student phone number", "phone number");
        int parentEmailCol = findColumnIndex(headers, "parent email", "guardian email", "parent email address");
        int parentPhoneCol = findColumnIndex(headers, "parent phone", "guardian phone", "parent phone number");

        for (int i = 0; i < headers.size(); i++) {
            String h = headers.get(i).trim();
            // Skip identity and contact columns because they map to Student fields, not assignments.
            if (h.isEmpty() || i == idCol || i == lastNameCol || i == firstNameCol
                    || i == middleNameCol || i == fullNameCol
                    || i == studentEmailCol || i == studentPhoneCol
                    || i == parentEmailCol || i == parentPhoneCol) {
                continue;
            }
            String lower = h.toLowerCase();
            // Skip LMS/SIS metadata and summary columns so they are not imported as assignments.
            if (lower.equals("username") || lower.equals("email address") || lower.equals("email")
                    || lower.equals("end-of-line indicator") || lower.equals("end of line indicator")
                    || lower.equals("#") || lower.equals("overall grade")
                    || lower.equals("overall points") || lower.equals("weighted grade")
                    || lower.equals("adjusted final grade numerator")
                    || lower.equals("adjusted final grade denominator")
                    || lower.equals("final grade (%)")) {
                continue;
            }

            // Strip PowerSchool weight suffix and Brightspace "Points Grade" suffix to match assignment titles.
            String cleanTitle = h.replaceAll("(?i)\\s*points grade$", "")
                    .replaceAll("\\s*\\([^)]*\\)$", "")
                    .trim();
            if (cleanTitle.isEmpty()) {
                continue;
            }

            Optional<Assignment> existingAssign = findAssignmentByTitle(cleanTitle);
            if (existingAssign.isPresent()) {
                assignmentColumnMap.put(i, existingAssign.get().getId());
            } else {
                Assignment added = addAssignment(cleanTitle, categories.get(0).getName(), 100.0, 1.0);
                assignmentColumnMap.put(i, added.getId());
            }
        }

        int processedStudents = 0;
        int mergedStudents = 0;
        for (int r = 1; r < rows.size(); r++) {
            List<String> row = rows.get(r);
            // Skip completely blank lines at the end or middle of a CSV file.
            if (isRowBlank(row)) {
                continue;
            }

            String idVal = idCol >= 0 && idCol < row.size() ? cleanBrightspaceHash(row.get(idCol)) : "";
            String lastVal = lastNameCol >= 0 && lastNameCol < row.size() ? stripStrayCommas(row.get(lastNameCol)) : "";
            String firstVal = firstNameCol >= 0 && firstNameCol < row.size() ? stripStrayCommas(row.get(firstNameCol)) : "";
            String middleVal = middleNameCol >= 0 && middleNameCol < row.size() ? stripStrayCommas(row.get(middleNameCol)) : "";
            String stuEmailVal = studentEmailCol >= 0 && studentEmailCol < row.size() ? row.get(studentEmailCol).trim() : "";
            String stuPhoneVal = studentPhoneCol >= 0 && studentPhoneCol < row.size() ? row.get(studentPhoneCol).trim() : "";
            String parEmailVal = parentEmailCol >= 0 && parentEmailCol < row.size() ? row.get(parentEmailCol).trim() : "";
            String parPhoneVal = parentPhoneCol >= 0 && parentPhoneCol < row.size() ? row.get(parentPhoneCol).trim() : "";

            // Fallback name splitting supports exports (including "Last, First") that combine names into one column.
            if ((firstVal.isEmpty() || lastVal.isEmpty()) && fullNameCol >= 0 && fullNameCol < row.size()) {
                String[] parsed = parseFullName(row.get(fullNameCol));
                if (firstVal.isEmpty()) {
                    firstVal = parsed[0];
                }
                if (middleVal.isEmpty()) {
                    middleVal = parsed[1];
                }
                if (lastVal.isEmpty()) {
                    lastVal = parsed[2];
                }
            }

            // Match by Student ID first; when ID is omitted (e.g., Google Classroom), fall back to email match.
            Optional<Student> existingStudent = idVal.isEmpty()
                    ? findStudentByEmail(stuEmailVal)
                    : findStudentById(idVal);
            Student targetStudent;
            if (existingStudent.isPresent() && !overrideExisting) {
                targetStudent = existingStudent.get();
                mergeStudentDetails(targetStudent, firstVal, middleVal, lastVal,
                        stuEmailVal, stuPhoneVal, parEmailVal, parPhoneVal);
                mergedStudents++;
            } else {
                // Provide safe fallback defaults when a CSV export omits first name, last name, or ID.
                if (firstVal.isEmpty()) {
                    firstVal = "Student";
                }
                if (lastVal.isEmpty()) {
                    lastVal = "Unknown";
                }
                // Google Classroom exports often omit school IDs, so generate a deterministic placeholder ID.
                if (idVal.isEmpty()) {
                    idVal = existingStudent.isPresent()
                            ? existingStudent.get().getStudentId()
                            : "ID-" + (1000 + students.size() + processedStudents + 1);
                }

                if (existingStudent.isPresent()) {
                    targetStudent = existingStudent.get();
                    mergeStudentDetails(targetStudent, firstVal, middleVal, lastVal,
                            stuEmailVal, stuPhoneVal, parEmailVal, parPhoneVal);
                } else {
                    targetStudent = new Student(firstVal, middleVal, lastVal, idVal,
                            stuEmailVal, stuPhoneVal, parEmailVal, parPhoneVal);
                    for (Assignment a : assignments) {
                        targetStudent.getOrCreateScore(a.getId());
                    }
                    students.add(targetStudent);
                }
            }

            // Apply each imported assignment score column while preserving scores for columns not in this CSV.
            for (Map.Entry<Integer, String> entry : assignmentColumnMap.entrySet()) {
                int colIdx = entry.getKey();
                String assignId = entry.getValue();
                if (colIdx < row.size()) {
                    applyScoreCellToStudent(targetStudent, assignId, row.get(colIdx).trim());
                }
            }
            processedStudents++;
        }

        if (overrideExisting) {
            return "Overrode gradebook with " + processedStudents + " student row(s) from " + file.getName() + ".";
        }
        return "Processed " + processedStudents + " student row(s) (" + mergedStudents
                + " merged by ID/email) from " + file.getName() + ".";
    }

    /**
     * Exports a single chosen assignment's scores (plus student/contact details) to a CSV
     * file formatted for PowerSchool, Brightspace, or Google Classroom.
     *
     * Why this method is separate from exportCsv: teachers often need to send or upload
     * marks for just one lab or quiz to an LMS/SIS without exporting the entire course gradebook.
     *
     * @param file       the destination CSV file.
     * @param format     the target ExportFormat (PowerSchool, Brightspace, or Google Classroom).
     * @param assignment the single Assignment to export.
     * @throws IOException if writing to the destination file fails.
     */
    public void exportSingleAssignmentCsv(File file, ExportFormat format, Assignment assignment) throws IOException {
        // Fail loudly with an IOException if no assignment was chosen so the UI can report an error cleanly.
        if (assignment == null) {
            throw new IOException("No assignment selected for single-assignment export.");
        }
        ExportFormat activeFormat = format == null ? ExportFormat.POWERSCHOOL : format;

        // Try-with-resources guarantees BufferedWriter and FileWriter close even if writing fails.
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
            List<String> header = new ArrayList<>();

            // Build platform-specific column headers so single-assignment files match each system's conventions.
            switch (activeFormat) {
                case BRIGHTSPACE:
                    header.add("OrgDefinedID");
                    header.add("Username");
                    header.add("Last Name");
                    header.add("First Name");
                    // Note: Brightspace grade exports typically omit contact fields; these columns may need manual entry.
                    header.add("Student Email");
                    header.add("Student Phone");
                    header.add("Parent Email");
                    header.add("Parent Phone");
                    header.add(assignment.getTitle() + " Points Grade");
                    header.add("End-of-Line Indicator");
                    break;

                case GOOGLE_CLASSROOM:
                    header.add("Last Name");
                    header.add("First Name");
                    header.add("Email Address");
                    // Note: Google Classroom usually only provides name/email; phone and parent contact may need manual entry.
                    header.add("Student Phone");
                    header.add("Parent Email");
                    header.add("Parent Phone");
                    header.add(assignment.getTitle());
                    break;

                case POWERSCHOOL:
                default:
                    header.add("Student ID");
                    header.add("Last Name");
                    header.add("First Name");
                    header.add("Middle Name");
                    header.add("Student Email");
                    header.add("Student Phone");
                    header.add("Parent Email");
                    header.add("Parent Phone");
                    header.add(assignment.getTitle() + " (" + formatNum(assignment.getRawTotal())
                            + " pts, w=" + formatNum(assignment.getWeightMultiplier()) + ")");
                    break;
            }

            writer.write(joinCsvLine(header));
            writer.newLine();

            for (Student s : students) {
                List<String> row = new ArrayList<>();
                ScoreEntry se = s.getScore(assignment.getId());
                boolean isExcluded = (se == null || se.isExcluded());

                switch (activeFormat) {
                    case BRIGHTSPACE:
                        row.add(s.getStudentId());
                        row.add(buildUsername(s));
                        row.add(s.getLastName());
                        row.add(s.getFirstName());
                        row.add(s.getStudentEmail());
                        row.add(s.getStudentPhone());
                        row.add(s.getParentEmail());
                        row.add(s.getParentPhone());
                        // Brightspace leaves excluded/ungraded cells blank rather than writing "EX".
                        row.add(isExcluded ? "" : formatNum(se.getRawEarned()));
                        // Brightspace grade imports use '#' in the end-of-line column to mark row boundaries.
                        row.add("#");
                        break;

                    case GOOGLE_CLASSROOM:
                        row.add(s.getLastName());
                        row.add(s.getFirstName());
                        row.add(resolveStudentEmail(s));
                        row.add(s.getStudentPhone());
                        row.add(s.getParentEmail());
                        row.add(s.getParentPhone());
                        row.add(isExcluded ? "" : formatNum(se.getRawEarned()));
                        break;

                    case POWERSCHOOL:
                    default:
                        row.add(s.getStudentId());
                        row.add(s.getLastName());
                        row.add(s.getFirstName());
                        row.add(s.getMiddleName());
                        row.add(s.getStudentEmail());
                        row.add(s.getStudentPhone());
                        row.add(s.getParentEmail());
                        row.add(s.getParentPhone());
                        // PowerSchool recognizes "EX" to exempt a student from a single assignment.
                        row.add(isExcluded ? "EX" : formatNum(se.getRawEarned()));
                        break;
                }

                writer.write(joinCsvLine(row));
                writer.newLine();
            }
        }
    }

    /**
     * Imports a single assignment's scores from a PowerSchool, Brightspace, or Google
     * Classroom CSV into a chosen target Assignment, checking for duplicate/existing
     * student IDs or emails and merging contact or student data without overriding existing students.
     *
     * Why this method merges rather than overrides: uploading marks for one assignment should
     * update that assignment's scores and fill in missing details without wiping other assignments
     * or overwriting existing student records.
     *
     * @param file             the CSV file to read.
     * @param targetAssignment the Assignment in the gradebook that will receive imported scores.
     * @return a summary message describing how many student records were updated or added.
     * @throws IOException if the file cannot be read, is empty, or targetAssignment is null.
     */
    public String importSingleAssignmentCsv(File file, Assignment targetAssignment) throws IOException {
        if (targetAssignment == null) {
            throw new IOException("No target assignment selected for single-assignment import.");
        }
        List<List<String>> rows = parseCsvRows(file);
        if (rows.isEmpty()) {
            throw new IOException("The selected CSV file is empty.");
        }

        // Ensure a category exists in case the gradebook was cleared before importing.
        if (categories.isEmpty()) {
            categories.add(new Category("General", 100.0));
        }

        List<String> headers = rows.get(0);
        // Resolve all identity and contact columns up front so they are excluded from score-column guessing.
        int idCol = findColumnIndex(headers, "student id", "studentid", "id", "orgdefinedid", "org defined id");
        int lastNameCol = findColumnIndex(headers, "last name", "lastname", "surname");
        int firstNameCol = findColumnIndex(headers, "first name", "firstname", "given name");
        int middleNameCol = findColumnIndex(headers, "middle name", "middlename");
        int fullNameCol = findColumnIndex(headers, "student name", "student", "name");
        int studentEmailCol = findColumnIndex(headers, "student email", "email address", "email");
        int studentPhoneCol = findColumnIndex(headers, "student phone", "phone", "student phone number", "phone number");
        int parentEmailCol = findColumnIndex(headers, "parent email", "guardian email", "parent email address");
        int parentPhoneCol = findColumnIndex(headers, "parent phone", "guardian phone", "parent phone number");

        // Locate the score column for the target assignment by title first, then fall back to the
        // first unrecognized non-metadata column so single-column exports from any LMS still work.
        int scoreCol = findAssignmentScoreColumn(headers, targetAssignment.getTitle(),
                idCol, lastNameCol, firstNameCol, middleNameCol, fullNameCol,
                studentEmailCol, studentPhoneCol, parentEmailCol, parentPhoneCol);

        int updatedExisting = 0;
        int addedNew = 0;

        for (int r = 1; r < rows.size(); r++) {
            List<String> row = rows.get(r);
            if (isRowBlank(row)) {
                continue;
            }

            // Note: LMS exports like Brightspace or Google Classroom often lack phone numbers or parent
            // contacts, so those columns may be blank in the CSV and must be manually added or merged later.
            String idVal = idCol >= 0 && idCol < row.size() ? cleanBrightspaceHash(row.get(idCol)) : "";
            String lastVal = lastNameCol >= 0 && lastNameCol < row.size() ? stripStrayCommas(row.get(lastNameCol)) : "";
            String firstVal = firstNameCol >= 0 && firstNameCol < row.size() ? stripStrayCommas(row.get(firstNameCol)) : "";
            String middleVal = middleNameCol >= 0 && middleNameCol < row.size() ? stripStrayCommas(row.get(middleNameCol)) : "";
            String stuEmailVal = studentEmailCol >= 0 && studentEmailCol < row.size() ? row.get(studentEmailCol).trim() : "";
            String stuPhoneVal = studentPhoneCol >= 0 && studentPhoneCol < row.size() ? row.get(studentPhoneCol).trim() : "";
            String parEmailVal = parentEmailCol >= 0 && parentEmailCol < row.size() ? row.get(parentEmailCol).trim() : "";
            String parPhoneVal = parentPhoneCol >= 0 && parentPhoneCol < row.size() ? row.get(parentPhoneCol).trim() : "";

            // Handle combined name columns (such as "Last, First" or "First Middle Last") when split columns are absent.
            if ((firstVal.isEmpty() || lastVal.isEmpty()) && fullNameCol >= 0 && fullNameCol < row.size()) {
                String[] parsed = parseFullName(row.get(fullNameCol));
                if (firstVal.isEmpty()) {
                    firstVal = parsed[0];
                }
                if (middleVal.isEmpty()) {
                    middleVal = parsed[1];
                }
                if (lastVal.isEmpty()) {
                    lastVal = parsed[2];
                }
            }

            // Check for an existing student ID first, then fall back to email when ID is missing.
            Optional<Student> existingStudent = idVal.isEmpty()
                    ? findStudentByEmail(stuEmailVal)
                    : findStudentById(idVal);
            Student targetStudent;
            if (existingStudent.isPresent()) {
                // Keep the existing Student instance and merge non-blank fields so existing data is not lost.
                targetStudent = existingStudent.get();
                mergeStudentDetails(targetStudent, firstVal, middleVal, lastVal,
                        stuEmailVal, stuPhoneVal, parEmailVal, parPhoneVal);
                updatedExisting++;
            } else {
                String safeFirst = firstVal.isEmpty() ? "Student" : firstVal;
                String safeLast = lastVal.isEmpty() ? "Unknown" : lastVal;
                // Generate a fallback ID only when the CSV provides no student ID (common in Google Classroom).
                String safeId = idVal.isEmpty() ? "ID-" + (1000 + students.size() + addedNew + 1) : idVal;

                targetStudent = new Student(safeFirst, middleVal, safeLast, safeId,
                        stuEmailVal, stuPhoneVal, parEmailVal, parPhoneVal);
                // Initialize default score slots for all assignments so the new student fits the whole gradebook.
                for (Assignment a : assignments) {
                    targetStudent.getOrCreateScore(a.getId());
                }
                students.add(targetStudent);
                addedNew++;
            }

            // Update only targetAssignment's score so marks for all other assignments remain untouched.
            if (scoreCol >= 0 && scoreCol < row.size()) {
                applyScoreCellToStudent(targetStudent, targetAssignment.getId(), row.get(scoreCol).trim());
            }
        }

        return "Single assignment \"" + targetAssignment.getTitle() + "\" imported from "
                + file.getName() + " (" + updatedExisting + " existing student(s) merged, "
                + addedNew + " new student(s) added).";
    }

    /**
     * Exports the gradebook roster, contact fields, assignment scores, and overall standing
     * to a CSV file formatted for PowerSchool, Brightspace, or Google Classroom.
     *
     * @param file   the destination CSV file.
     * @param format the target ExportFormat.
     * @throws IOException if writing to the destination file fails.
     */
    public void exportCsv(File file, ExportFormat format) throws IOException {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
            List<String> header = new ArrayList<>();

            // Each LMS/SIS expects different identity and summary columns around the assignment columns.
            switch (format) {
                case BRIGHTSPACE:
                    header.add("OrgDefinedID");
                    header.add("Username");
                    header.add("Last Name");
                    header.add("First Name");
                    // Note: Brightspace exports usually omit contact details; phone/parent fields may be manually added.
                    header.add("Student Email");
                    header.add("Student Phone");
                    header.add("Parent Email");
                    header.add("Parent Phone");
                    for (Assignment a : assignments) {
                        header.add(a.getTitle() + " Points Grade");
                    }
                    header.add("Weighted Grade");
                    header.add("End-of-Line Indicator");
                    break;

                case GOOGLE_CLASSROOM:
                    header.add("Last Name");
                    header.add("First Name");
                    header.add("Email Address");
                    // Note: Google Classroom exports usually lack student IDs, phone numbers, and parent contacts.
                    header.add("Student Phone");
                    header.add("Parent Email");
                    header.add("Parent Phone");
                    for (Assignment a : assignments) {
                        header.add(a.getTitle());
                    }
                    header.add("Overall Grade (%)");
                    break;

                case POWERSCHOOL:
                default:
                    header.add("Student ID");
                    header.add("Last Name");
                    header.add("First Name");
                    header.add("Middle Name");
                    header.add("Student Email");
                    header.add("Student Phone");
                    header.add("Parent Email");
                    header.add("Parent Phone");
                    for (Assignment a : assignments) {
                        header.add(a.getTitle() + " (" + formatNum(a.getRawTotal()) + " pts, w=" + formatNum(a.getWeightMultiplier()) + ")");
                    }
                    header.add("Final Grade (%)");
                    break;
            }

            writer.write(joinCsvLine(header));
            writer.newLine();

            for (Student s : students) {
                List<String> row = new ArrayList<>();
                Double overall = s.getOverallPercentage(categories, assignments);
                // Leave overall grade blank rather than printing "null" when a student has no active marks yet.
                String overallStr = overall == null ? "" : String.format("%.2f", overall);

                switch (format) {
                    case BRIGHTSPACE:
                        row.add(s.getStudentId());
                        row.add(buildUsername(s));
                        row.add(s.getLastName());
                        row.add(s.getFirstName());
                        row.add(s.getStudentEmail());
                        row.add(s.getStudentPhone());
                        row.add(s.getParentEmail());
                        row.add(s.getParentPhone());
                        for (Assignment a : assignments) {
                            ScoreEntry se = s.getScore(a.getId());
                            if (se == null || se.isExcluded()) {
                                row.add("");
                            } else {
                                row.add(formatNum(se.getRawEarned()));
                            }
                        }
                        row.add(overallStr);
                        // Brightspace grade imports use '#' in the end-of-line column to mark row boundaries.
                        row.add("#");
                        break;

                    case GOOGLE_CLASSROOM:
                        row.add(s.getLastName());
                        row.add(s.getFirstName());
                        row.add(resolveStudentEmail(s));
                        row.add(s.getStudentPhone());
                        row.add(s.getParentEmail());
                        row.add(s.getParentPhone());
                        for (Assignment a : assignments) {
                            ScoreEntry se = s.getScore(a.getId());
                            if (se == null || se.isExcluded()) {
                                row.add("");
                            } else {
                                row.add(formatNum(se.getRawEarned()));
                            }
                        }
                        row.add(overallStr);
                        break;

                    case POWERSCHOOL:
                    default:
                        row.add(s.getStudentId());
                        row.add(s.getLastName());
                        row.add(s.getFirstName());
                        row.add(s.getMiddleName());
                        row.add(s.getStudentEmail());
                        row.add(s.getStudentPhone());
                        row.add(s.getParentEmail());
                        row.add(s.getParentPhone());
                        for (Assignment a : assignments) {
                            ScoreEntry se = s.getScore(a.getId());
                            if (se == null || se.isExcluded()) {
                                row.add("EX");
                            } else {
                                row.add(formatNum(se.getRawEarned()));
                            }
                        }
                        row.add(overallStr);
                        break;
                }

                writer.write(joinCsvLine(row));
                writer.newLine();
            }
        }
    }

    /**
     * Parses a combined full-name string into {firstName, middleName, lastName}, supporting
     * both "Last, First [Middle]" (comma-separated) and "First [Middle] Last" formats.
     *
     * @param rawFullName the raw combined name cell from a CSV row.
     * @return a 3-element array containing {firstName, middleName, lastName}.
     */
    private String[] parseFullName(String rawFullName) {
        if (rawFullName == null) {
            return new String[]{"", "", ""};
        }
        String trimmed = rawFullName.trim();
        if (trimmed.isEmpty()) {
            return new String[]{"", "", ""};
        }

        // Handle "Last, First" or "Last, First Middle" by splitting on the comma first.
        if (trimmed.contains(",")) {
            String[] commaParts = trimmed.split(",", 2);
            String last = stripStrayCommas(commaParts[0]);
            String remainder = commaParts.length > 1 ? stripStrayCommas(commaParts[1]) : "";
            if (remainder.isEmpty()) {
                return new String[]{last, "", last};
            }
            String[] givenParts = remainder.split("\\s+");
            if (givenParts.length == 1) {
                return new String[]{stripStrayCommas(givenParts[0]), "", last};
            }
            String first = stripStrayCommas(givenParts[0]);
            String middle = stripStrayCommas(String.join(" ", Arrays.copyOfRange(givenParts, 1, givenParts.length)));
            return new String[]{first, middle, last};
        }

        String[] parts = trimmed.split("\\s+");
        if (parts.length == 1) {
            String single = stripStrayCommas(parts[0]);
            return new String[]{single, "", single};
        }
        if (parts.length == 2) {
            return new String[]{stripStrayCommas(parts[0]), "", stripStrayCommas(parts[1])};
        }
        String first = stripStrayCommas(parts[0]);
        String middle = stripStrayCommas(parts[1]);
        String last = stripStrayCommas(parts[parts.length - 1]);
        return new String[]{first, middle, last};
    }

    /**
     * Removes stray commas and extra whitespace from a parsed name token.
     *
     * @param token raw name string.
     * @return cleaned name string without stray commas.
     */
    private String stripStrayCommas(String token) {
        if (token == null) {
            return "";
        }
        return token.replace(",", " ").replaceAll("\\s+", " ").trim();
    }

    /**
     * Merges non-blank name and contact values from an imported CSV row into an existing
     * Student record without overwriting existing values with blank cells.
     *
     * @param existing     the Student record already in the gradebook.
     * @param firstVal     imported first name (may be empty).
     * @param middleVal    imported middle name (may be empty).
     * @param lastVal      imported last name (may be empty).
     * @param stuEmailVal  imported student email (may be empty).
     * @param stuPhoneVal  imported student phone (may be empty).
     * @param parEmailVal  imported parent email (may be empty).
     * @param parPhoneVal  imported parent phone (may be empty).
     */
    private void mergeStudentDetails(Student existing, String firstVal, String middleVal, String lastVal,
                                     String stuEmailVal, String stuPhoneVal, String parEmailVal, String parPhoneVal) {
        // Only overwrite a field when the incoming CSV cell has real content so blank LMS cells do not erase data.
        if (firstVal != null && !firstVal.isEmpty() && !firstVal.equalsIgnoreCase("Student")) {
            existing.setFirstName(firstVal);
        }
        // Only update middleName when non-blank so an export without middle names does not erase it.
        if (middleVal != null && !middleVal.isEmpty()) {
            existing.setMiddleName(middleVal);
        }
        // Ignore the synthetic "Unknown" fallback so missing last names in partial CSVs do not clobber real names.
        if (lastVal != null && !lastVal.isEmpty() && !lastVal.equalsIgnoreCase("Unknown")) {
            existing.setLastName(lastVal);
        }
        // Merge contact fields selectively so manually entered phone numbers or parent emails stay intact.
        if (stuEmailVal != null && !stuEmailVal.isEmpty()) {
            existing.setStudentEmail(stuEmailVal);
        }
        if (stuPhoneVal != null && !stuPhoneVal.isEmpty()) {
            existing.setStudentPhone(stuPhoneVal);
        }
        if (parEmailVal != null && !parEmailVal.isEmpty()) {
            existing.setParentEmail(parEmailVal);
        }
        if (parPhoneVal != null && !parPhoneVal.isEmpty()) {
            existing.setParentPhone(parPhoneVal);
        }
    }

    /**
     * Parses a score cell ("EX", "EXC", blank, or numeric mark) and updates a student's
     * ScoreEntry for the specified assignment.
     *
     * @param student    the target Student.
     * @param assignId   the target Assignment ID.
     * @param cell       trimmed text from the CSV score column.
     */
    private void applyScoreCellToStudent(Student student, String assignId, String cell) {
        ScoreEntry scoreEntry = student.getOrCreateScore(assignId);
        // Blank cells and EX/EXC codes map to excluded rather than zero so averages stay accurate.
        if (cell.isEmpty() || cell.equalsIgnoreCase("EX") || cell.equalsIgnoreCase("EXC")) {
            scoreEntry.setExcluded(true);
        } else {
            try {
                // Strip a trailing '%' in case a score column contains percentages instead of raw points.
                double val = Double.parseDouble(cell.replace("%", "").trim());
                scoreEntry.setExcluded(false);
                // Clamp negative numbers to 0.0 so invalid negative CSV values cannot corrupt grade math.
                scoreEntry.setRawEarned(Math.max(0.0, val));
            } catch (NumberFormatException ignored) {
                // Leave existing score unchanged if a cell contains non-numeric text.
            }
        }
    }

    /**
     * Finds the column index holding assignment scores for a single-assignment CSV import,
     * matching the target assignment's title first or falling back to a score column.
     *
     * @param headers      CSV header row.
     * @param targetTitle  title of the target assignment.
     * @param excludedCols known identity/contact column indices to skip.
     * @return matching column index, or -1 if none found.
     */
    private int findAssignmentScoreColumn(List<String> headers, String targetTitle, int... excludedCols) {
        String normalizedTarget = targetTitle.trim().toLowerCase();
        // Pass 1: look for a column whose cleaned title matches the selected target assignment.
        for (int i = 0; i < headers.size(); i++) {
            if (isIndexInArray(i, excludedCols)) {
                continue;
            }
            String cleaned = headers.get(i).trim()
                    .replaceAll("(?i)\\s*points grade$", "")
                    .replaceAll("\\s*\\([^)]*\\)$", "")
                    .trim()
                    .toLowerCase();
            if (!cleaned.isEmpty() && cleaned.equals(normalizedTarget)) {
                return i;
            }
        }

        // Pass 2: fallback for single-assignment CSVs whose header is generic (such as "Score" or "Grade").
        for (int i = 0; i < headers.size(); i++) {
            if (isIndexInArray(i, excludedCols)) {
                continue;
            }
            String lower = headers.get(i).trim().toLowerCase();
            // Skip known metadata and summary headers so we do not treat a total/grade column as the score.
            if (lower.isEmpty() || lower.equals("username") || lower.equals("end-of-line indicator")
                    || lower.equals("end of line indicator") || lower.equals("#")
                    || lower.equals("overall grade") || lower.equals("overall points")
                    || lower.equals("weighted grade") || lower.equals("final grade (%)")) {
                continue;
            }
            return i;
        }
        return -1;
    }

    /**
     * Checks whether a column index appears in a list of excluded column indices.
     *
     * @param index        column index to check.
     * @param excludedCols array of excluded indices.
     * @return true if excluded, false otherwise.
     */
    private boolean isIndexInArray(int index, int... excludedCols) {
        // Linear scan is fast here because a CSV header row typically has fewer than a few dozen columns.
        for (int idx : excludedCols) {
            if (idx == index) {
                return true;
            }
        }
        return false;
    }

    /**
     * Builds a default lowercase username from the student's first and last name for
     * Brightspace CSV exports.
     *
     * @param s the Student record.
     * @return formatted username string.
     */
    private String buildUsername(Student s) {
        // Normalize to lowercase and strip internal spaces so usernames match typical LMS login formats.
        return (s.getFirstName() + "." + s.getLastName()).toLowerCase().replaceAll("\\s+", "");
    }

    /**
     * Returns the student's stored email address if set, or a fallback school address
     * for Google Classroom exports.
     *
     * @param s the Student record.
     * @return student email address.
     */
    private String resolveStudentEmail(Student s) {
        // Prefer the student's real stored email when available; synthesize one only as a placeholder.
        if (s.getStudentEmail() != null && !s.getStudentEmail().isEmpty()) {
            return s.getStudentEmail();
        }
        return (s.getFirstName() + "." + s.getLastName() + "@school.edu").toLowerCase().replaceAll("\\s+", "");
    }

    /**
     * Locates the first CSV header column matching any candidate header name
     * (case-insensitive).
     *
     * @param headers    the header row from the CSV file.
     * @param candidates candidate column names in lowercase.
     * @return the matching column index, or -1 if no candidate matches.
     */
    private int findColumnIndex(List<String> headers, String... candidates) {
        for (int i = 0; i < headers.size(); i++) {
            String h = headers.get(i).trim().toLowerCase();
            for (String cand : candidates) {
                if (h.equals(cand)) {
                    return i;
                }
            }
        }
        return -1;
    }

    /**
     * Strips a leading '#' character often used in Brightspace ID fields.
     *
     * @param raw the raw cell value from the CSV file.
     * @return the cleaned identifier string without a leading '#'.
     */
    private String cleanBrightspaceHash(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        // Brightspace OrgDefinedID exports often prefix IDs with '#'; removing it keeps IDs consistent.
        if (trimmed.startsWith("#")) {
            return trimmed.substring(1).trim();
        }
        return trimmed;
    }

    /**
     * Checks whether every cell in a CSV row is null or whitespace-only.
     *
     * @param row the list of cell values for a CSV row.
     * @return true if the row is blank, false otherwise.
     */
    private boolean isRowBlank(List<String> row) {
        for (String cell : row) {
            if (cell != null && !cell.trim().isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /**
     * Formats whole-valued doubles without decimal noise while keeping two decimals on
     * fractional scores or weights.
     *
     * @param value the numeric value to format.
     * @return a compact formatted numeric string.
     */
    private String formatNum(double value) {
        // Using 1e-9 tolerance avoids floating-point rounding artifacts like 20.000000000000004.
        if (Math.abs(value - Math.rint(value)) < 1e-9) {
            return Long.toString(Math.round(value));
        }
        return String.format("%.2f", value);
    }

    /**
     * Joins a list of field values into a properly quoted CSV record line.
     *
     * @param fields the ordered list of field values for one row.
     * @return a single CSV-formatted line.
     */
    private String joinCsvLine(List<String> fields) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < fields.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            String f = fields.get(i) == null ? "" : fields.get(i);
            // Quote fields containing commas, quotes, or line breaks so CSV structure stays intact.
            boolean needsQuotes = f.contains(",") || f.contains("\"") || f.contains("\n") || f.contains("\r");
            if (needsQuotes) {
                // RFC 4180 CSV escaping doubles any internal double-quote character inside a quoted field.
                sb.append('"').append(f.replace("\"", "\"\"")).append('"');
            } else {
                sb.append(f);
            }
        }
        return sb.toString();
    }

    /**
     * Parses a CSV file into rows and fields while respecting quoted values and escaped
     * double quotes.
     *
     * @param file the CSV file to read.
     * @return a list of rows, each containing a list of parsed field strings.
     * @throws IOException if reading the CSV file fails.
     */
    private List<List<String>> parseCsvRows(File file) throws IOException {
        List<List<String>> result = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                List<String> row = new ArrayList<>();
                // StringBuilder builds each field character-by-character without creating extra temporary strings.
                StringBuilder current = new StringBuilder();
                // Track inQuotes so commas inside quoted fields (like "Chen, Maya") do not split the cell.
                boolean inQuotes = false;

                for (int i = 0; i < line.length(); i++) {
                    char c = line.charAt(i);
                    if (inQuotes) {
                        if (c == '"') {
                            // Two consecutive quotes inside quotes represent a literal quote character.
                            if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                                current.append('"');
                                // Skip the second quote of the escaped pair so it is not processed again.
                                i++;
                            } else {
                                inQuotes = false;
                            }
                        } else {
                            current.append(c);
                        }
                    } else {
                        if (c == '"') {
                            inQuotes = true;
                        } else if (c == ',') {
                            row.add(current.toString());
                            current.setLength(0);
                        } else {
                            current.append(c);
                        }
                    }
                }
                // Flush the final field after the loop because CSV lines rarely end with a trailing comma.
                row.add(current.toString());
                result.add(row);
            }
        }
        return result;
    }
}