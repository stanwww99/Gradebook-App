package gradebook_app;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Date: December 27, 2026
 * 
 * Description: Core domain and data-management class for the ICS4U gradebook,
 * managing categories, assignments, students (with DOB and ContactPerson lists),
 * class stats, assignment sorting, duplicate-ID merging, and CSV import/export
 * for PowerSchool, Brightspace, and Google Classroom.
 *
 * CSV Import & Export Formats:
 * - Brightspace: Uses OrgDefinedID (stripping leading '#' on import) and a generated
 *   first.last Username; assignment columns use "<Title> Points Grade"; excluded or
 *   missing marks export as blank (""); summary columns like Weighted Grade are skipped
 *   on import; exported rows end with "End-of-Line Indicator" set to "#".
 *   Example row:
 *   OrgDefinedID,Username,Last Name,First Name,Date of Birth,Student Email,Student Phone,Contacts,Java OOP Quiz 1 Points Grade,Weighted Grade,End-of-Line Indicator
 *   104821,maya.chen,Chen,Maya,2009-04-12,maya.chen@school.edu,416-555-0141,"Parent: Wei Chen <wei.chen@example.com> | 416-555-0142 ; Emergency: Mei-Ling Chen <meiling.chen@example.com> | 416-555-0199",18,92.50,#
 *
 * - Google Classroom: Uses Last Name, First Name, and Email Address (falling back to a
 *   generated first.last@school.edu address when blank and matching by email when ID is
 *   missing); assignment columns use "<Title>"; excluded/missing marks export as blank;
 *   ends with "Overall Grade (%)".
 *   Example row:
 *   Last Name,First Name,Email Address,Date of Birth,Student Phone,Contacts,Java OOP Quiz 1,Overall Grade (%)
 *   Chen,Maya,maya.chen@school.edu,2009-04-12,416-555-0141,"Parent: Wei Chen <wei.chen@example.com> | 416-555-0142 ; Emergency: Mei-Ling Chen <meiling.chen@example.com> | 416-555-0199",18,92.50
 *
 * - PowerSchool: Uses Student ID, Last Name, First Name, and Middle Name; assignment
 *   headers include "<Title> (<pts> pts, w=<weight>)"; excluded or missing marks export
 *   as "EX" (and import back as excluded); ends with "Final Grade (%)".
 *   Example row:
 *   Student ID,Last Name,First Name,Middle Name,Date of Birth,Student Email,Student Phone,Contacts,Java OOP Quiz 1 (20 pts, w=1),Final Grade (%)
 *   104821,Chen,Maya,Lin,2009-04-12,maya.chen@school.edu,416-555-0141,"Parent: Wei Chen <wei.chen@example.com> | 416-555-0142 ; Emergency: Mei-Ling Chen <meiling.chen@example.com> | 416-555-0199",18,92.50
 *   
 * @author Stanley Weng
 */
public class GradebookModel {

    /**
     * Standard display label for PowerSchool CSV import/export.
     */
    public static final String FORMAT_POWERSCHOOL = "PowerSchool";

    /**
     * Standard display label for Brightspace CSV import/export.
     */
    public static final String FORMAT_BRIGHTSPACE = "Brightspace";

    /**
     * Standard display label for Google Classroom CSV import/export.
     */
    public static final String FORMAT_GOOGLE_CLASSROOM = "Google Classroom";

    /**
     * Sort state constant indicating no active assignment sort order.
     */
    public static final String SORT_NONE = "NONE";

    /**
     * Sort state constant indicating highest-to-lowest percentage sorting.
     */
    public static final String SORT_DESCENDING = "DESCENDING";

    /**
     * Sort state constant indicating lowest-to-highest percentage sorting.
     */
    public static final String SORT_ASCENDING = "ASCENDING";

    /**
     * Ordered list of grading categories in the gradebook (kept in ArrayList insertion order
     * so table columns stay predictable while editing).
     */
    private final List<Category> categories = new ArrayList<>();

    /**
     * Ordered list of assignments in the gradebook (kept in ArrayList insertion order
     * so assignment columns stay predictable while editing).
     */
    private final List<Assignment> assignments = new ArrayList<>();

    /**
     * Ordered list of students in the gradebook (kept in ArrayList insertion order
     * except when explicitly sorted by an assignment column).
     */
    private final List<Student> students = new ArrayList<>();

    /**
     * Current sort direction applied when sorting student rows by an assignment's percentage.
     */
    private String assignmentSortOrder = SORT_NONE;

    /**
     * ID of the assignment currently driving row sorting, or {@code null} when unsorted.
     */
    private String sortedAssignmentId = null;

    /**
     * Returns all supported CSV export format labels in display order.
     *
     * @return list of supported export format strings.
     */
    public static List<String> getExportFormatValues() {
        return Arrays.asList(FORMAT_POWERSCHOOL, FORMAT_BRIGHTSPACE, FORMAT_GOOGLE_CLASSROOM);
    }

