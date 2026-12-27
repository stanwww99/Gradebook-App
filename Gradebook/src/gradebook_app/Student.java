package gradebook_app;

import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Date: December 27, 2026
 * 
 * Description: Represents a student in the classroom gradebook with first,
 * middle, and last names, a student ID, date of birth (with age calculated as of
 * today's date), student contact details, a list of parents/guardians/emergency
 * contacts, and assignment scores used to compute category and overall marks.
 * 
 * @author Stanley Weng
 */
public class Student {

    /**
     * Student's trimmed given/first name (required, non-blank).
     */
    private String firstName;

    /**
     * Student's trimmed middle name, or an empty string if none is provided.
     */
    private String middleName;

    /**
     * Student's trimmed family/last name (required, non-blank).
     */
    private String lastName;

    /**
     * Unique identifier for the student (required, non-blank, compared case-insensitively).
     */
    private String studentId;

    /**
     * Student's birth date, or {@code null} if not set; cannot be in the future.
     */
    private LocalDate dateOfBirth;

    /**
     * Student's email address, or an empty string if not set.
     */
    private String studentEmail;

    /**
     * Student's phone number, or an empty string if not set.
     */
    private String studentPhone;

    /**
     * Private list of parent, guardian, and emergency contacts managed through helper methods
     * so callers cannot bypass validation or mutate the backing list directly.
     */
    private final List<ContactPerson> contacts;

    /**
     * Maps each assignment ID to that student's {@link ScoreEntry} for quick lookup and grading.
     */
    private final Map<String, ScoreEntry> scoresByAssignmentId;

    /**
     * Creates a student with a name and ID, leaving optional details blank for now.
     *
     * @param firstName  the student's first name (cannot be blank).
     * @param middleName the student's middle name, or empty if they don't have one.
     * @param lastName   the student's last name (cannot be blank).
     * @param studentId  the student's unique ID (cannot be blank).
     */
    public Student(String firstName, String middleName, String lastName, String studentId) {
        this(firstName, middleName, lastName, studentId, null, "", "", new ArrayList<>());
    }

    /**
     * Creates a student with full profile details, optional contacts, and an empty score map.
     *
     * @param firstName       the student's first name (cannot be blank).
     * @param middleName      the student's middle name, or empty if they don't have one.
     * @param lastName        the student's last name (cannot be blank).
     * @param studentId       the student's unique ID (cannot be blank).
     * @param dateOfBirth     the student's birth date, or null if not set (cannot be in the future).
     * @param studentEmail    the student's email address, or empty if not set.
     * @param studentPhone    the student's phone number, or empty if not set.
     * @param initialContacts optional parent, guardian, or emergency contacts to add right away.
     */
    public Student(String firstName, String middleName, String lastName, String studentId,
                   LocalDate dateOfBirth, String studentEmail, String studentPhone,
                   List<ContactPerson> initialContacts) {
        // Run everything through the setters so validation and trimming happen consistently.
        setFirstName(firstName);
        setMiddleName(middleName == null ? "" : middleName);
        setLastName(lastName);
        setStudentId(studentId);
        setDateOfBirth(dateOfBirth);
        setStudentEmail(studentEmail);
        setStudentPhone(studentPhone);

        this.contacts = new ArrayList<>();
        if (initialContacts != null) {
            for (ContactPerson contact : initialContacts) {
                if (contact != null) {
                    this.contacts.add(contact);
                }
            }
        }
        this.scoresByAssignmentId = new HashMap<>();
    }

    /**
     * Returns the student's trimmed first name.
     *
     * @return the first name.
     */
    public String getFirstName() {
        return firstName;
    }

    /**
     * Updates the student's first name after trimming whitespace.
     *
     * @param firstName the new first name.
     * @throws IllegalArgumentException if firstName is null or blank.
     */
    public void setFirstName(String firstName) {
        if (firstName == null || firstName.trim().isEmpty()) {
            throw new IllegalArgumentException("First name cannot be empty.");
        }
        this.firstName = firstName.trim();
    }

    /**
     * Returns the student's trimmed middle name, or an empty string if none is set.
     *
     * @return the middle name.
     */
    public String getMiddleName() {
        return middleName;
    }

    /**
     * Updates the student's middle name, turning null into an empty string.
     *
     * @param middleName the new middle name.
     */
    public void setMiddleName(String middleName) {
        this.middleName = middleName == null ? "" : middleName.trim();
    }

    /**
     * Returns the student's trimmed last name.
     *
     * @return the last name.
     */
    public String getLastName() {
        return lastName;
    }

    /**
     * Updates the student's last name after trimming whitespace.
     *
     * @param lastName the new last name.
     * @throws IllegalArgumentException if lastName is null or blank.
     */
    public void setLastName(String lastName) {
        if (lastName == null || lastName.trim().isEmpty()) {
            throw new IllegalArgumentException("Last name cannot be empty.");
        }
        this.lastName = lastName.trim();
    }

    /**
     * Returns the student's trimmed ID.
     *
     * @return the student ID.
     */
    public String getStudentId() {
        return studentId;
    }

    /**
     * Updates the student's ID after trimming whitespace.
     *
     * @param studentId the new student ID.
     * @throws IllegalArgumentException if studentId is null or blank.
     */
    public void setStudentId(String studentId) {
        if (studentId == null || studentId.trim().isEmpty()) {
            throw new IllegalArgumentException("Student ID cannot be empty.");
        }
        this.studentId = studentId.trim();
    }

    /**
     * Returns the student's date of birth, or null if it hasn't been set.
     *
     * @return the date of birth.
     */
    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    /**
     * Sets the student's date of birth, rejecting future dates.
     *
     * @param dateOfBirth the birth date, or null to clear it.
     * @throws IllegalArgumentException if dateOfBirth is after today.
     */
    public void setDateOfBirth(LocalDate dateOfBirth) {
        // Prevent future birth dates so age never comes out negative.
        if (dateOfBirth != null && dateOfBirth.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("Date of birth cannot be in the future.");
        }
        this.dateOfBirth = dateOfBirth;
    }

    /**
     * Returns the student's age in full years as of today, or null if DOB is unset.
     *
     * @return the current age in years.
     */
    public Integer getAge() {
        return getAgeAsOf(LocalDate.now());
    }

    /**
     * Returns the student's age in full years as of a specific date.
     *
     * @param referenceDate the date to measure age against.
     * @return the age in years, or null if DOB or referenceDate is missing or before DOB.
     */
    public Integer getAgeAsOf(LocalDate referenceDate) {
        if (dateOfBirth == null || referenceDate == null || referenceDate.isBefore(dateOfBirth)) {
            return null;
        }
        return Period.between(dateOfBirth, referenceDate).getYears();
    }

    /**
     * Formats the date of birth with the student's current age for display in the table.
     *
     * @return a string like "2009-04-12 (17 yrs)", or "N/A" if no DOB is set.
     */
    public String getDobWithAgeDisplay() {
        if (dateOfBirth == null) {
            return "N/A";
        }
        Integer age = getAge();
        return age == null ? dateOfBirth.toString() : dateOfBirth.toString() + " (" + age + " yrs)";
    }

    /**
     * Returns the student's email address, or an empty string if unset.
     *
     * @return the student email.
     */
    public String getStudentEmail() {
        return studentEmail;
    }

    /**
     * Sets and trims the student's email address.
     *
     * @param studentEmail the new email address.
     */
    public void setStudentEmail(String studentEmail) {
        this.studentEmail = studentEmail == null ? "" : studentEmail.trim();
    }

    /**
     * Returns the student's phone number, or an empty string if unset.
     *
     * @return the student phone number.
     */
    public String getStudentPhone() {
        return studentPhone;
    }

    /**
     * Sets and trims the student's phone number.
     *
     * @param studentPhone the new phone number.
     */
    public void setStudentPhone(String studentPhone) {
        this.studentPhone = studentPhone == null ? "" : studentPhone.trim();
    }

    /**
     * Returns a read-only view of the student's parent, guardian, and emergency contacts.
     *
     * @return an unmodifiable list of contacts.
     */
    public List<ContactPerson> getContacts() {
        return Collections.unmodifiableList(contacts);
    }

    /**
     * Adds a contact person to the student's contact list.
     *
     * @param contact the contact to add.
     * @throws IllegalArgumentException if contact is null.
     */
    public void addContact(ContactPerson contact) {
        if (contact == null) {
            throw new IllegalArgumentException("Contact person cannot be null.");
        }
        contacts.add(contact);
    }

    /**
     * Updates an existing contact at the given position.
     *
     * @param index   position of the contact in the list.
     * @param updated the new contact details.
     * @throws IllegalArgumentException  if updated is null.
     * @throws IndexOutOfBoundsException if index is outside the list range.
     */
    public void updateContact(int index, ContactPerson updated) {
        if (updated == null) {
            throw new IllegalArgumentException("Updated contact person cannot be null.");
        }
        if (index < 0 || index >= contacts.size()) {
            throw new IndexOutOfBoundsException("Invalid contact index: " + index);
        }
        contacts.set(index, updated);
    }

    /**
     * Removes the contact at the given position if the index is valid.
     *
     * @param index position of the contact to remove.
     * @return true if removed, false if the index was out of range.
     */
    public boolean removeContact(int index) {
        if (index < 0 || index >= contacts.size()) {
            return false;
        }
        contacts.remove(index);
        return true;
    }

    /**
     * Returns the student's full name, skipping the middle name when blank.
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
     * Gets the score entry for an assignment, creating a default one if none exists yet.
     *
     * @param assignmentId ID of the assignment.
     * @return the existing or newly created score entry.
     */
    public ScoreEntry getOrCreateScore(String assignmentId) {
        return scoresByAssignmentId.computeIfAbsent(assignmentId, id -> new ScoreEntry());
    }

    /**
     * Gets the score entry for an assignment, or null if none has been recorded.
     *
     * @param assignmentId ID of the assignment.
     * @return the score entry, or null.
     */
    public ScoreEntry getScore(String assignmentId) {
        return scoresByAssignmentId.get(assignmentId);
    }

    /**
     * Deletes any score entry for the given assignment ID.
     *
     * @param assignmentId ID of the assignment.
     */
    public void removeScore(String assignmentId) {
        scoresByAssignmentId.remove(assignmentId);
    }

    /**
     * Adds up earned weight points for all non-excluded assignments in a category.
     *
     * @param categoryName name of the category (case-insensitive).
     * @param assignments  list of assignments in the gradebook.
     * @return total earned weight points in that category.
     */
    public double getCategoryEarnedWeight(String categoryName, List<Assignment> assignments) {
        double sum = 0.0;
        for (Assignment a : assignments) {
            if (a.getCategoryName().equalsIgnoreCase(categoryName)) {
                ScoreEntry entry = scoresByAssignmentId.get(a.getId());
                // Skip excluded scores so they don't count toward earned weight.
                if (entry != null && !entry.isExcluded()) {
                    sum += entry.getEarnedWeightPoints(a);
                }
            }
        }
        return sum;
    }

    /**
     * Adds up available weight points for all non-excluded assignments in a category.
     *
     * @param categoryName name of the category (case-insensitive).
     * @param assignments  list of assignments in the gradebook.
     * @return total weight points available in that category.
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
     * Calculates the student's percentage mark in a single category.
     *
     * @param categoryName name of the category (case-insensitive).
     * @param assignments  list of assignments in the gradebook.
     * @return category percentage, or null if there are no active weighted scores in it.
     */
    public Double getCategoryPercentage(String categoryName, List<Assignment> assignments) {
        double totalWeight = getCategoryTotalWeight(categoryName, assignments);
        if (totalWeight <= 0.0) {
            return null;
        }
        return (getCategoryEarnedWeight(categoryName, assignments) / totalWeight) * 100.0;
    }

    /**
     * Calculates how many course percentage points a category contributes to the final mark.
     *
     * @param category    the category and its course weight.
     * @param assignments list of assignments in the gradebook.
     * @return earned course points from this category, or 0.0 if ungraded.
     */
    public double getEarnedCoursePointsFromCategory(Category category, List<Assignment> assignments) {
        Double catPct = getCategoryPercentage(category.getName(), assignments);
        if (catPct == null) {
            return 0.0;
        }
        return (catPct / 100.0) * category.getWeightPercentage();
    }

    /**
     * Calculates the student's overall percentage across categories that have active marks.
     * Categories without graded assignments or with zero weight are left out of the denominator
     * so marks stay accurate before every category has entries.
     *
     * @param categories  list of categories in the gradebook.
     * @param assignments list of assignments in the gradebook.
     * @return overall percentage, or null if no active category has a score yet.
     */
    public Double getOverallPercentage(List<Category> categories, List<Assignment> assignments) {
        double activeCategoryWeightSum = 0.0;
        double weightedScoreSum = 0.0;
        for (Category cat : categories) {
            Double catPct = getCategoryPercentage(cat.getName(), assignments);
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
     * Treats two students as equal if their student IDs match (ignoring case).
     *
     * @param o the object to compare against.
     * @return true if o is a Student with the same ID.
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
     * Generates a hash code from the lowercase student ID to stay consistent with equals.
     *
     * @return the hash code.
     */
    @Override
    public int hashCode() {
        return Objects.hash(studentId.toLowerCase());
    }
}