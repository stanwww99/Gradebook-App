import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Date: December 26, 2026
 * Author: Stanley Weng
 * Description: Represents a student in the classroom gradebook with first,
 * middle, and last names, a student ID, student and parent contact details, and
 * assignment scores used to calculate category percentages, course weight contributions,
 * and overall standing.
 */
public class Student {

    private String firstName;
    private String middleName;
    private String lastName;
    private String studentId;
    // Contact fields are stored as trimmed strings (empty string when not provided).
    private String studentEmail;
    private String studentPhone;
    private String parentEmail;
    private String parentPhone;
    // Maps each assignment's unique ID to this student's ScoreEntry for fast O(1) lookup.
    private final Map<String, ScoreEntry> scoresByAssignmentId;

    /**
     * Constructs a new student record with validated name fields, student ID, default
     * blank contact fields, and an empty map of assignment score entries.
     *
     * @param firstName  the student's first name.
     * @param middleName the student's middle name, or empty if none.
     * @param lastName   the student's last name.
     * @param studentId  the unique student identifier.
     */
    public Student(String firstName, String middleName, String lastName, String studentId) {
        this(firstName, middleName, lastName, studentId, "", "", "", "");
    }

    /**
     * Constructs a new student record with validated name fields, student ID, student
     * and parent contact information, and an empty map of assignment score entries.
     *
     * @param firstName    the student's first name.
     * @param middleName   the student's middle name, or empty if none.
     * @param lastName     the student's last name.
     * @param studentId    the unique student identifier.
     * @param studentEmail the student's email address, or empty if none.
     * @param studentPhone the student's phone number, or empty if none.
     * @param parentEmail  the parent or guardian's email address, or empty if none.
     * @param parentPhone  the parent or guardian's phone number, or empty if none.
     */
    public Student(String firstName, String middleName, String lastName, String studentId,
                   String studentEmail, String studentPhone, String parentEmail, String parentPhone) {
        setFirstName(firstName);
        setMiddleName(middleName == null ? "" : middleName);
        setLastName(lastName);
        setStudentId(studentId);
        setStudentEmail(studentEmail);
        setStudentPhone(studentPhone);
        setParentEmail(parentEmail);
        setParentPhone(parentPhone);
        this.scoresByAssignmentId = new HashMap<>();
    }

    /**
     * Returns the student's first name.
     *
     * @return the first name.
     */
    public String getFirstName() {
        return firstName;
    }

    /**
     * Updates the student's first name after confirming it is not blank.
     *
     * @param firstName the new first name.
     */
    public void setFirstName(String firstName) {
        if (firstName == null || firstName.trim().isEmpty()) {
            throw new IllegalArgumentException("First name cannot be empty.");
        }
        this.firstName = firstName.trim();
    }

    /**
     * Returns the student's middle name, or an empty string when omitted.
     *
     * @return the middle name.
     */
    public String getMiddleName() {
        return middleName;
    }

    /**
     * Updates the student's middle name, normalizing null or blank values to an empty string.
     *
     * @param middleName the new middle name.
     */
    public void setMiddleName(String middleName) {
        this.middleName = middleName == null ? "" : middleName.trim();
    }

    /**
     * Returns the student's last name.
     *
     * @return the last name.
     */
    public String getLastName() {
        return lastName;
    }

    /**
     * Updates the student's last name after confirming it is not blank.
     *
     * @param lastName the new last name.
     */
    public void setLastName(String lastName) {
        if (lastName == null || lastName.trim().isEmpty()) {
            throw new IllegalArgumentException("Last name cannot be empty.");
        }
        this.lastName = lastName.trim();
    }

    /**
     * Returns the student's ID number.
     *
     * @return the student ID.
     */
    public String getStudentId() {
        return studentId;
    }

