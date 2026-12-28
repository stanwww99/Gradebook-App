package gradebook_app;

import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Date: December 27, 2026
 *
 * Description: Represents a single student in the classroom gradebook.
 * Stores personal details (first, middle, and last names, student ID, date of birth),
 * contact information (student email/phone and a list of parents, guardians, or
 * emergency contacts), and assignment scores used to calculate category and overall grades.
 *
 * @author Stanley Weng
 */
public class Student {

    /**
     * Regular expression pattern used to check that an email has a basic
     * "something@domain.extension" structure.
     */
    private static final Pattern VALID_EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    /** Student's given (first) name; required and cannot be blank. */
    private String firstName;

    /** Student's middle name; optional (empty string if not provided). */
    private String middleName;

    /** Student's family (last) name; required and cannot be blank. */
    private String lastName;

    /** Unique student identifier; required and compared without case sensitivity. */
    private String studentId;

    /** Student's birth date; defaults to today if missing or in the future. */
    private LocalDate dateOfBirth;

    /** Student's email address; required and validated with isValidEmail. */
    private String studentEmail;

    /** Student's optional phone number. */
    private String studentPhone;

    /**
     * List of parent, guardian, and emergency contacts for this student.
     * Kept private so outside code goes through helper methods like addContact.
     */
    private final List<ContactPerson> contacts;

    /**
     * Stores a warning message if the date of birth had to be adjusted
     * (for example, if it was blank or in the future). Empty string means no warning.
     */
    private String birthdayWarning = "";

    /**
     * Maps each assignment's unique ID to this student's ScoreEntry
     * so we can look up or update scores quickly.
     */
    private final Map<String, ScoreEntry> scoresByAssignmentId;

    /**
     * Checks whether a given string looks like a valid email address.
     *
     * @param email the email string to check.
     * @return true if non-null and matches VALID_EMAIL_PATTERN; false otherwise.
     */
    public static boolean isValidEmail(String email) {
        if (email == null) {
            return false;
        }
        // Trim accidental spaces around the email before checking the pattern.
        return VALID_EMAIL_PATTERN.matcher(email.trim()).matches();
    }

    /**
     * Checks whether a student with the given birth date is aged 0 to 17 as of today,
     * which means they require at least one parent, guardian, or emergency contact.
     *
     * @param dob the student's date of birth.
     * @return true if the student's age is between 0 and 17 inclusive; false otherwise.
     */
    public static boolean requiresContactForAge(LocalDate dob) {
        if (dob == null) {
            return false;
        }
        LocalDate today = LocalDate.now();
        // Future dates don't represent a valid past age here.
        if (dob.isAfter(today)) {
            return false;
        }
        // Period.between calculates full years elapsed between dob and today.
        int age = Period.between(dob, today).getYears();
        return age >= 0 && age <= 17;
    }

    /**
     * Enforces that any student aged 0 to 17 has at least one contact person on file.
     *
     * @param dob         the student's date of birth.
     * @param contactList the list of parent, guardian, or emergency contacts to check.
     * @throws IllegalArgumentException if the student is aged 0–17 and has no contacts.
     */
    public static void validateMinorContactRequirement(LocalDate dob, List<ContactPerson> contactList) {
        if (requiresContactForAge(dob)) {
            boolean hasContact = contactList != null && !contactList.isEmpty();
            if (!hasContact) {
                throw new IllegalArgumentException(
                        "Students aged 0 to 17 must have at least one parent, guardian, or emergency contact."
                );
            }
        }
    }

    /**
     * Returns any warning recorded when the date of birth was last set.
     *
     * @return the birthday warning message, or an empty string if none.
     */
    public String getBirthdayWarning() {
        return birthdayWarning;
    }

    /**
     * Sets a custom birthday warning message (for example, after parsing text input).
     *
     * @param birthdayWarning warning message to store, or null/blank to clear.
     */
    public void setBirthdayWarning(String birthdayWarning) {
        this.birthdayWarning = birthdayWarning == null ? "" : birthdayWarning.trim();
    }

