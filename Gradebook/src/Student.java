
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Represents a student in the classroom with PowerSchool-style identification
 * (student ID, first name, middle name, and last name) and raw marks per assignment.
 *
 * @author ICS4U Gradebook System
 * @version 1.0
 */
public class Student {

    private final String studentId;
    private String firstName;
    private String middleName;
    private String lastName;
    private final Map<String, Double> rawMarksByAssignmentId = new HashMap<>();

    /**
     * Constructs a new Student record.
     *
     * @param studentId  unique student identification number
     * @param firstName  student's first name
     * @param middleName student's middle name (may be empty or null)
     * @param lastName   student's last name
     * @throws IllegalArgumentException if studentId, firstName, or lastName is blank
     */
    public Student(String studentId, String firstName, String middleName, String lastName) {
        if (studentId == null || studentId.isBlank()) {
            throw new IllegalArgumentException("Student ID cannot be blank.");
        }
        if (firstName == null || firstName.isBlank()) {
            throw new IllegalArgumentException("First name cannot be blank.");
        }
        if (lastName == null || lastName.isBlank()) {
            throw new IllegalArgumentException("Last name cannot be blank.");
        }
        this.studentId = studentId.trim();
        this.firstName = firstName.trim();
        this.middleName = middleName == null ? "" : middleName.trim();
        this.lastName = lastName.trim();
    }

    /**
     * Returns the student ID number.
     *
     * @return the student ID
     */
    public String getStudentId() {
        return studentId;
    }

    /**
     * Returns the student's first name.
     *
     * @return the first name
     */
    public String getFirstName() {
        return firstName;
    }

    /**
     * Returns the student's middle name (empty string if none).
     *
     * @return the middle name
     */
    public String getMiddleName() {
        return middleName;
    }

    /**
     * Returns the student's last name.
     *
     * @return the last name
     */
    public String getLastName() {
        return lastName;
    }

    /**
     * Formats the student's full name in "Last, First Middle" order.
     *
     * @return formatted full name
     */
    public String getFormattedName() {
        if (middleName.isEmpty()) {
            return String.format("%s, %s", lastName, firstName);
        }
        return String.format("%s, %s %s", lastName, firstName, middleName);
    }

    /**
     * Sets or updates a raw mark for the given assignment ID.
     *
     * @param assignmentId the assignment ID
     * @param rawEarned    raw marks earned (must be non-negative)
     * @throws IllegalArgumentException if rawEarned is negative
     */
    public void setRawMark(String assignmentId, double rawEarned) {
        if (rawEarned < 0) {
            throw new IllegalArgumentException("Raw mark cannot be negative.");
        }
        rawMarksByAssignmentId.put(assignmentId, rawEarned);
    }

    /**
     * Returns the raw mark earned for a given assignment, or {@code null} if unentered.
     *
     * @param assignmentId the assignment ID
     * @return raw earned score or null
     */
    public Double getRawMark(String assignmentId) {
        return rawMarksByAssignmentId.get(assignmentId);
    }

    /**
     * Returns an unmodifiable view of raw marks keyed by assignment ID.
     *
     * @return map of assignment IDs to raw marks
     */
    public Map<String, Double> getRawMarksView() {
        return Collections.unmodifiableMap(rawMarksByAssignmentId);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Student student)) return false;
        return studentId.equals(student.studentId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(studentId);
    }
}