    /**
     * Updates the student's ID number after confirming it is not blank.
     *
     * @param studentId the new student ID.
     */
    public void setStudentId(String studentId) {
        if (studentId == null || studentId.trim().isEmpty()) {
            throw new IllegalArgumentException("Student ID cannot be empty.");
        }
        this.studentId = studentId.trim();
    }

    /**
     * Returns the student's email address, or an empty string when not set.
     *
     * @return the student's email address.
     */
    public String getStudentEmail() {
        return studentEmail;
    }

    /**
     * Updates the student's email address, normalizing null values to an empty string.
     *
     * @param studentEmail the student's email address.
     */
    public void setStudentEmail(String studentEmail) {
        this.studentEmail = studentEmail == null ? "" : studentEmail.trim();
    }

    /**
     * Returns the student's phone number, or an empty string when not set.
     *
     * @return the student's phone number.
     */
    public String getStudentPhone() {
        return studentPhone;
    }

    /**
     * Updates the student's phone number, normalizing null values to an empty string.
     *
     * @param studentPhone the student's phone number.
     */
    public void setStudentPhone(String studentPhone) {
        this.studentPhone = studentPhone == null ? "" : studentPhone.trim();
    }

    /**
     * Returns the parent or guardian's email address, or an empty string when not set.
     *
     * @return the parent's email address.
     */
    public String getParentEmail() {
        return parentEmail;
    }

    /**
     * Updates the parent or guardian's email address, normalizing null values to an empty string.
     *
     * @param parentEmail the parent's email address.
     */
    public void setParentEmail(String parentEmail) {
        this.parentEmail = parentEmail == null ? "" : parentEmail.trim();
    }

    /**
     * Returns the parent or guardian's phone number, or an empty string when not set.
     *
     * @return the parent's phone number.
     */
    public String getParentPhone() {
        return parentPhone;
    }

    /**
     * Updates the parent or guardian's phone number, normalizing null values to an empty string.
     *
     * @param parentPhone the parent's phone number.
     */
    public void setParentPhone(String parentPhone) {
        this.parentPhone = parentPhone == null ? "" : parentPhone.trim();
    }

    /**
     * Builds the student's full name as First Middle Last, omitting the middle name
     * when it is blank.
     *
     * @return the formatted full name.
     */
    public String getFullName() {
        if (middleName == null || middleName.isEmpty()) {
            return firstName + " " + lastName;
        }
        return firstName + " " + middleName + " " + lastName;
    }

    /**
     * Retrieves an existing score entry for the specified assignment ID or creates a
     * default one if none exists yet.
     *
     * @param assignmentId the unique ID of the assignment.
     * @return the existing or newly created ScoreEntry.
     */
    public ScoreEntry getOrCreateScore(String assignmentId) {
        // computeIfAbsent creates a new ScoreEntry only when the map does not already have one.
        return scoresByAssignmentId.computeIfAbsent(assignmentId, id -> new ScoreEntry());
    }

    /**
     * Retrieves the score entry recorded for the given assignment ID, if present.
     *
     * @param assignmentId the unique ID of the assignment.
     * @return the matching ScoreEntry, or null if not recorded.
     */
    public ScoreEntry getScore(String assignmentId) {
        return scoresByAssignmentId.get(assignmentId);
    }

    /**
     * Removes any score entry associated with the given assignment ID when an assignment
     * is deleted from the gradebook.
     *
     * @param assignmentId the unique ID of the removed assignment.
     */
    public void removeScore(String assignmentId) {
        scoresByAssignmentId.remove(assignmentId);
    }

    /**
     * Sums the earned weight points across all non-excluded assignments in a category
     * for this student.
     *
     * @param categoryName the name of the grading category.
     * @param assignments  the full list of assignments in the gradebook.
     * @return total earned weight points in the category.
     */
    public double getCategoryEarnedWeight(String categoryName, List<Assignment> assignments) {
        double sum = 0.0;
        for (Assignment a : assignments) {
            if (a.getCategoryName().equalsIgnoreCase(categoryName)) {
                ScoreEntry entry = scoresByAssignmentId.get(a.getId());
                if (entry != null && !entry.isExcluded()) {
                    sum += entry.getEarnedWeightPoints(a);
                }
            }
        }
        return sum;
    }