    /**
     * Sets the student's date of birth. If dateOfBirth is null or in the future,
     * it falls back to today's date and records a warning message.
     *
     * @param dateOfBirth the student's birth date.
     */
    public void setDateOfBirth(LocalDate dateOfBirth) {
        LocalDate today = LocalDate.now();
        if (dateOfBirth == null) {
            this.dateOfBirth = today;
            this.birthdayWarning = "Birthday is mandatory and was blank; set to today (" + today + ").";
            return;
        }
        if (dateOfBirth.isAfter(today)) {
            this.dateOfBirth = today;
            this.birthdayWarning = "Birthday cannot be in the future; set to today (" + today + ").";
            return;
        }
        this.dateOfBirth = dateOfBirth;
        this.birthdayWarning = "";
    }

    /**
     * Convenience constructor that creates a student with basic info, today's date as DOB,
     * a generated school email, no phone number, and an empty contact list.
     *
     * @param firstName  student's first name (cannot be blank).
     * @param middleName student's middle name (optional).
     * @param lastName   student's last name (cannot be blank).
     * @param studentId  student's unique ID (cannot be blank).
     */
    public Student(String firstName, String middleName, String lastName, String studentId) {
        // Delegate to the full constructor so all initialization and validation happen in one place.
        this(firstName, middleName, lastName, studentId, LocalDate.now(),
                studentId.trim().toLowerCase() + "@school.edu", "", new ArrayList<>());
    }

    /**
     * Creates a student with full profile details, contact information, and initial contacts.
     *
     * @param firstName       student's first name (cannot be blank).
     * @param middleName      student's middle name (optional).
     * @param lastName        student's last name (cannot be blank).
     * @param studentId       student's unique ID (cannot be blank).
     * @param dateOfBirth     student's date of birth.
     * @param studentEmail    student's email address (must be valid).
     * @param studentPhone    student's optional phone number.
     * @param initialContacts optional list of parent/guardian/emergency contacts.
     * @throws IllegalArgumentException if required fields are invalid or a student aged 0–17 has no contacts.
     */
    public Student(String firstName, String middleName, String lastName, String studentId,
                   LocalDate dateOfBirth, String studentEmail, String studentPhone,
                   List<ContactPerson> initialContacts) {
        // Call setters rather than assigning directly so validation rules always run.
        setFirstName(firstName);
        setMiddleName(middleName == null ? "" : middleName);
        setLastName(lastName);
        setStudentId(studentId);
        setDateOfBirth(dateOfBirth);
        setStudentEmail(studentEmail);
        setStudentPhone(studentPhone);

        // Copy non-null contacts into a new list so external changes to the passed list don't leak in.
        this.contacts = new ArrayList<>();
        if (initialContacts != null) {
            for (ContactPerson contact : initialContacts) {
                if (contact != null) {
                    this.contacts.add(contact);
                }
            }
        }

        // Check minor contact rule after DOB and initial contacts are set.
        validateMinorContactRequirement(this.dateOfBirth, this.contacts);
        this.scoresByAssignmentId = new HashMap<>();
    }

    /**
     * Returns the student's trimmed first name.
     *
     * @return first name.
     */
    public String getFirstName() {
        return firstName;
    }

    /**
     * Updates the student's first name after checking it is not null or blank.
     *
     * @param firstName new first name.
     * @throws IllegalArgumentException if firstName is null or whitespace-only.
     */
    public void setFirstName(String firstName) {
        if (firstName == null || firstName.trim().isEmpty()) {
            throw new IllegalArgumentException("First name cannot be empty.");
        }
        this.firstName = firstName.trim();
    }

    /**
     * Returns the student's trimmed middle name (or empty string if none).
     *
     * @return middle name.
     */
    public String getMiddleName() {
        return middleName;
    }

    /**
     * Updates the student's middle name (allows empty/blank, stored as trimmed string).
     *
     * @param middleName new middle name.
     */
    public void setMiddleName(String middleName) {
        this.middleName = middleName == null ? "" : middleName.trim();
    }

    /**
     * Returns the student's trimmed last name.
     *
     * @return last name.
     */
    public String getLastName() {
        return lastName;
    }

    /**
     * Updates the student's last name after checking it is not null or blank.
     *
     * @param lastName new last name.
     * @throws IllegalArgumentException if lastName is null or whitespace-only.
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
     * @return student ID.
     */
    public String getStudentId() {
        return studentId;
    }