    /**
     * Normalizes a format string (such as "BRIGHTSPACE", "Google Classroom", or "powerschool")
     * into one of the standard format constants, defaulting to {@link #FORMAT_POWERSCHOOL}.
     *
     * @param raw raw format label.
     * @return canonical export format constant.
     */
    public static String normalizeExportFormat(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return FORMAT_POWERSCHOOL;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT).replaceAll("[\\s-]+", "_");
        if (normalized.equals("BRIGHTSPACE")) {
            return FORMAT_BRIGHTSPACE;
        }
        if (normalized.equals("GOOGLE_CLASSROOM") || normalized.equals("GOOGLECLASSROOM") || normalized.equals("CLASSROOM")) {
            return FORMAT_GOOGLE_CLASSROOM;
        }
        return FORMAT_POWERSCHOOL;
    }

    /**
     * Populates the gradebook with sample ICS4U categories, assignments, students,
     * contacts, and scores—including a zero mark and an excluded mark—so the UI is
     * immediately usable for testing and demos without manual setup.
     */
    public void loadSampleData() {
        clearAll();
        categories.add(new Category("Knowledge & Understanding", 25.0));
        categories.add(new Category("Thinking & Inquiry", 25.0));
        categories.add(new Category("Application", 30.0));
        categories.add(new Category("Communication", 20.0));

        Assignment a1 = new Assignment("Java OOP Quiz 1", "Knowledge & Understanding", 20.0, 1.0);
        Assignment a2 = new Assignment("Recursion & Sorting Lab", "Thinking & Inquiry", 30.0, 1.5);
        Assignment a3 = new Assignment("Gradebook Data Model Project", "Application", 40.0, 2.0);
        Assignment a4 = new Assignment("Code Walkthrough & Javadoc", "Communication", 15.0, 1.0);
        assignments.addAll(Arrays.asList(a1, a2, a3, a4));

        Student s1 = new Student("Maya", "Lin", "Chen", "104821",
                LocalDate.of(2009, 4, 12), "maya.chen@school.edu", "416-555-0141",
                Arrays.asList(
                        new ContactPerson("Wei Chen", ContactPerson.ROLE_PARENT, "wei.chen@example.com", "416-555-0142"),
                        new ContactPerson("Mei-Ling Chen", ContactPerson.ROLE_EMERGENCY, "meiling.chen@example.com", "416-555-0199")
                ));
        s1.getOrCreateScore(a1.getId()).setRawEarned(18.0);
        s1.getOrCreateScore(a2.getId()).setRawEarned(27.0);
        s1.getOrCreateScore(a3.getId()).setRawEarned(37.0);
        s1.getOrCreateScore(a4.getId()).setRawEarned(14.0);

        Student s2 = new Student("Liam", "James", "Patel", "104822",
                LocalDate.of(2008, 11, 3), "liam.patel@school.edu", "416-555-0151",
                Collections.singletonList(new ContactPerson("Anita Patel", ContactPerson.ROLE_PARENT, "anita.patel@example.com", "416-555-0152")));
        s2.getOrCreateScore(a1.getId()).setRawEarned(15.0);
        s2.getOrCreateScore(a2.getId()).setRawEarned(24.0);
        s2.getOrCreateScore(a3.getId()).setRawEarned(32.0);
        s2.getOrCreateScore(a4.getId()).setRawEarned(12.0);

        Student s3 = new Student("Noah", "", "Kim", "104823",
                LocalDate.of(2009, 1, 25), "noah.kim@school.edu", "416-555-0161",
                Arrays.asList(
                        new ContactPerson("Min Kim", ContactPerson.ROLE_PARENT, "min.kim@example.com", "416-555-0162"),
                        new ContactPerson("Joon Kim", ContactPerson.ROLE_GUARDIAN, "", "416-555-0169")
                ));
        s3.getOrCreateScore(a1.getId()).setRawEarned(19.0);
        s3.getOrCreateScore(a2.getId()).setRawEarned(28.5);
        s3.getOrCreateScore(a3.getId()).setRawEarned(39.0);
        s3.getOrCreateScore(a4.getId()).setRawEarned(14.5);

        Student s4 = new Student("Sophia", "Marie", "Garcia", "104824",
                LocalDate.of(2009, 8, 19), "sophia.garcia@school.edu", "416-555-0171",
                Collections.singletonList(new ContactPerson("Carlos Garcia", ContactPerson.ROLE_PARENT, "carlos.garcia@example.com", "416-555-0172")));
        // Keep rawEarned at 0.0 with excluded=false so a real zero mark is visibly counted in averages.
        s4.getOrCreateScore(a1.getId()).setRawEarned(0.0);
        s4.getOrCreateScore(a2.getId()).setRawEarned(21.0);
        s4.getOrCreateScore(a3.getId()).setRawEarned(30.0);
        s4.getOrCreateScore(a4.getId()).setRawEarned(11.0);

        Student s5 = new Student("Ethan", "Ray", "Nguyen", "104825",
                LocalDate.of(2008, 12, 28), "ethan.nguyen@school.edu", "416-555-0181",
                Collections.singletonList(new ContactPerson("Lan Nguyen", ContactPerson.ROLE_PARENT, "lan.nguyen@example.com", "416-555-0182")));
        s5.getOrCreateScore(a1.getId()).setRawEarned(17.0);
        // Mark this lab as excluded so the UI shows how excused/omitted work stays out of totals.
        s5.getOrCreateScore(a2.getId()).setExcluded(true);
        s5.getOrCreateScore(a3.getId()).setRawEarned(35.0);
        s5.getOrCreateScore(a4.getId()).setRawEarned(13.0);

        students.addAll(Arrays.asList(s1, s2, s3, s4, s5));
    }

    /**
     * Removes all categories, assignments, and students and resets any active assignment sort.
     */
    public void clearAll() {
        categories.clear();
        assignments.clear();
        students.clear();
        // Reset sort tracking so the UI doesn't show a sort arrow on a column that no longer exists.
        assignmentSortOrder = SORT_NONE;
        sortedAssignmentId = null;
    }

    /**
     * Returns the list of grading categories in the gradebook.
     *
     * @return list of categories.
     */
    public List<Category> getCategories() {
        return categories;
    }

    /**
     * Returns the list of assignments in the gradebook.
     *
     * @return list of assignments.
     */
    public List<Assignment> getAssignments() {
        return assignments;
    }

    /**
     * Returns the list of students in the gradebook.
     *
     * @return list of students.
     */
    public List<Student> getStudents() {
        return students;
    }

    /**
     * Updates an existing category's weight if its name already exists (case-insensitive),
     * or adds a new category otherwise.
     *
     * @param name             category name.
     * @param weightPercentage category weight percentage.
     */
    public void addOrUpdateCategory(String name, double weightPercentage) {
        Optional<Category> existing = findCategoryByName(name);
        // Updating in place avoids duplicate category names when a user re-submits an existing category.
        if (existing.isPresent()) {
            existing.get().setWeightPercentage(weightPercentage);
        } else {
            categories.add(new Category(name, weightPercentage));
        }
    }

    /**
     * Deletes a category matching the given name ignoring case.
     *
     * @param categoryName name of the category to remove.
     * @return true if a matching category was removed.
     */
    public boolean deleteCategory(String categoryName) {
        return categories.removeIf(c -> c.getName().equalsIgnoreCase(categoryName));
    }

    /**
     * Finds a category by name ignoring case and leading/trailing spaces.
     *
     * @param name category name to look up.
     * @return an Optional containing the matching category, or empty if not found.
     */
    public Optional<Category> findCategoryByName(String name) {
        if (name == null) {
            return Optional.empty();
        }
        return categories.stream().filter(c -> c.getName().equalsIgnoreCase(name.trim())).findFirst();
    }

    /**
     * Creates a new assignment, automatically registering a 0.0% category if needed
     * and initializing a default score entry for every existing student.
     *
     * @param title            assignment title.
     * @param categoryName     category name for the assignment.
     * @param rawTotal         maximum raw marks possible.
     * @param weightMultiplier weight multiplier for the assignment.
     * @return the newly created Assignment.
     */
    public Assignment addAssignment(String title, String categoryName, double rawTotal, double weightMultiplier) {
        // Auto-create the category at 0.0% weight so the user isn't blocked if they type a new category name.
        if (findCategoryByName(categoryName).isEmpty()) {
            addOrUpdateCategory(categoryName, 0.0);
        }
        Assignment created = new Assignment(title, categoryName, rawTotal, weightMultiplier);
        assignments.add(created);
        // Pre-create a ScoreEntry for every student so table cells can be edited right away without null checks.
        for (Student s : students) {
            s.getOrCreateScore(created.getId());
        }
        return created;
    }

    /**
     * Deletes an assignment by ID, cleans up each student's score map, and clears
     * assignment sort state if that assignment was currently being sorted.
     *
     * @param assignmentId unique ID of the assignment to delete.
     * @return true if the assignment existed and was removed.
     */
    public boolean deleteAssignment(String assignmentId) {
        boolean removed = assignments.removeIf(a -> a.getId().equals(assignmentId));
        if (removed) {
            for (Student s : students) {
                s.removeScore(assignmentId);
            }
            // Clear the active sort target if the user deleted the column currently driving the table sort.
            if (assignmentId.equals(sortedAssignmentId)) {
                sortedAssignmentId = null;
                assignmentSortOrder = SORT_NONE;
            }
        }
        return removed;
    }

    /**
     * Adds a student with required name and ID fields and empty optional profile details.
     *
     * @param firstName  student's first name.
     * @param middleName student's middle name.
     * @param lastName   student's last name.
     * @param studentId  unique student ID.
     * @return true if added, false if another student already uses that ID.
     */
    public boolean addStudent(String firstName, String middleName, String lastName, String studentId) {
        return addStudent(firstName, middleName, lastName, studentId, null, "", "", Collections.emptyList());
    }

    /**
     * Adds a new student with full profile details and initial contacts if no duplicate ID exists.
     *
     * @param firstName       student's first name.
     * @param middleName      student's middle name.
     * @param lastName        student's last name.
     * @param studentId       unique student ID.
     * @param dateOfBirth     optional student birth date.
     * @param studentEmail    optional student email.
     * @param studentPhone    optional student phone.
     * @param initialContacts optional list of parent, guardian, or emergency contacts.
     * @return true if added, false if a student with that ID already exists.
     */
    public boolean addStudent(String firstName, String middleName, String lastName, String studentId,
                              LocalDate dateOfBirth, String studentEmail, String studentPhone,
                              List<ContactPerson> initialContacts) {
        String cleanId = studentId == null ? "" : studentId.trim();
        // Reject duplicate IDs here so the UI can show a clear "duplicate student ID" warning.
        if (findStudentById(cleanId).isPresent()) {
            return false;
        }
        Student student = new Student(firstName, middleName, lastName, cleanId, dateOfBirth, studentEmail, studentPhone, initialContacts);
        for (Assignment a : assignments) {
            student.getOrCreateScore(a.getId());
        }
        students.add(student);
        return true;
    }

    /**
     * Adds a new student or merges details and contacts into an existing student
     * sharing the same trimmed student ID.
     *
     * @param firstName       student's first name.
     * @param middleName      student's middle name.
     * @param lastName        student's last name.
     * @param studentId       student ID used to match an existing student.
     * @param dateOfBirth     optional birth date.
     * @param studentEmail    optional student email.
     * @param studentPhone    optional student phone.
     * @param contactsToMerge contacts to merge into the student's contact list.
     * @return true if a new student was added, false if merged into an existing student.
     */
    public boolean addOrMergeStudent(String firstName, String middleName, String lastName, String studentId,
                                     LocalDate dateOfBirth, String studentEmail, String studentPhone,
                                     List<ContactPerson> contactsToMerge) {
        String cleanId = studentId == null ? "" : studentId.trim();
        Optional<Student> existing = findStudentById(cleanId);
        // Merge rather than block when an ID already exists so re-imported rosters enrich records safely.
        if (existing.isPresent()) {
            mergeStudentDetails(existing.get(), firstName, middleName, lastName,
                    dateOfBirth, studentEmail, studentPhone, contactsToMerge);
            return false;
        }
        return addStudent(firstName, middleName, lastName, cleanId,
                dateOfBirth, studentEmail, studentPhone, contactsToMerge);
    }

    /**
     * Updates a student's name and ID while preserving their existing DOB, email, and phone.
     *
     * @param student       student record to update.
     * @param newFirstName  updated first name.
     * @param newMiddleName updated middle name.
     * @param newLastName   updated last name.
     * @param newStudentId  updated student ID.
     * @return true if updated, false if student is null or the new ID collides with another student.
     */
    public boolean updateStudent(Student student, String newFirstName, String newMiddleName, String newLastName, String newStudentId) {
        if (student == null) {
            return false;
        }
        return updateStudent(student, newFirstName, newMiddleName, newLastName, newStudentId,
                student.getDateOfBirth(), student.getStudentEmail(), student.getStudentPhone());
    }

    /**
     * Updates a student's profile fields after checking that the new ID does not collide
     * with a different student.
     *
     * @param student         student record to update.
     * @param newFirstName    updated first name.
     * @param newMiddleName   updated middle name.
     * @param newLastName     updated last name.
     * @param newStudentId    updated student ID.
     * @param newDateOfBirth  updated birth date.
     * @param newStudentEmail updated student email.
     * @param newStudentPhone updated student phone.
     * @return true if updated, false if student is null or another student already uses newStudentId.
     */
    public boolean updateStudent(Student student, String newFirstName, String newMiddleName, String newLastName,
                                 String newStudentId, LocalDate newDateOfBirth, String newStudentEmail, String newStudentPhone) {
        if (student == null) {
            return false;
        }
        String trimmedId = newStudentId == null ? "" : newStudentId.trim();
        Optional<Student> existing = findStudentById(trimmedId);
        // Allow saving edits with the student's own unchanged ID, but block stealing another student's ID.
        if (existing.isPresent() && existing.get() != student) {
            return false;
        }
        student.setFirstName(newFirstName);
        student.setMiddleName(newMiddleName);
        student.setLastName(newLastName);
        student.setStudentId(trimmedId);
        student.setDateOfBirth(newDateOfBirth);
        student.setStudentEmail(newStudentEmail);
        student.setStudentPhone(newStudentPhone);
        return true;
    }

    /**
     * Deletes a student matching the given ID (case-insensitive).
     *
     * @param studentId ID of the student to delete.
     * @return true if a student was removed.
     */
    public boolean deleteStudent(String studentId) {
        if (studentId == null) {
            return false;
        }
        return students.removeIf(s -> s.getStudentId().equalsIgnoreCase(studentId.trim()));
    }

    /**
     * Finds a student by ID ignoring case and surrounding spaces.
     *
     * @param studentId student ID to search for.
     * @return an Optional containing the matching student, or empty if not found.
     */
    public Optional<Student> findStudentById(String studentId) {
        if (studentId == null) {
            return Optional.empty();
        }
        return students.stream().filter(s -> s.getStudentId().equalsIgnoreCase(studentId.trim())).findFirst();
    }

    /**
     * Finds a student by email address ignoring case (used as a fallback when a CSV row has no ID).
     *
     * @param email email address to match.
     * @return an Optional containing the matching student, or empty if not found.
     */
    private Optional<Student> findStudentByEmail(String email) {
        if (email == null || email.trim().isEmpty()) {
            return Optional.empty();
        }
        String target = email.trim().toLowerCase();
        return students.stream().filter(s -> s.getStudentEmail() != null && s.getStudentEmail().trim().equalsIgnoreCase(target)).findFirst();
    }

    /**
     * Finds an assignment by title ignoring case and surrounding spaces.
     *
     * @param title assignment title to search for.
     * @return an Optional containing the matching assignment, or empty if not found.
     */
    public Optional<Assignment> findAssignmentByTitle(String title) {
        if (title == null) {
            return Optional.empty();
        }
        return assignments.stream().filter(a -> a.getTitle().equalsIgnoreCase(title.trim())).findFirst();
    }

    /**
     * Toggles sorting of the students list by the given assignment's percentage score
     * (first click sorts highest-to-lowest; clicking the same column again flips to lowest-to-highest).
     *
     * @param assignmentId ID of the assignment column to sort by.
     * @return the new sort constant ({@link #SORT_DESCENDING}, {@link #SORT_ASCENDING}, or {@link #SORT_NONE}).
     */
    public String toggleSortByAssignment(String assignmentId) {
        Optional<Assignment> targetOpt = assignments.stream().filter(a -> a.getId().equals(assignmentId)).findFirst();
        if (targetOpt.isEmpty()) {
            return SORT_NONE;
        }
        Assignment target = targetOpt.get();
        // Default to DESCENDING on a new column so teachers see top scores first; flip on repeated clicks.
        if (!assignmentId.equals(sortedAssignmentId)) {
            sortedAssignmentId = assignmentId;
            assignmentSortOrder = SORT_DESCENDING;
        } else if (SORT_DESCENDING.equals(assignmentSortOrder)) {
            assignmentSortOrder = SORT_ASCENDING;
        } else {
            assignmentSortOrder = SORT_DESCENDING;
        }
        Comparator<Student> comparator = (s1, s2) -> {
            ScoreEntry e1 = s1.getScore(target.getId());
            ScoreEntry e2 = s2.getScore(target.getId());
            boolean ex1 = (e1 == null || e1.isExcluded());
            boolean ex2 = (e2 == null || e2.isExcluded());
            // Keep excluded/missing marks at the bottom regardless of sort direction so they don't distort rankings.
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
            return SORT_DESCENDING.equals(assignmentSortOrder) ? -cmp : cmp;
        };
        students.sort(comparator);
        return assignmentSortOrder;
    }

    /**
     * Returns the current sort direction constant for assignment sorting.
     *
     * @return the active sort constant ({@link #SORT_NONE}, {@link #SORT_DESCENDING}, or {@link #SORT_ASCENDING}).
     */
    public String getAssignmentSortOrder() {
        return assignmentSortOrder;
    }

    /**
     * Returns the ID of the assignment currently used for sorting, or null if none.
     *
     * @return sorted assignment ID or null.
     */
    public String getSortedAssignmentId() {
        return sortedAssignmentId;
    }

    /**
     * Computes the arithmetic mean of overall percentages across students who have at least
     * one graded mark.
     *
     * @return class mean percentage, or null if no student has a mark yet.
     */
    public Double getClassMeanPercentage() {
        double sum = 0.0;
        int count = 0;
        for (Student s : students) {
            Double overall = s.getOverallPercentage(categories, assignments);
            // Return null instead of 0.0 when no marks exist so the UI can show "N/A" or "—".
            if (overall != null) {
                sum += overall;
                count++;
            }
        }
        return count == 0 ? null : sum / count;
    }

    /**
     * Computes the median of overall percentages across students who have a mark,
     * averaging the two middle values when there is an even number of scored students.
     *
     * @return class median percentage, or null if no student has a mark yet.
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
        // Sort a separate marks list so calculating the median doesn't shuffle the student table rows.
        Collections.sort(marks);
        int mid = marks.size() / 2;
        return marks.size() % 2 == 1 ? marks.get(mid) : (marks.get(mid - 1) + marks.get(mid)) / 2.0;
    }

    /**
     * Imports students, profile fields, contacts, and assignment scores from a CSV file,
     * either clearing existing data first or merging matching students by ID/email.
     *
     * @param file             CSV file to read.
     * @param overrideExisting true to wipe current data before importing; false to merge.
     * @return a summary message describing how many rows and merges occurred.
     * @throws IOException if the file cannot be read or is empty.
     */
    public String importCsv(File file, boolean overrideExisting) throws IOException {
        List<List<String>> rows = parseCsvRows(file);
        if (rows.isEmpty()) {
            throw new IOException("The selected CSV file is empty.");
        }
        // Honour the UI's "Overwrite existing gradebook" toggle explicitly so users never lose data by accident.
        if (overrideExisting) {
            clearAll();
        }
        // Provide a fallback 100% category so imported assignments still have a valid category to belong to.
        if (categories.isEmpty()) {
            categories.add(new Category("General", 100.0));
        }

        List<String> headers = rows.get(0);
        Map<Integer, String> assignmentColumnMap = new LinkedHashMap<>();
        // Recognize headers from PowerSchool, Brightspace, Google Classroom, and general spreadsheets.
        int idCol = findColumnIndex(headers, "student id", "studentid", "id", "orgdefinedid", "org defined id");
        int lastNameCol = findColumnIndex(headers, "last name", "lastname", "surname");
        int firstNameCol = findColumnIndex(headers, "first name", "firstname", "given name");
        int middleNameCol = findColumnIndex(headers, "middle name", "middlename");
        int fullNameCol = findColumnIndex(headers, "student name", "student", "name");
        int dobCol = findColumnIndex(headers, "date of birth", "dob", "birth date", "birthdate");
        int studentEmailCol = findColumnIndex(headers, "student email", "email address", "email");
        int studentPhoneCol = findColumnIndex(headers, "student phone", "phone", "student phone number", "phone number");
        int contactsCol = findColumnIndex(headers, "contacts", "guardians / contacts", "guardians", "emergency contacts");
        int legacyParentEmailCol = findColumnIndex(headers, "parent email", "guardian email", "parent email address");
        int legacyParentPhoneCol = findColumnIndex(headers, "parent phone", "guardian phone", "parent phone number");

        for (int i = 0; i < headers.size(); i++) {
            String h = headers.get(i).trim();
            if (h.isEmpty() || i == idCol || i == lastNameCol || i == firstNameCol || i == middleNameCol
                    || i == fullNameCol || i == dobCol || i == studentEmailCol || i == studentPhoneCol
                    || i == contactsCol || i == legacyParentEmailCol || i == legacyParentPhoneCol) {
                continue;
            }
            String lower = h.toLowerCase();
            // Skip LMS export metadata and calculated summary columns so they are not imported as assignments.
            if (lower.equals("username") || lower.equals("email address") || lower.equals("email")
                    || lower.equals("end-of-line indicator") || lower.equals("end of line indicator")
                    || lower.equals("#") || lower.equals("overall grade") || lower.equals("overall points")
                    || lower.equals("weighted grade") || lower.equals("adjusted final grade numerator")
                    || lower.equals("adjusted final grade denominator") || lower.equals("final grade (%)")) {
                continue;
            }
            // Strip exported suffixes like "Points Grade" or "(20 pts, w=1)" so titles stay clean on re-import.
            String cleanTitle = h.replaceAll("(?i)\\s*points grade$", "").replaceAll("\\s*\\([^)]*\\)$", "").trim();
            if (cleanTitle.isEmpty()) {
                continue;
            }
            Optional<Assignment> existingAssign = findAssignmentByTitle(cleanTitle);
            if (existingAssign.isPresent()) {
                assignmentColumnMap.put(i, existingAssign.get().getId());
            } else {
                assignmentColumnMap.put(i, addAssignment(cleanTitle, categories.get(0).getName(), 100.0, 1.0).getId());
            }
        }

        int processedStudents = 0, mergedStudents = 0;
        for (int r = 1; r < rows.size(); r++) {
            List<String> row = rows.get(r);
            if (isRowBlank(row)) {
                continue;
            }
            String idVal = idCol >= 0 && idCol < row.size() ? cleanBrightspaceHash(row.get(idCol)) : "";
            String lastVal = lastNameCol >= 0 && lastNameCol < row.size() ? stripStrayCommas(row.get(lastNameCol)) : "";
            String firstVal = firstNameCol >= 0 && firstNameCol < row.size() ? stripStrayCommas(row.get(firstNameCol)) : "";
            String middleVal = middleNameCol >= 0 && middleNameCol < row.size() ? stripStrayCommas(row.get(middleNameCol)) : "";
            LocalDate dobVal = dobCol >= 0 && dobCol < row.size() ? parseDateFlexible(row.get(dobCol)) : null;
            String stuEmailVal = studentEmailCol >= 0 && studentEmailCol < row.size() ? row.get(studentEmailCol).trim() : "";
            String stuPhoneVal = studentPhoneCol >= 0 && studentPhoneCol < row.size() ? row.get(studentPhoneCol).trim() : "";

            List<ContactPerson> parsedContacts = new ArrayList<>();
            if (contactsCol >= 0 && contactsCol < row.size()) {
                parsedContacts.addAll(parseContactsField(row.get(contactsCol)));
            }
            String legEmail = legacyParentEmailCol >= 0 && legacyParentEmailCol < row.size() ? row.get(legacyParentEmailCol).trim() : "";
            String legPhone = legacyParentPhoneCol >= 0 && legacyParentPhoneCol < row.size() ? row.get(legacyParentPhoneCol).trim() : "";
            if (!legEmail.isEmpty() || !legPhone.isEmpty()) {
                parsedContacts.add(new ContactPerson("Parent/Guardian", ContactPerson.ROLE_PARENT, legEmail, legPhone));
            }
            // Support single-column full names (e.g., Google Classroom or roster sheets) when first/last aren't split.
            if ((firstVal.isEmpty() || lastVal.isEmpty()) && fullNameCol >= 0 && fullNameCol < row.size()) {
                String[] parsed = parseFullName(row.get(fullNameCol));
                if (firstVal.isEmpty()) firstVal = parsed[0];
                if (middleVal.isEmpty()) middleVal = parsed[1];
                if (lastVal.isEmpty()) lastVal = parsed[2];
            }

            // Match by ID first, and fall back to student email when a spreadsheet omits student IDs.
            Optional<Student> existingStudent = idVal.isEmpty() ? findStudentByEmail(stuEmailVal) : findStudentById(idVal);
            Student targetStudent;
            if (existingStudent.isPresent() && !overrideExisting) {
                targetStudent = existingStudent.get();
                mergeStudentDetails(targetStudent, firstVal, middleVal, lastVal, dobVal, stuEmailVal, stuPhoneVal, parsedContacts);
                mergedStudents++;
            } else {
                if (firstVal.isEmpty()) firstVal = "Student";
                if (lastVal.isEmpty()) lastVal = "Unknown";
                if (idVal.isEmpty()) {
                    idVal = existingStudent.isPresent() ? existingStudent.get().getStudentId() : "ID-" + (1000 + students.size() + processedStudents + 1);
                }
                if (existingStudent.isPresent()) {
                    targetStudent = existingStudent.get();
                    mergeStudentDetails(targetStudent, firstVal, middleVal, lastVal, dobVal, stuEmailVal, stuPhoneVal, parsedContacts);
                } else {
                    targetStudent = new Student(firstVal, middleVal, lastVal, idVal, dobVal, stuEmailVal, stuPhoneVal, parsedContacts);
                    for (Assignment a : assignments) {
                        targetStudent.getOrCreateScore(a.getId());
                    }
                    students.add(targetStudent);
                }
            }
            for (Map.Entry<Integer, String> entry : assignmentColumnMap.entrySet()) {
                if (entry.getKey() < row.size()) {
                    applyScoreCellToStudent(targetStudent, entry.getValue(), row.get(entry.getKey()).trim());
                }
            }
            processedStudents++;
        }
        if (overrideExisting) {
            return "Overrode gradebook with " + processedStudents + " student row(s) from " + file.getName() + ".";
        }
        return "Processed " + processedStudents + " student row(s) (" + mergedStudents + " merged by ID/email) from " + file.getName() + ".";
    }

    /**
     * Exports a CSV file containing student details and scores for a single selected assignment
     * formatted for PowerSchool, Brightspace, or Google Classroom.
     *
     * @param file       destination CSV file.
     * @param format     target LMS/SIS export format label.
     * @param assignment assignment whose marks should be exported.
     * @throws IOException if assignment is null or writing to the file fails.
     */
    public void exportSingleAssignmentCsv(File file, String format, Assignment assignment) throws IOException {
        if (assignment == null) {
            throw new IOException("No assignment selected for single-assignment export.");
        }
        String activeFormat = normalizeExportFormat(format);
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
            List<String> header = new ArrayList<>();
            if (FORMAT_BRIGHTSPACE.equals(activeFormat)) {
                header.addAll(Arrays.asList("OrgDefinedID", "Username", "Last Name", "First Name", "Date of Birth", "Student Email", "Student Phone", "Contacts", assignment.getTitle() + " Points Grade", "End-of-Line Indicator"));
            } else if (FORMAT_GOOGLE_CLASSROOM.equals(activeFormat)) {
                header.addAll(Arrays.asList("Last Name", "First Name", "Email Address", "Date of Birth", "Student Phone", "Contacts", assignment.getTitle()));
            } else {
                header.addAll(Arrays.asList("Student ID", "Last Name", "First Name", "Middle Name", "Date of Birth", "Student Email", "Student Phone", "Contacts",
                        assignment.getTitle() + " (" + formatNum(assignment.getRawTotal()) + " pts, w=" + formatNum(assignment.getWeightMultiplier()) + ")"));
            }
            writer.write(joinCsvLine(header));
            writer.newLine();
            for (Student s : students) {
                List<String> row = new ArrayList<>();
                ScoreEntry se = s.getScore(assignment.getId());
                boolean isExcluded = (se == null || se.isExcluded());
                String dobStr = s.getDateOfBirth() == null ? "" : s.getDateOfBirth().toString();
                String contactsStr = formatContactsForCsv(s.getContacts());
                if (FORMAT_BRIGHTSPACE.equals(activeFormat)) {
                    // Brightspace expects blank cells for ungraded/excluded marks and "#" at the end of each row.
                    row.addAll(Arrays.asList(s.getStudentId(), buildUsername(s), s.getLastName(), s.getFirstName(), dobStr, s.getStudentEmail(), s.getStudentPhone(), contactsStr, isExcluded ? "" : formatNum(se.getRawEarned()), "#"));
                } else if (FORMAT_GOOGLE_CLASSROOM.equals(activeFormat)) {
                    row.addAll(Arrays.asList(s.getLastName(), s.getFirstName(), resolveStudentEmail(s), dobStr, s.getStudentPhone(), contactsStr, isExcluded ? "" : formatNum(se.getRawEarned())));
                } else {
                    // PowerSchool uses "EX" to mark an exempted/excluded score explicitly.
                    row.addAll(Arrays.asList(s.getStudentId(), s.getLastName(), s.getFirstName(), s.getMiddleName(), dobStr, s.getStudentEmail(), s.getStudentPhone(), contactsStr, isExcluded ? "EX" : formatNum(se.getRawEarned())));
                }
                writer.write(joinCsvLine(row));
                writer.newLine();
            }
        }
    }

    /**
     * Imports scores for one target assignment from a CSV file, merging matching students
     * and adding any new students found in the file.
     *
     * @param file             source CSV file.
     * @param targetAssignment assignment that receives the imported scores.
     * @return a summary of updated and newly added students.
     * @throws IOException if targetAssignment is null or the file cannot be read/is empty.
     */
    public String importSingleAssignmentCsv(File file, Assignment targetAssignment) throws IOException {
        if (targetAssignment == null) {
            throw new IOException("No target assignment selected for single-assignment import.");
        }
        List<List<String>> rows = parseCsvRows(file);
        if (rows.isEmpty()) {
            throw new IOException("The selected CSV file is empty.");
        }
        if (categories.isEmpty()) {
            categories.add(new Category("General", 100.0));
        }
        List<String> headers = rows.get(0);
        int idCol = findColumnIndex(headers, "student id", "studentid", "id", "orgdefinedid", "org defined id");
        int lastNameCol = findColumnIndex(headers, "last name", "lastname", "surname");
        int firstNameCol = findColumnIndex(headers, "first name", "firstname", "given name");
        int middleNameCol = findColumnIndex(headers, "middle name", "middlename");
        int fullNameCol = findColumnIndex(headers, "student name", "student", "name");
        int dobCol = findColumnIndex(headers, "date of birth", "dob", "birth date", "birthdate");
        int studentEmailCol = findColumnIndex(headers, "student email", "email address", "email");
        int studentPhoneCol = findColumnIndex(headers, "student phone", "phone", "student phone number", "phone number");
        int contactsCol = findColumnIndex(headers, "contacts", "guardians / contacts", "guardians", "emergency contacts");
        int legacyParentEmailCol = findColumnIndex(headers, "parent email", "guardian email", "parent email address");
        int legacyParentPhoneCol = findColumnIndex(headers, "parent phone", "guardian phone", "parent phone number");
        int scoreCol = findAssignmentScoreColumn(headers, targetAssignment.getTitle(),
                idCol, lastNameCol, firstNameCol, middleNameCol, fullNameCol, dobCol,
                studentEmailCol, studentPhoneCol, contactsCol, legacyParentEmailCol, legacyParentPhoneCol);

        int updatedExisting = 0, addedNew = 0;
        for (int r = 1; r < rows.size(); r++) {
            List<String> row = rows.get(r);
            if (isRowBlank(row)) {
                continue;
            }
            String idVal = idCol >= 0 && idCol < row.size() ? cleanBrightspaceHash(row.get(idCol)) : "";
            String lastVal = lastNameCol >= 0 && lastNameCol < row.size() ? stripStrayCommas(row.get(lastNameCol)) : "";
            String firstVal = firstNameCol >= 0 && firstNameCol < row.size() ? stripStrayCommas(row.get(firstNameCol)) : "";
            String middleVal = middleNameCol >= 0 && middleNameCol < row.size() ? stripStrayCommas(row.get(middleNameCol)) : "";
            LocalDate dobVal = dobCol >= 0 && dobCol < row.size() ? parseDateFlexible(row.get(dobCol)) : null;
            String stuEmailVal = studentEmailCol >= 0 && studentEmailCol < row.size() ? row.get(studentEmailCol).trim() : "";
            String stuPhoneVal = studentPhoneCol >= 0 && studentPhoneCol < row.size() ? row.get(studentPhoneCol).trim() : "";
            List<ContactPerson> parsedContacts = new ArrayList<>();
            if (contactsCol >= 0 && contactsCol < row.size()) {
                parsedContacts.addAll(parseContactsField(row.get(contactsCol)));
            }
            String legEmail = legacyParentEmailCol >= 0 && legacyParentEmailCol < row.size() ? row.get(legacyParentEmailCol).trim() : "";
            String legPhone = legacyParentPhoneCol >= 0 && legacyParentPhoneCol < row.size() ? row.get(legacyParentPhoneCol).trim() : "";
            if (!legEmail.isEmpty() || !legPhone.isEmpty()) {
                parsedContacts.add(new ContactPerson("Parent/Guardian", ContactPerson.ROLE_PARENT, legEmail, legPhone));
            }
            if ((firstVal.isEmpty() || lastVal.isEmpty()) && fullNameCol >= 0 && fullNameCol < row.size()) {
                String[] parsed = parseFullName(row.get(fullNameCol));
                if (firstVal.isEmpty()) firstVal = parsed[0];
                if (middleVal.isEmpty()) middleVal = parsed[1];
                if (lastVal.isEmpty()) lastVal = parsed[2];
            }
            Optional<Student> existingStudent = idVal.isEmpty() ? findStudentByEmail(stuEmailVal) : findStudentById(idVal);
            Student targetStudent;
            if (existingStudent.isPresent()) {
                targetStudent = existingStudent.get();
                mergeStudentDetails(targetStudent, firstVal, middleVal, lastVal, dobVal, stuEmailVal, stuPhoneVal, parsedContacts);
                updatedExisting++;
            } else {
                // Generate a safe ID if a CSV row omits IDs so the new student still has a unique key.
                String safeFirst = firstVal.isEmpty() ? "Student" : firstVal;
                String safeLast = lastVal.isEmpty() ? "Unknown" : lastVal;
                String safeId = idVal.isEmpty() ? "ID-" + (1000 + students.size() + addedNew + 1) : idVal;
                targetStudent = new Student(safeFirst, middleVal, safeLast, safeId, dobVal, stuEmailVal, stuPhoneVal, parsedContacts);
                for (Assignment a : assignments) {
                    targetStudent.getOrCreateScore(a.getId());
                }
                students.add(targetStudent);
                addedNew++;
            }
            if (scoreCol >= 0 && scoreCol < row.size()) {
                applyScoreCellToStudent(targetStudent, targetAssignment.getId(), row.get(scoreCol).trim());
            }
        }
        return "Single assignment \"" + targetAssignment.getTitle() + "\" imported from " + file.getName()
                + " (" + updatedExisting + " existing student(s) merged, " + addedNew + " new student(s) added).";
    }

    /**
     * Exports all students, all assignments, and overall marks to a CSV formatted for
     * PowerSchool, Brightspace, or Google Classroom.
     *
     * @param file   destination CSV file.
     * @param format target export format label.
     * @throws IOException if writing to the file fails.
     */
    public void exportCsv(File file, String format) throws IOException {
        String activeFormat = normalizeExportFormat(format);
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
            List<String> header = new ArrayList<>();
            if (FORMAT_BRIGHTSPACE.equals(activeFormat)) {
                header.addAll(Arrays.asList("OrgDefinedID", "Username", "Last Name", "First Name", "Date of Birth", "Student Email", "Student Phone", "Contacts"));
                for (Assignment a : assignments) {
                    header.add(a.getTitle() + " Points Grade");
                }
                header.add("Weighted Grade");
                // Brightspace grade CSVs expect "#" under "End-of-Line Indicator" to mark row endings cleanly.
                header.add("End-of-Line Indicator");
            } else if (FORMAT_GOOGLE_CLASSROOM.equals(activeFormat)) {
                header.addAll(Arrays.asList("Last Name", "First Name", "Email Address", "Date of Birth", "Student Phone", "Contacts"));
                for (Assignment a : assignments) {
                    header.add(a.getTitle());
                }
                header.add("Overall Grade (%)");
            } else {
                header.addAll(Arrays.asList("Student ID", "Last Name", "First Name", "Middle Name", "Date of Birth", "Student Email", "Student Phone", "Contacts"));
                for (Assignment a : assignments) {
                    header.add(a.getTitle() + " (" + formatNum(a.getRawTotal()) + " pts, w=" + formatNum(a.getWeightMultiplier()) + ")");
                }
                header.add("Final Grade (%)");
            }
            writer.write(joinCsvLine(header));
            writer.newLine();
            for (Student s : students) {
                List<String> row = new ArrayList<>();
                Double overall = s.getOverallPercentage(categories, assignments);
                String overallStr = overall == null ? "" : String.format("%.2f", overall);
                String dobStr = s.getDateOfBirth() == null ? "" : s.getDateOfBirth().toString();
                String contactsStr = formatContactsForCsv(s.getContacts());
                if (FORMAT_BRIGHTSPACE.equals(activeFormat)) {
                    row.addAll(Arrays.asList(s.getStudentId(), buildUsername(s), s.getLastName(), s.getFirstName(), dobStr, s.getStudentEmail(), s.getStudentPhone(), contactsStr));
                    for (Assignment a : assignments) {
                        ScoreEntry se = s.getScore(a.getId());
                        row.add((se == null || se.isExcluded()) ? "" : formatNum(se.getRawEarned()));
                    }
                    row.add(overallStr);
                    row.add("#");
                } else if (FORMAT_GOOGLE_CLASSROOM.equals(activeFormat)) {
                    row.addAll(Arrays.asList(s.getLastName(), s.getFirstName(), resolveStudentEmail(s), dobStr, s.getStudentPhone(), contactsStr));
                    for (Assignment a : assignments) {
                        ScoreEntry se = s.getScore(a.getId());
                        row.add((se == null || se.isExcluded()) ? "" : formatNum(se.getRawEarned()));
                    }
                    row.add(overallStr);
                } else {
                    row.addAll(Arrays.asList(s.getStudentId(), s.getLastName(), s.getFirstName(), s.getMiddleName(), dobStr, s.getStudentEmail(), s.getStudentPhone(), contactsStr));
                    for (Assignment a : assignments) {
                        ScoreEntry se = s.getScore(a.getId());
                        row.add((se == null || se.isExcluded()) ? "EX" : formatNum(se.getRawEarned()));
                    }
                    row.add(overallStr);
                }
                writer.write(joinCsvLine(row));
                writer.newLine();
            }
        }
    }

    /**
     * Packs a student's contact list into a single human-readable CSV cell using
     * delimiters (; between contacts, <email>, and | phone).
     *
     * @param contacts list of contacts to serialize.
     * @return formatted string for CSV export, or empty string if none.
     */
    private String formatContactsForCsv(List<ContactPerson> contacts) {
        if (contacts == null || contacts.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < contacts.size(); i++) {
            ContactPerson c = contacts.get(i);
            if (i > 0) sb.append(" ; ");
            sb.append(c.getRole()).append(": ").append(c.getName());
            if (!c.getEmail().isEmpty()) sb.append(" <").append(c.getEmail()).append(">");
            if (!c.getPhone().isEmpty()) sb.append(" | ").append(c.getPhone());
        }
        return sb.toString();
    }

    /**
     * Parses a serialized contacts cell back into ContactPerson objects, ignoring malformed tokens
     * so a single bad contact entry doesn't abort the whole import.
     *
     * @param rawField raw CSV string containing contacts.
     * @return list of valid parsed ContactPerson entries.
     */
    private List<ContactPerson> parseContactsField(String rawField) {
        List<ContactPerson> parsed = new ArrayList<>();
        if (rawField == null || rawField.trim().isEmpty()) {
            return parsed;
        }
        for (String token : rawField.split("\\s*;\\s*")) {
            if (token.trim().isEmpty()) {
                continue;
            }
            try {
                String role = ContactPerson.ROLE_GUARDIAN;
                String rest = token.trim();
                int colonIdx = rest.indexOf(':');
                if (colonIdx > 0) {
                    role = ContactPerson.normalizeRole(rest.substring(0, colonIdx));
                    rest = rest.substring(colonIdx + 1).trim();
                }
                String phone = "";
                int pipeIdx = rest.indexOf('|');
                if (pipeIdx >= 0) {
                    phone = rest.substring(pipeIdx + 1).trim();
                    rest = rest.substring(0, pipeIdx).trim();
                }
                String email = "";
                int lt = rest.indexOf('<'), gt = rest.indexOf('>');
                if (lt >= 0 && gt > lt) {
                    email = rest.substring(lt + 1, gt).trim();
                    rest = (rest.substring(0, lt) + rest.substring(gt + 1)).trim();
                }
                String name = rest.trim().isEmpty() ? role : rest.trim();
                // Skip empty contact stubs that have neither an email nor a phone number.
                if (!email.isEmpty() || !phone.isEmpty()) {
                    parsed.add(new ContactPerson(name, role, email, phone));
                }
            } catch (IllegalArgumentException ignored) {
            }
        }
        return parsed;
    }

    /**
     * Parses an ISO date string (YYYY-MM-DD) safely, returning null if blank, invalid,
     * or in the future.
     *
     * @param raw date text from CSV.
     * @return parsed LocalDate or null.
     */
    private LocalDate parseDateFlexible(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        try {
            LocalDate parsed = LocalDate.parse(raw.trim());
            // Reject future dates so a typo in a birth-date column doesn't store an impossible DOB.
            return parsed.isAfter(LocalDate.now()) ? null : parsed;
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    /**
     * Splits a combined name string (such as "Last, First Middle" or "First Middle Last")
     * into a 3-element array of {firstName, middleName, lastName}.
     *
     * @param rawFullName combined name text.
     * @return array containing first, middle, and last name strings.
     */
    private String[] parseFullName(String rawFullName) {
        if (rawFullName == null || rawFullName.trim().isEmpty()) {
            return new String[]{"", "", ""};
        }
        String trimmed = rawFullName.trim();
        // Handle "Last, First Middle" formatting first because a comma signals last-name-first ordering.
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
            return new String[]{stripStrayCommas(givenParts[0]), stripStrayCommas(String.join(" ", Arrays.copyOfRange(givenParts, 1, givenParts.length))), last};
        }
        String[] parts = trimmed.split("\\s+");
        if (parts.length == 1) {
            String single = stripStrayCommas(parts[0]);
            return new String[]{single, "", single};
        }
        if (parts.length == 2) {
            return new String[]{stripStrayCommas(parts[0]), "", stripStrayCommas(parts[1])};
        }
        return new String[]{stripStrayCommas(parts[0]), stripStrayCommas(parts[1]), stripStrayCommas(parts[parts.length - 1])};
    }

    /**
     * Removes stray commas and collapses repeated spaces inside a name token.
     *
     * @param token raw name piece.
     * @return cleaned name string.
     */
    private String stripStrayCommas(String token) {
        return token == null ? "" : token.replace(",", " ").replaceAll("\\s+", " ").trim();
    }

    /**
     * Merges non-empty imported profile fields and contacts into an existing Student record
     * without overwriting good existing data with blank or placeholder values.
     *
     * @param existing       target Student to update in place.
     * @param firstVal       imported first name.
     * @param middleVal      imported middle name.
     * @param lastVal        imported last name.
     * @param dobVal         imported birth date.
     * @param stuEmailVal    imported student email.
     * @param stuPhoneVal    imported student phone.
     * @param importedContacts contacts parsed from the imported row.
     */
    private void mergeStudentDetails(Student existing, String firstVal, String middleVal, String lastVal,
                                     LocalDate dobVal, String stuEmailVal, String stuPhoneVal,
                                     List<ContactPerson> importedContacts) {
        // Skip generic fallback placeholders ("Student" / "Unknown") so they don't replace real names.
        if (firstVal != null && !firstVal.isEmpty() && !firstVal.equalsIgnoreCase("Student")) {
            existing.setFirstName(firstVal);
        }
        if (middleVal != null && !middleVal.isEmpty()) {
            existing.setMiddleName(middleVal);
        }
        if (lastVal != null && !lastVal.isEmpty() && !lastVal.equalsIgnoreCase("Unknown")) {
            existing.setLastName(lastVal);
        }
        if (dobVal != null) {
            existing.setDateOfBirth(dobVal);
        }
        if (stuEmailVal != null && !stuEmailVal.isEmpty()) {
            existing.setStudentEmail(stuEmailVal);
        }
        if (stuPhoneVal != null && !stuPhoneVal.isEmpty()) {
            existing.setStudentPhone(stuPhoneVal);
        }
        if (importedContacts != null) {
            for (ContactPerson cp : importedContacts) {
                mergeContactIntoList(existing, cp);
            }
        }
    }

    /**
     * Merges an incoming ContactPerson into a student's contacts by filling in missing
     * email/phone on a matching role+name contact or appending if distinct.
     *
     * @param student  student whose contact list is updated.
     * @param incoming contact to merge in.
     */
    private void mergeContactIntoList(Student student, ContactPerson incoming) {
        if (incoming == null) {
            return;
        }
        List<ContactPerson> currentList = student.getContacts();
        for (int i = 0; i < currentList.size(); i++) {
            ContactPerson existing = currentList.get(i);
            boolean sameRole = existing.getRole().equalsIgnoreCase(incoming.getRole());
            boolean sameName = existing.getName().equalsIgnoreCase(incoming.getName());
            if (sameRole && sameName) {
                String mergedEmail = !existing.getEmail().isEmpty() ? existing.getEmail() : incoming.getEmail();
                String mergedPhone = !existing.getPhone().isEmpty() ? existing.getPhone() : incoming.getPhone();
                // Keep existing values when present; only write an update if a blank field gets filled.
                if (existing.getEmail().isEmpty() && !incoming.getEmail().isEmpty()
                        || existing.getPhone().isEmpty() && !incoming.getPhone().isEmpty()) {
                    student.updateContact(i, new ContactPerson(existing.getName(), existing.getRole(), mergedEmail, mergedPhone));
                }
                return;
            }
        }
        if (!currentList.contains(incoming)) {
            student.addContact(incoming);
        }
    }

    /**
     * Parses a single CSV score cell into a student's ScoreEntry, treating blank or "EX"/"EXC"
     * as excluded and numeric values (even with a trailing '%') as earned raw marks.
     *
     * @param student  student receiving the score.
     * @param assignId target assignment ID.
     * @param cell     trimmed text from the CSV cell.
     */
    private void applyScoreCellToStudent(Student student, String assignId, String cell) {
        ScoreEntry scoreEntry = student.getOrCreateScore(assignId);
        // Treat blank or "EX"/"EXC" cells as excluded rather than 0 so ungraded work isn't penalized.
        if (cell.isEmpty() || cell.equalsIgnoreCase("EX") || cell.equalsIgnoreCase("EXC")) {
            scoreEntry.setExcluded(true);
        } else {
            try {
                double val = Double.parseDouble(cell.replace("%", "").trim());
                scoreEntry.setExcluded(false);
                scoreEntry.setRawEarned(Math.max(0.0, val));
            } catch (NumberFormatException ignored) {
            }
        }
    }

    /**
     * Locates the score column for a target assignment in a single-assignment CSV, first
     * trying a title match and falling back to the first non-metadata/non-profile column.
     *
     * @param headers      CSV header row.
     * @param targetTitle  title of the target assignment.
     * @param excludedCols column indices already used for student/contact metadata.
     * @return matching column index, or -1 if none is found.
     */
    private int findAssignmentScoreColumn(List<String> headers, String targetTitle, int... excludedCols) {
        String normalizedTarget = targetTitle.trim().toLowerCase();
        for (int i = 0; i < headers.size(); i++) {
            if (isIndexInArray(i, excludedCols)) {
                continue;
            }
            String cleaned = headers.get(i).trim().replaceAll("(?i)\\s*points grade$", "").replaceAll("\\s*\\([^)]*\\)$", "").trim().toLowerCase();
            if (!cleaned.isEmpty() && cleaned.equals(normalizedTarget)) {
                return i;
            }
        }
        // Fallback: if a single-assignment sheet uses a generic column title like "Score", use the remaining mark column.
        for (int i = 0; i < headers.size(); i++) {
            if (isIndexInArray(i, excludedCols)) {
                continue;
            }
            String lower = headers.get(i).trim().toLowerCase();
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
     * Checks whether an index appears in a list of excluded column indices.
     *
     * @param index        column index to test.
     * @param excludedCols indices to exclude.
     * @return true if index is in excludedCols.
     */
    private boolean isIndexInArray(int index, int... excludedCols) {
        for (int idx : excludedCols) {
            if (idx == index) {
                return true;
            }
        }
        return false;
    }

    /**
     * Generates a simple lowercase "first.last" username for Brightspace CSV exports.
     *
     * @param s student to build a username for.
     * @return formatted username string.
     */
    private String buildUsername(Student s) {
        return (s.getFirstName() + "." + s.getLastName()).toLowerCase().replaceAll("\\s+", "");
    }

    /**
     * Returns the student's stored email if present, or builds a fallback "@school.edu" address.
     *
     * @param s student whose email is needed.
     * @return student email address.
     */
    private String resolveStudentEmail(Student s) {
        if (s.getStudentEmail() != null && !s.getStudentEmail().isEmpty()) {
            return s.getStudentEmail();
        }
        return (s.getFirstName() + "." + s.getLastName() + "@school.edu").toLowerCase().replaceAll("\\s+", "");
    }

    /**
     * Finds the first header column index matching any candidate name (case-insensitive).
     *
     * @param headers    CSV header row.
     * @param candidates possible column names to match.
     * @return zero-based column index, or -1 if not found.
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
     * Strips a leading '#' character from Brightspace IDs such as "#104821".
     *
     * @param raw raw ID text.
     * @return cleaned ID string.
     */
    private String cleanBrightspaceHash(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        return trimmed.startsWith("#") ? trimmed.substring(1).trim() : trimmed;
    }

    /**
     * Checks whether all cells in a CSV row are null or whitespace-only.
     *
     * @param row list of cell strings.
     * @return true if the row has no non-blank content.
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
     * Formats whole-number doubles without decimal places (like "20") and fractional doubles
     * to two decimal places (like "14.50").
     *
     * @param value numeric value to format.
     * @return compact formatted string.
     */
    private String formatNum(double value) {
        return Math.abs(value - Math.rint(value)) < 1e-9 ? Long.toString(Math.round(value)) : String.format("%.2f", value);
    }

    /**
     * Joins a list of field values into a single RFC-style CSV line, quoting fields that contain
     * commas, quotes, or line breaks and doubling inner quotes.
     *
     * @param fields values for one CSV row.
     * @return properly escaped CSV line.
     */
    private String joinCsvLine(List<String> fields) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < fields.size(); i++) {
            if (i > 0) sb.append(',');
            String f = fields.get(i) == null ? "" : fields.get(i);
            // Quote any cell containing commas, quotes, or newlines so spreadsheet columns stay aligned.
            if (f.contains(",") || f.contains("\"") || f.contains("\n") || f.contains("\r")) {
                sb.append('"').append(f.replace("\"", "\"\"")).append('"');
            } else {
                sb.append(f);
            }
        }
        return sb.toString();
    }

    /**
     * Reads a CSV file line-by-line and splits fields while respecting quoted commas and
     * escaped double quotes ("") inside quoted strings.
     *
     * @param file CSV file to parse.
     * @return list of rows, where each row is a list of cell strings.
     * @throws IOException if reading the file fails.
     */
    private List<List<String>> parseCsvRows(File file) throws IOException {
        List<List<String>> result = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                List<String> row = new ArrayList<>();
                StringBuilder current = new StringBuilder();
                boolean inQuotes = false;
                for (int i = 0; i < line.length(); i++) {
                    char c = line.charAt(i);
                    if (inQuotes) {
                        if (c == '"') {
                            // Two quotes inside quotes ("") represent a literal quote character rather than closing the field.
                            if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                                current.append('"');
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
                row.add(current.toString());
                result.add(row);
            }
        }
        return result;
    }
}