    /**
     * Sums the total possible weight points across all non-excluded assignments in a
     * category for this student.
     *
     * @param categoryName the name of the grading category.
     * @param assignments  the full list of assignments in the gradebook.
     * @return total possible weight points in the category for this student.
     */
    public double getCategoryTotalWeight(String categoryName, List<Assignment> assignments) {
        double sum = 0.0;
        for (Assignment a : assignments) {
            if (a.getCategoryName().equalsIgnoreCase(categoryName)) {
                ScoreEntry entry = scoresByAssignmentId.get(a.getId());
                if (entry != null && !entry.isExcluded()) {
                    sum += entry.getTotalWeightPoints(a);
                }
            }
        }
        return sum;
    }

    /**
     * Calculates this student's percentage within a single category based on earned weight
     * points divided by total non-excluded weight points in that category.
     *
     * @param categoryName the name of the grading category.
     * @param assignments  the full list of assignments in the gradebook.
     * @return the category percentage, or null if no non-excluded weight exists in the category.
     */
    public Double getCategoryPercentage(String categoryName, List<Assignment> assignments) {
        double totalWeight = getCategoryTotalWeight(categoryName, assignments);
        if (totalWeight <= 0.0) {
            return null;
        }
        double earnedWeight = getCategoryEarnedWeight(categoryName, assignments);
        return (earnedWeight / totalWeight) * 100.0;
    }

    /**
     * Calculates how many overall course percentage points this student earns from a
     * specific category based on their category percentage and the category's weight.
     *
     * @param category    the grading category being evaluated.
     * @param assignments the full list of assignments in the gradebook.
     * @return the course percentage points contributed by this category.
     */
    public double getEarnedCoursePointsFromCategory(Category category, List<Assignment> assignments) {
        Double catPct = getCategoryPercentage(category.getName(), assignments);
        if (catPct == null) {
            return 0.0;
        }
        return (catPct / 100.0) * category.getWeightPercentage();
    }

    /**
     * Calculates this student's overall course percentage across all categories that have
     * both a valid category mark and a positive category weight.
     *
     * @param categories  the list of grading categories in the gradebook.
     * @param assignments the full list of assignments in the gradebook.
     * @return the overall course percentage, or null if no active weighted category applies.
     */
    public Double getOverallPercentage(List<Category> categories, List<Assignment> assignments) {
        double activeCategoryWeightSum = 0.0;
        double weightedScoreSum = 0.0;

        for (Category cat : categories) {
            Double catPct = getCategoryPercentage(cat.getName(), assignments);
            // Normalizing by activeCategoryWeightSum ensures categories without marks yet do not pull a student down.
            if (catPct != null && cat.getWeightPercentage() > 0.0) {
                activeCategoryWeightSum += cat.getWeightPercentage();
                weightedScoreSum += (catPct / 100.0) * cat.getWeightPercentage();
            }
        }

        if (activeCategoryWeightSum <= 0.0) {
            return null;
        }
        return (weightedScoreSum / activeCategoryWeightSum) * 100.0;
    }

    /**
     * Compares two students by student ID (case-insensitive) so records with matching IDs
     * are recognized as the same student.
     *
     * @param o the reference object with which to compare.
     * @return true if the other object is a Student with the same student ID.
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Student)) {
            return false;
        }
        Student student = (Student) o;
        return Objects.equals(this.studentId.toLowerCase(), student.studentId.toLowerCase());
    }

    /**
     * Computes a hash code from the lower-case student ID to match equals.
     *
     * @return the hash code for this student.
     */
    @Override
    public int hashCode() {
        return Objects.hash(studentId.toLowerCase());
    }
}