    /**
     * Updates the student's ID after checking it is not null or blank.
     *
     * @param studentId new student ID.
     * @throws IllegalArgumentException if studentId is null or whitespace-only.
     */
    public void setStudentId(String studentId) {
        if (studentId == null || studentId.trim().isEmpty()) {
            throw new IllegalArgumentException("Student ID cannot be empty.");
        }
        this.studentId = studentId.trim();
    }

    /**
     * Returns the student's date of birth.
     *
     * @return date of birth.
     */
    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    /**
     * Calculates and returns the student's current age in years as of today.
     *
     * @return age in years, or null if unavailable.
     */
    public Integer getAge() {
        return getAgeAsOf(LocalDate.now());
    }

    /**
     * Calculates and returns the student's age in years as of a specific reference date.
     *
     * @param referenceDate the date to measure age against.
     * @return age in years, or null if DOB or referenceDate is missing or referenceDate is before DOB.
     */
    public Integer getAgeAsOf(LocalDate referenceDate) {
        if (dateOfBirth == null || referenceDate == null || referenceDate.isBefore(dateOfBirth)) {
            return null;
        }
        return Period.between(dateOfBirth, referenceDate).getYears();
    }

    /**
     * Formats the date of birth together with the calculated age for display in tables or labels.
     *
     * @return formatted string like "2009-04-12 (17 yrs)", or "N/A" if DOB is null.
     */
    public String getDobWithAgeDisplay() {
        if (dateOfBirth == null) {
            return "N/A";
        }
        Integer age = getAge();
        return age == null ? dateOfBirth.toString() : dateOfBirth.toString() + " (" + age + " yrs)";
    }

    /**
     * Returns the student's email address.
     *
     * @return student email.
     */
    public String getStudentEmail() {
        return studentEmail;
    }

    /**
     * Sets and validates the student's email address.
     *
     * @param studentEmail new email address.
     * @throws IllegalArgumentException if the email is blank or not a valid format.
     */
    public void setStudentEmail(String studentEmail) {
        String trimmed = studentEmail == null ? "" : studentEmail.trim();
        if (!isValidEmail(trimmed)) {
            throw new IllegalArgumentException("please enter a valid email");
        }
        this.studentEmail = trimmed;
    }

    /**
     * Returns the student's optional phone number.
     *
     * @return student phone number (may be empty).
     */
    public String getStudentPhone() {
        return studentPhone;
    }

    /**
     * Sets the student's optional phone number, trimming surrounding whitespace.
     *
     * @param studentPhone new phone number, or empty/null if none.
     */
    public void setStudentPhone(String studentPhone) {
        this.studentPhone = studentPhone == null ? "" : studentPhone.trim();
    }

    /**
     * Returns an unmodifiable view of this student's contacts so callers can read them
     * safely without directly mutating the internal list.
     *
     * @return read-only list of contacts.
     */
    public List<ContactPerson> getContacts() {
        return Collections.unmodifiableList(contacts);
    }

    /**
     * Adds a parent, guardian, or emergency contact to this student.
     *
     * @param contact the contact person to add.
     * @throws IllegalArgumentException if contact is null.
     */
    public void addContact(ContactPerson contact) {
        if (contact == null) {
            throw new IllegalArgumentException("Contact person cannot be null.");
        }
        contacts.add(contact);
    }

    /**
     * Replaces an existing contact at the given index with an updated ContactPerson.
     *
     * @param index   position in the contacts list (0-based).
     * @param updated replacement contact person.
     * @throws IllegalArgumentException  if updated is null.
     * @throws IndexOutOfBoundsException if index is out of range.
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
     * Removes the contact at the given index, provided doing so still leaves at least one
     * contact if the student is aged 0 to 17.
     *
     * @param index position in the contacts list (0-based).
     * @return true if removed; false if index was out of range.
     * @throws IllegalArgumentException if removing the contact would leave a 0–17-year-old student with 0 contacts.
     */
    public boolean removeContact(int index) {
        if (index < 0 || index >= contacts.size()) {
            return false;
        }
        // Test the resulting list first so we don't partially mutate state on validation failure.
        List<ContactPerson> remaining = new ArrayList<>(contacts);
        remaining.remove(index);
        validateMinorContactRequirement(this.dateOfBirth, remaining);
        contacts.remove(index);
        return true;
    }

    /**
     * Builds the student's display name, including the middle name only when non-empty.
     *
     * @return full name string.
     */
    public String getFullName() {
        if (middleName == null || middleName.isEmpty()) {
            return firstName + " " + lastName;
        }
        return firstName + " " + middleName + " " + lastName;
    }

    /**
     * Gets the ScoreEntry for the given assignment ID, creating a default one
     * (0 earned, not excluded) if none exists yet.
     *
     * @param assignmentId unique ID of the assignment.
     * @return existing or newly created ScoreEntry.
     */
    public ScoreEntry getOrCreateScore(String assignmentId) {
        // computeIfAbsent only creates a new ScoreEntry when assignmentId isn't already in the map.
        return scoresByAssignmentId.computeIfAbsent(assignmentId, id -> new ScoreEntry());
    }

    /**
     * Returns the ScoreEntry for the given assignment ID, or null if none is recorded.
     *
     * @param assignmentId unique ID of the assignment.
     * @return matching ScoreEntry, or null.
     */
    public ScoreEntry getScore(String assignmentId) {
        return scoresByAssignmentId.get(assignmentId);
    }

    /**
     * Removes any stored score entry for the given assignment ID (for example, when an assignment is deleted).
     *
     * @param assignmentId unique ID of the assignment.
     */
    public void removeScore(String assignmentId) {
        scoresByAssignmentId.remove(assignmentId);
    }

    /**
     * Sums the earned weight points for all non-excluded assignments in the given category.
     *
     * @param categoryName name of the grading category.
     * @param assignments  all assignments in the gradebook.
     * @return total earned weight points in that category.
     */
    public double getCategoryEarnedWeight(String categoryName, List<Assignment> assignments) {
        double sum = 0.0;
        for (Assignment a : assignments) {
            if (a.getCategoryName().equalsIgnoreCase(categoryName)) {
                ScoreEntry entry = scoresByAssignmentId.get(a.getId());
                // Excluded scores are skipped so they don't affect the student's mark.
                if (entry != null && !entry.isExcluded()) {
                    sum += entry.getEarnedWeightPoints(a);
                }
            }
        }
        return sum;
    }

    /**
     * Sums the total possible weight points for all non-excluded assignments in the given category.
     *
     * @param categoryName name of the grading category.
     * @param assignments  all assignments in the gradebook.
     * @return total available weight points in that category.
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
     * Calculates the student's percentage mark (0–100 scale) within a specific category.
     *
     * @param categoryName name of the grading category.
     * @param assignments  all assignments in the gradebook.
     * @return category percentage, or null if there are no active weight points in that category.
     */
    public Double getCategoryPercentage(String categoryName, List<Assignment> assignments) {
        double totalWeight = getCategoryTotalWeight(categoryName, assignments);
        // Avoid dividing by zero if a category has no counted assignments yet.
        if (totalWeight <= 0.0) {
            return null;
        }
        return (getCategoryEarnedWeight(categoryName, assignments) / totalWeight) * 100.0;
    }

    /**
     * Converts a student's category percentage into course points based on the category's
     * weight percentage (for example, 80% in a 25%-weighted category = 20.0 course points).
     *
     * @param category    the grading category.
     * @param assignments all assignments in the gradebook.
     * @return earned course points from this category.
     */
    public double getEarnedCoursePointsFromCategory(Category category, List<Assignment> assignments) {
        Double catPct = getCategoryPercentage(category.getName(), assignments);
        if (catPct == null) {
            return 0.0;
        }
        return (catPct / 100.0) * category.getWeightPercentage();
    }

    /**
     * Calculates the student's overall weighted percentage across all categories that have
     * both a valid category mark and a positive category weight.
     *
     * @param categories  all grading categories in the course.
     * @param assignments all assignments in the gradebook.
     * @return overall percentage, or null if no weighted categories have marks yet.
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

        // Normalize by activeCategoryWeightSum in case some categories have no marks or 0% weight.
        if (activeCategoryWeightSum <= 0.0) {
            return null;
        }
        return (weightedScoreSum / activeCategoryWeightSum) * 100.0;
    }

    /**
     * Two Student objects are considered equal if their studentId matches
     * (ignoring uppercase/lowercase differences).
     *
     * @param o object to compare against.
     * @return true if o is a Student with the same student ID.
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
     * Generates a hash code from the lowercase student ID so it stays consistent with equals.
     *
     * @return hash code for this student.
     */
    @Override
    public int hashCode() {
        return Objects.hash(studentId.toLowerCase());
    }
}