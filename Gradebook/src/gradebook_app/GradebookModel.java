package gradebook_app;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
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
 * <p>Description: Core domain and data-management class for the ICS4U gradebook.
 * Stores all categories, assignments, and students (including dates of birth,
 * contacts, and scores), computes class mean and median grades, sorts students
 * by assignment marks, merges duplicate student records, records warnings instead
 * of throwing validation exceptions, and imports or exports CSV files for
 * PowerSchool, Brightspace, and Google Classroom.</p>
 *
 * <p><b>CSV Header Formats at a Glance:</b></p>
 * <pre>
 * PowerSchool (full):
 *   Student ID,Last Name,First Name,Middle Name,Date of Birth,Student Email,Student Phone,Contacts,&lt;Title&gt; (&lt;pts&gt; pts, w=&lt;mult&gt;),Final Grade (%)
 * PowerSchool (single assignment):
 *   Student ID,Last Name,First Name,Middle Name,Date of Birth,Student Email,Student Phone,Contacts,&lt;Title&gt; (&lt;pts&gt; pts, w=&lt;mult&gt;)
 *   (Excluded scores export as "EX")
 *
 * Brightspace (full):
 *   OrgDefinedID,Username,Last Name,First Name,Date of Birth,Student Email,Student Phone,Contacts,&lt;Title&gt; Points Grade,Weighted Grade,End-of-Line Indicator
 * Brightspace (single assignment):
 *   OrgDefinedID,Username,Last Name,First Name,Date of Birth,Student Email,Student Phone,Contacts,&lt;Title&gt; Points Grade,End-of-Line Indicator
 *   (Excluded scores export as blank "", and rows end with "#")
 *
 * Google Classroom (full):
 *   Last Name,First Name,Email Address,Date of Birth,Student Phone,Contacts,&lt;Title&gt;,Overall Grade (%)
 * Google Classroom (single assignment):
 *   Last Name,First Name,Email Address,Date of Birth,Student Phone,Contacts,&lt;Title&gt;
 *   (Excluded scores export as blank "")
 * </pre>
 *
 * @author Stanley Weng
 */
public class GradebookModel {

	/** Format name for PowerSchool CSV import and export. */
	public static final String FORMAT_POWERSCHOOL = "PowerSchool";

	/** Format name for Brightspace CSV import and export. */
	public static final String FORMAT_BRIGHTSPACE = "Brightspace";

	/** Format name for Google Classroom CSV import and export. */
	public static final String FORMAT_GOOGLE_CLASSROOM = "Google Classroom";

	/** Indicates no assignment sort order is currently active. */
	public static final String SORT_NONE = "NONE";

	/** Sorts students from highest score percentage to lowest on the selected assignment. */
	public static final String SORT_DESCENDING = "DESCENDING";

	/** Sorts students from lowest score percentage to highest on the selected assignment. */
	public static final String SORT_ASCENDING = "ASCENDING";

	/** Strict YYYY-MM-DD formatter used when parsing birth dates from CSV text. */
	private static final DateTimeFormatter STRICT_ISO_DATE = DateTimeFormatter.ISO_LOCAL_DATE;

	/** Grading categories in the course (such as Knowledge, Thinking, Application, Communication). */
	private final List<Category> categories = new ArrayList<>();

	/** All assignments in the gradebook. */
	private final List<Assignment> assignments = new ArrayList<>();

	/** All students enrolled in the gradebook. */
	private final List<Student> students = new ArrayList<>();

	/** Stores non-fatal warning messages from recent operations so the UI can display them. */
	private final List<String> lastWarnings = new ArrayList<>();

	/** Current sort direction for assignment sorting (NONE, DESCENDING, or ASCENDING). */
	private String assignmentSortOrder = SORT_NONE;

	/** ID of the assignment currently used to sort the student list, or null if unsorted. */
	private String sortedAssignmentId = null;

	/**
	 * Adds a warning message to the model's warning list if it is non-blank.
	 *
	 * @param message warning text to record.
	 */
	private void addWarning(String message) {
		// Skip blank messages so the UI never shows empty warning lines.
		if (message != null && !message.trim().isEmpty()) {
			lastWarnings.add(message.trim());
		}
	}

	/**
	 * Returns a copy of all currently recorded warning messages.
	 *
	 * @return list of warning strings.
	 */
	public List<String> getLastWarnings() {
		// Return a new list so callers can't accidentally wipe out or mutate lastWarnings directly.
		return new ArrayList<>(lastWarnings);
	}

	/**
	 * Returns all recorded warning messages and clears the stored warning list.
	 *
	 * @return list of warning strings that were pending.
	 */
	public List<String> consumeWarnings() {
		// Grab a snapshot first, then clear so the same warning isn't shown twice on later actions.
		List<String> copy = new ArrayList<>(lastWarnings);
		lastWarnings.clear();
		return copy;
	}

	/**
	 * Clears all recorded warning messages.
	 */
	public void clearWarnings() {
		lastWarnings.clear();
	}

	/**
	 * Returns the list of supported CSV export format names in display order.
	 *
	 * @return list containing PowerSchool, Brightspace, and Google Classroom.
	 */
	public static List<String> getExportFormatValues() {
		return Arrays.asList(FORMAT_POWERSCHOOL, FORMAT_BRIGHTSPACE, FORMAT_GOOGLE_CLASSROOM);
	}

	/**
	 * Converts a user-supplied or loosely formatted platform name into one of the
	 * standard format constants, defaulting to PowerSchool if blank or unrecognized.
	 *
	 * @param raw raw format string from a dropdown or text input.
	 * @return normalized format name (PowerSchool, Brightspace, or Google Classroom).
	 */
	public static String normalizeExportFormat(String raw) {
		if (raw == null || raw.trim().isEmpty()) {
			return FORMAT_POWERSCHOOL;
		}
		// Standardize case and replace spaces or hyphens with underscores so variations like
		// "google-classroom" or "Google Classroom" match cleanly.
		String normalized = raw.trim().toUpperCase(Locale.ROOT).replaceAll("[\\s-]+", "_");
		if (normalized.equals("BRIGHTSPACE")) {
			return FORMAT_BRIGHTSPACE;
		}
		if (normalized.equals("GOOGLE_CLASSROOM") || normalized.equals("GOOGLECLASSROOM")
				|| normalized.equals("CLASSROOM")) {
			return FORMAT_GOOGLE_CLASSROOM;
		}
		// Default to PowerSchool when a format string isn't recognized.
		return FORMAT_POWERSCHOOL;
	}

	/**
	 * Resets the gradebook and populates realistic ICS4U sample categories,
	 * assignments, students, contacts, and scores for testing and demos.
	 */
	public void loadSampleData() {
		clearAll();

		// Set up standard Ontario ICS4U achievement categories totaling 100%.
		categories.add(new Category("Knowledge & Understanding", 25.0));
		categories.add(new Category("Thinking & Inquiry", 25.0));
		categories.add(new Category("Application", 30.0));
		categories.add(new Category("Communication", 20.0));

		// Create sample assignments across each category with different raw totals and weight multipliers.
		Assignment a1 = new Assignment("Java OOP Quiz 1", "Knowledge & Understanding", 20.0, 1.0);
		Assignment a2 = new Assignment("Recursion & Sorting Lab", "Thinking & Inquiry", 30.0, 1.5);
		Assignment a3 = new Assignment("Gradebook Data Model Project", "Application", 40.0, 2.0);
		Assignment a4 = new Assignment("Code Walkthrough & Javadoc", "Communication", 15.0, 1.0);
		assignments.addAll(Arrays.asList(a1, a2, a3, a4));

		// Student 1: has both a parent and an emergency contact.
		Student s1 = new Student("Maya", "Lin", "Chen", "104821", LocalDate.of(2009, 4, 12), "maya.chen@school.edu",
				"416-555-0141",
				Arrays.asList(
						new ContactPerson("Wei Chen", ContactPerson.ROLE_PARENT, "wei.chen@example.com",
								"416-555-0142"),
						new ContactPerson("Mei-Ling Chen", ContactPerson.ROLE_EMERGENCY, "meiling.chen@example.com",
								"416-555-0199")));
		// getOrCreateScore ensures a ScoreEntry exists before setting the mark.
		s1.getOrCreateScore(a1.getId()).setRawEarned(18.0);
		s1.getOrCreateScore(a2.getId()).setRawEarned(27.0);
		s1.getOrCreateScore(a3.getId()).setRawEarned(37.0);
		s1.getOrCreateScore(a4.getId()).setRawEarned(14.0);

		// Student 2
		Student s2 = new Student("Liam", "James", "Patel", "104822", LocalDate.of(2008, 11, 3), "liam.patel@school.edu",
				"416-555-0151", Collections.singletonList(new ContactPerson("Anita Patel", ContactPerson.ROLE_PARENT,
						"anita.patel@example.com", "416-555-0152")));
		s2.getOrCreateScore(a1.getId()).setRawEarned(15.0);
		s2.getOrCreateScore(a2.getId()).setRawEarned(24.0);
		s2.getOrCreateScore(a3.getId()).setRawEarned(32.0);
		s2.getOrCreateScore(a4.getId()).setRawEarned(12.0);

		// Student 3: has no middle name and a guardian with only a phone number.
		Student s3 = new Student("Noah", "", "Kim", "104823", LocalDate.of(2009, 1, 25), "noah.kim@school.edu",
				"416-555-0161",
				Arrays.asList(
						new ContactPerson("Min Kim", ContactPerson.ROLE_PARENT, "min.kim@example.com", "416-555-0162"),
						new ContactPerson("Joon Kim", ContactPerson.ROLE_GUARDIAN, "", "416-555-0169")));
		s3.getOrCreateScore(a1.getId()).setRawEarned(19.0);
		s3.getOrCreateScore(a2.getId()).setRawEarned(28.5);
		s3.getOrCreateScore(a3.getId()).setRawEarned(39.0);
		s3.getOrCreateScore(a4.getId()).setRawEarned(14.5);

		// Student 4: has a 0 score on Quiz 1 (counts as 0 when not excluded).
		Student s4 = new Student("Sophia", "Marie", "Garcia", "104824", LocalDate.of(2009, 8, 19),
				"sophia.garcia@school.edu", "416-555-0171", Collections.singletonList(new ContactPerson("Carlos Garcia",
						ContactPerson.ROLE_PARENT, "carlos.garcia@example.com", "416-555-0172")));
		s4.getOrCreateScore(a1.getId()).setRawEarned(0.0);
		s4.getOrCreateScore(a2.getId()).setRawEarned(21.0);
		s4.getOrCreateScore(a3.getId()).setRawEarned(30.0);
		s4.getOrCreateScore(a4.getId()).setRawEarned(11.0);

		// Student 5: has Lab 2 marked as excluded so it does not count toward their grade.
		Student s5 = new Student("Ethan", "Ray", "Nguyen", "104825", LocalDate.of(2008, 12, 28),
				"ethan.nguyen@school.edu", "416-555-0181", Collections.singletonList(new ContactPerson("Lan Nguyen",
						ContactPerson.ROLE_PARENT, "lan.nguyen@example.com", "416-555-0182")));
		s5.getOrCreateScore(a1.getId()).setRawEarned(17.0);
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
		lastWarnings.clear();
		// Reset sort tracking so stale sort arrows or IDs don't linger after clearing.
		assignmentSortOrder = SORT_NONE;
		sortedAssignmentId = null;
	}

	/**
	 * Returns the live list of categories in the gradebook.
	 *
	 * @return list of categories.
	 */
	public List<Category> getCategories() {
		return categories;
	}

	/**
	 * Returns the live list of assignments in the gradebook.
	 *
	 * @return list of assignments.
	 */
	public List<Assignment> getAssignments() {
		return assignments;
	}

	/**
	 * Returns the live list of students in the gradebook.
	 *
	 * @return list of students.
	 */
	public List<Student> getStudents() {
		return students;
	}

	/**
	 * Updates an existing category's weight if a matching name already exists
	 * (case-insensitive), or adds a new category otherwise.
	 *
	 * @param name             category name.
	 * @param weightPercentage weight percentage for the category.
	 */
	public void addOrUpdateCategory(String name, double weightPercentage) {
		Optional<Category> existing = findCategoryByName(name);
		if (existing.isPresent()) {
			// Update in place so existing assignments that reference this category name stay linked.
			existing.get().setWeightPercentage(weightPercentage);
		} else {
			categories.add(new Category(name, weightPercentage));
		}
	}

	/**
	 * Finds a category by name ignoring letter case and surrounding spaces.
	 *
	 * @param name category name to search for.
	 * @return Optional containing the matching category if found, or empty otherwise.
	 */
	public Optional<Category> findCategoryByName(String name) {
		if (name == null) {
			return Optional.empty();
		}
		return categories.stream().filter(c -> c.getName().equalsIgnoreCase(name.trim())).findFirst();
	}

	/**
	 * Creates a new assignment, adds a default category with 0.0% weight if needed,
	 * and initializes a score entry for every existing student.
	 *
	 * @param title            assignment title.
	 * @param categoryName     name of the grading category this assignment belongs to.
	 * @param rawTotal         maximum raw marks possible (must be positive).
	 * @param weightMultiplier multiplier applied to the assignment's weight points.
	 * @return the newly created Assignment.
	 */
	public Assignment addAssignment(String title, String categoryName, double rawTotal, double weightMultiplier) {
		// Ensure the category exists so grade calculations and category columns stay consistent.
		if (findCategoryByName(categoryName).isEmpty()) {
			addOrUpdateCategory(categoryName, 0.0);
		}
		Assignment created = new Assignment(title, categoryName, rawTotal, weightMultiplier);
		assignments.add(created);

		// Give every current student a default score entry so the new assignment has a slot for everyone.
		for (Student s : students) {
			s.getOrCreateScore(created.getId());
		}
		return created;
	}

	/**
	 * Deletes an assignment by ID, removes its score entries from all students, and clears
	 * assignment sorting if this assignment was being used to sort.
	 *
	 * @param assignmentId unique ID of the assignment to remove.
	 * @return true if an assignment with that ID was found and removed; false otherwise.
	 */
	public boolean deleteAssignment(String assignmentId) {
		boolean removed = assignments.removeIf(a -> a.getId().equals(assignmentId));
		if (removed) {
			// Clean up orphaned scores on each student so they don't affect future calculations.
			for (Student s : students) {
				s.removeScore(assignmentId);
			}
			// If the table was sorted by the deleted assignment, fall back to unsorted.
			if (assignmentId.equals(sortedAssignmentId)) {
				sortedAssignmentId = null;
				assignmentSortOrder = SORT_NONE;
			}
		}
		return removed;
	}

	/**
	 * Convenience overload that adds a student using default adult age, generated school email,
	 * blank phone number, and no contacts.
	 *
	 * @param firstName  student's first name.
	 * @param middleName student's middle name.
	 * @param lastName   student's last name.
	 * @param studentId  unique student ID.
	 * @return true if added; false if a student with that ID already exists.
	 */
	public boolean addStudent(String firstName, String middleName, String lastName, String studentId) {
		String cleanId = studentId == null ? "" : studentId.trim();
		String fallbackEmail = cleanId.isEmpty() ? "student@school.edu" : cleanId.toLowerCase() + "@school.edu";
		// Default to 18 years old so the minor-contact rule isn't triggered for quick/test student entries.
		LocalDate adultDob = LocalDate.now().minusYears(18);
		return addStudent(firstName, middleName, lastName, studentId, adultDob, fallbackEmail, "",
				Collections.emptyList());
	}

	/**
	 * Adds a new student with full profile and contact information if no student already
	 * has the same student ID. Records a warning if a minor lacks contacts or if the ID is a duplicate.
	 *
	 * @param firstName       student's first name.
	 * @param middleName      student's middle name.
	 * @param lastName        student's last name.
	 * @param studentId       unique student ID.
	 * @param dateOfBirth     student's date of birth.
	 * @param studentEmail    student's email address.
	 * @param studentPhone    student's optional phone number.
	 * @param initialContacts optional contacts for the student.
	 * @return true if added; false if a student with that ID already exists.
	 */
	public boolean addStudent(String firstName, String middleName, String lastName, String studentId,
			LocalDate dateOfBirth, String studentEmail, String studentPhone, List<ContactPerson> initialContacts) {
		String cleanId = studentId == null ? "" : studentId.trim();
		// Student IDs act as unique identifiers, so reject duplicates and warn instead of overwriting.
		if (findStudentById(cleanId).isPresent()) {
			addWarning("Duplicate student ID \"" + cleanId + "\"; student was not added.");
			return false;
		}
		List<ContactPerson> safeContacts = initialContacts == null ? Collections.emptyList() : initialContacts;
		LocalDate effectiveDob = dateOfBirth == null ? LocalDate.now() : dateOfBirth;
		// Record a warning rather than throwing so callers can still add the student and prompt the user.
		if (Student.requiresContactForAge(effectiveDob) && safeContacts.isEmpty()) {
			addWarning("Minor student \"" + cleanId + "\" (ages 0–17) has no parent/guardian/emergency contact.");
		}
		Student student = new Student(firstName, middleName, lastName, cleanId, dateOfBirth, studentEmail, studentPhone,
				safeContacts);
		// Initialize score slots for all existing assignments so scores can be entered right away.
		for (Assignment a : assignments) {
			student.getOrCreateScore(a.getId());
		}
		students.add(student);
		return true;
	}

	/**
	 * Merges details and contacts into an existing student if the ID matches, or adds a new
	 * student if the ID is not yet in the gradebook.
	 *
	 * @param firstName       student's first name.
	 * @param middleName      student's middle name.
	 * @param lastName        student's last name.
	 * @param studentId       student ID.
	 * @param dateOfBirth     student's date of birth.
	 * @param studentEmail    student's email address.
	 * @param studentPhone    student's optional phone number.
	 * @param contactsToMerge contacts to merge into the existing or new student.
	 * @return true if a brand-new student was added; false if merged into an existing student.
	 */
	public boolean addOrMergeStudent(String firstName, String middleName, String lastName, String studentId,
			LocalDate dateOfBirth, String studentEmail, String studentPhone, List<ContactPerson> contactsToMerge) {
		String cleanId = studentId == null ? "" : studentId.trim();
		Optional<Student> existing = findStudentById(cleanId);
		if (existing.isPresent()) {
			mergeStudentDetails(existing.get(), firstName, middleName, lastName, dateOfBirth, studentEmail,
					studentPhone, contactsToMerge);
			return false;
		}
		return addStudent(firstName, middleName, lastName, cleanId, dateOfBirth, studentEmail, studentPhone,
				contactsToMerge);
	}

	/**
	 * Convenience overload that updates a student's name and ID while keeping their existing
	 * birth date, email, and phone number.
	 *
	 * @param student       student object to update.
	 * @param newFirstName  updated first name.
	 * @param newMiddleName updated middle name.
	 * @param newLastName   updated last name.
	 * @param newStudentId  updated student ID.
	 * @return true if updated; false if null or if another student already uses newStudentId.
	 */
	public boolean updateStudent(Student student, String newFirstName, String newMiddleName, String newLastName,
			String newStudentId) {
		if (student == null) {
			addWarning("Cannot update a null student record.");
			return false;
		}
		return updateStudent(student, newFirstName, newMiddleName, newLastName, newStudentId, student.getDateOfBirth(),
				student.getStudentEmail(), student.getStudentPhone());
	}

	/**
	 * Updates a student's profile fields after checking for duplicate IDs and recording a
	 * warning if a minor student has no contacts (without throwing an exception).
	 *
	 * @param student         student object to update.
	 * @param newFirstName    updated first name.
	 * @param newMiddleName   updated middle name.
	 * @param newLastName     updated last name.
	 * @param newStudentId    updated student ID.
	 * @param newDateOfBirth  updated birth date.
	 * @param newStudentEmail updated student email.
	 * @param newStudentPhone updated student phone number.
	 * @return true if updated; false if null or if another student already uses newStudentId.
	 */
	public boolean updateStudent(Student student, String newFirstName, String newMiddleName, String newLastName,
			String newStudentId, LocalDate newDateOfBirth, String newStudentEmail, String newStudentPhone) {
		if (student == null) {
			addWarning("Cannot update a null student record.");
			return false;
		}
		String trimmedId = newStudentId == null ? "" : newStudentId.trim();
		Optional<Student> existing = findStudentById(trimmedId);
		// Allow keeping the same ID on the same student, but block stealing another student's ID.
		if (existing.isPresent() && existing.get() != student) {
			addWarning("Student ID \"" + trimmedId + "\" is already used by another student; update cancelled.");
			return false;
		}
		LocalDate effectiveDob = newDateOfBirth == null ? LocalDate.now() : newDateOfBirth;
		if (Student.requiresContactForAge(effectiveDob)
				&& (student.getContacts() == null || student.getContacts().isEmpty())) {
			addWarning("Minor student \"" + trimmedId + "\" (ages 0–17) should have at least one contact.");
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
	 * Removes a student by student ID (case-insensitive).
	 *
	 * @param studentId ID of the student to remove.
	 * @return true if a student was removed; false otherwise.
	 */
	public boolean deleteStudent(String studentId) {
		if (studentId == null) {
			return false;
		}
		return students.removeIf(s -> s.getStudentId().equalsIgnoreCase(studentId.trim()));
	}

	/**
	 * Finds a student by student ID ignoring case and outer whitespace.
	 *
	 * @param studentId student ID to look up.
	 * @return Optional containing the matching Student, or empty if not found.
	 */
	public Optional<Student> findStudentById(String studentId) {
		if (studentId == null) {
			return Optional.empty();
		}
		return students.stream().filter(s -> s.getStudentId().equalsIgnoreCase(studentId.trim())).findFirst();
	}

	/**
	 * Finds a student by email address ignoring case and outer whitespace.
	 *
	 * @param email email address to look up.
	 * @return Optional containing the matching Student, or empty if not found.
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
	 * Finds an assignment by title ignoring case and outer whitespace.
	 *
	 * @param title assignment title to look up.
	 * @return Optional containing the matching Assignment, or empty if not found.
	 */
	public Optional<Assignment> findAssignmentByTitle(String title) {
		if (title == null) {
			return Optional.empty();
		}
		return assignments.stream().filter(a -> a.getTitle().equalsIgnoreCase(title.trim())).findFirst();
	}

	/**
	 * Cycles the sort order for the given assignment (high-to-low first, then low-to-high)
	 * and sorts the students list in place. Excluded scores are pushed to the end.
	 *
	 * @param assignmentId ID of the assignment to sort by.
	 * @return the new sort direction, or SORT_NONE if the assignment ID was not found.
	 */
	public String toggleSortByAssignment(String assignmentId) {
		Optional<Assignment> targetOpt = assignments.stream().filter(a -> a.getId().equals(assignmentId)).findFirst();
		if (targetOpt.isEmpty()) {
			return SORT_NONE;
		}
		Assignment target = targetOpt.get();

		// Clicking a new assignment always starts at descending (highest mark first);
		// clicking the same assignment again flips between descending and ascending.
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

			// Keep excluded entries grouped at the bottom regardless of ascending/descending order
			// so a teacher looking for top or bottom scores isn't distracted by blank/EX rows.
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
	 * Returns the current assignment sort direction.
	 *
	 * @return sort direction constant.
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
	 * Computes the average overall percentage across all students who have a valid overall mark.
	 *
	 * @return class mean percentage, or null if no students have a calculable mark.
	 */
	public Double getClassMeanPercentage() {
		double sum = 0.0;
		int count = 0;
		for (Student s : students) {
			Double overall = s.getOverallPercentage(categories, assignments);
			// Skip students with no graded work yet (null) so they don't skew the mean toward 0.
			if (overall != null) {
				sum += overall;
				count++;
			}
		}
		return count == 0 ? null : sum / count;
	}

	/**
	 * Computes the median overall percentage across all students who have a valid overall mark.
	 *
	 * @return class median percentage, or null if no students have a calculable mark.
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
		Collections.sort(marks);
		int mid = marks.size() / 2;
		// For an even number of marks, average the two middle values.
		return marks.size() % 2 == 1 ? marks.get(mid) : (marks.get(mid - 1) + marks.get(mid)) / 2.0;
	}

	/**
	 * Records a student's birthday warning into the notices list if one exists.
	 *
	 * @param student         student to inspect.
	 * @param overrideWarning optional warning message from date parsing that takes priority.
	 * @param warnings        list collecting human-readable import notices.
	 */
	private void collectBirthdayWarning(Student student, String overrideWarning, List<String> warnings) {
		if (student == null) {
			return;
		}
		String warn = (overrideWarning != null && !overrideWarning.isEmpty()) ? overrideWarning
				: student.getBirthdayWarning();
		if (warn != null && !warn.isEmpty()) {
			student.setBirthdayWarning(warn);
			String fullMsg = student.getFullName() + " (" + student.getStudentId() + "): " + warn + " ["
					+ student.getDateOfBirth() + "]";
			warnings.add(fullMsg);
			addWarning(fullMsg);
		}
	}

	/**
	 * Uses the student's CSV email if valid, or generates a fallback school email and adds
	 * a warning notice so the import can still proceed.
	 *
	 * @param rawEmail email value from CSV.
	 * @param firstVal student first name.
	 * @param lastVal  student last name.
	 * @param idVal    student ID.
	 * @param warnings list collecting import notices.
	 * @return valid email string to use.
	 */
	private String resolveCsvEmailOrWarn(String rawEmail, String firstVal, String lastVal, String idVal,
			List<String> warnings) {
		String trimmed = rawEmail == null ? "" : rawEmail.trim();
		if (Student.isValidEmail(trimmed)) {
			return trimmed;
		}
		// Build a clean fallback email so a missing/bad email doesn't block importing the rest of the row.
		String baseFirst = (firstVal == null || firstVal.isEmpty()) ? "student"
				: firstVal.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "");
		String baseLast = (lastVal == null || lastVal.isEmpty()) ? "user"
				: lastVal.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "");
		String idSuffix = (idVal == null || idVal.isEmpty()) ? ""
				: "." + idVal.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "");
		String fallbackEmail = (baseFirst + "." + baseLast + idSuffix + "@school.edu").replaceAll("\\.+", ".");
		String warnMsg = "Invalid or missing student email for \""
				+ ((firstVal + " " + lastVal).trim().isEmpty() ? idVal : (firstVal + " " + lastVal).trim())
				+ "\" — please enter a valid email (defaulted to " + fallbackEmail + ")";
		warnings.add(warnMsg);
		addWarning(warnMsg);
		return fallbackEmail;
	}

	/**
	 * Imports students, contacts, assignments, and scores from a CSV file (supporting
	 * PowerSchool, Brightspace, and Google Classroom headers), either overriding existing data
	 * or merging into it.
	 *
	 * @param file             CSV file to read.
	 * @param overrideExisting true to clear existing data first; false to merge with existing records.
	 * @return summary message describing imported rows and any warnings.
	 * @throws IOException if the file cannot be read or is empty.
	 */
	public String importCsv(File file, boolean overrideExisting) throws IOException {
		clearWarnings();
		List<List<String>> rows = parseCsvRows(file);
		if (rows.isEmpty()) {
			throw new IOException("The selected CSV file is empty.");
		}
		if (overrideExisting) {
			clearAll();
		}
		// Make sure there is at least one category in case an imported CSV creates new assignments.
		if (categories.isEmpty()) {
			categories.add(new Category("General", 100.0));
		}

		List<String> headers = rows.get(0);
		Map<Integer, String> assignmentColumnMap = new LinkedHashMap<>();

		// Locate known profile/contact columns flexibly across PowerSchool, Brightspace, and Classroom headers.
		int idCol = findColumnIndex(headers, "student id", "studentid", "id", "orgdefinedid", "org defined id");
		int lastNameCol = findColumnIndex(headers, "last name", "lastname", "surname");
		int firstNameCol = findColumnIndex(headers, "first name", "firstname", "given name");
		int middleNameCol = findColumnIndex(headers, "middle name", "middlename");
		int fullNameCol = findColumnIndex(headers, "student name", "student", "name");
		int dobCol = findColumnIndex(headers, "date of birth", "dob", "birth date", "birthdate");
		int studentEmailCol = findColumnIndex(headers, "student email", "email address", "email");
		int studentPhoneCol = findColumnIndex(headers, "student phone", "phone", "student phone number",
				"phone number");
		int contactsCol = findColumnIndex(headers, "contacts", "guardians / contacts", "guardians",
				"emergency contacts");
		int legacyParentEmailCol = findColumnIndex(headers, "parent email", "guardian email", "parent email address");
		int legacyParentPhoneCol = findColumnIndex(headers, "parent phone", "guardian phone", "parent phone number");

		// Any remaining column that isn't a known metadata or summary column is treated as an assignment.
		for (int i = 0; i < headers.size(); i++) {
			String h = headers.get(i).trim();
			if (h.isEmpty() || i == idCol || i == lastNameCol || i == firstNameCol || i == middleNameCol
					|| i == fullNameCol || i == dobCol || i == studentEmailCol || i == studentPhoneCol
					|| i == contactsCol || i == legacyParentEmailCol || i == legacyParentPhoneCol) {
				continue;
			}
			String lower = h.toLowerCase();
			// Skip LMS/gradebook summary columns so they don't get imported as fake assignments.
			if (lower.equals("username") || lower.equals("email address") || lower.equals("email")
					|| lower.equals("end-of-line indicator") || lower.equals("end of line indicator")
					|| lower.equals("#") || lower.equals("overall grade") || lower.equals("overall points")
					|| lower.equals("weighted grade") || lower.equals("adjusted final grade numerator")
					|| lower.equals("adjusted final grade denominator") || lower.equals("final grade (%)")) {
				continue;
			}
			// Strip suffixes like " Points Grade" (Brightspace) or " (20 pts, w=1)" (PowerSchool)
			// so re-importing an exported file matches the original assignment title.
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
		List<String> notices = new ArrayList<>();

		for (int r = 1; r < rows.size(); r++) {
			List<String> row = rows.get(r);
			if (isRowBlank(row)) {
				continue;
			}

			String idVal = idCol >= 0 && idCol < row.size() ? cleanBrightspaceHash(row.get(idCol)) : "";
			String lastVal = lastNameCol >= 0 && lastNameCol < row.size() ? stripStrayCommas(row.get(lastNameCol)) : "";
			String firstVal = firstNameCol >= 0 && firstNameCol < row.size() ? stripStrayCommas(row.get(firstNameCol))
					: "";
			String middleVal = middleNameCol >= 0 && middleNameCol < row.size()
					? stripStrayCommas(row.get(middleNameCol))
					: "";
			String rawDob = dobCol >= 0 && dobCol < row.size() ? row.get(dobCol).trim() : "";
			ParsedDate dobParsed = parseIsoDateOrDefaultToday(rawDob);
			String rawEmail = studentEmailCol >= 0 && studentEmailCol < row.size() ? row.get(studentEmailCol).trim()
					: "";
			String stuPhoneVal = studentPhoneCol >= 0 && studentPhoneCol < row.size() ? row.get(studentPhoneCol).trim()
					: "";

			List<ContactPerson> parsedContacts = new ArrayList<>();
			if (contactsCol >= 0 && contactsCol < row.size()) {
				parsedContacts.addAll(parseContactsField(row.get(contactsCol), notices));
			}

			// Support older CSVs that put parent/guardian email or phone in separate columns.
			String legEmail = legacyParentEmailCol >= 0 && legacyParentEmailCol < row.size()
					? row.get(legacyParentEmailCol).trim()
					: "";
			String legPhone = legacyParentPhoneCol >= 0 && legacyParentPhoneCol < row.size()
					? row.get(legacyParentPhoneCol).trim()
					: "";
			if (!legEmail.isEmpty() || !legPhone.isEmpty()) {
				try {
					parsedContacts
							.add(new ContactPerson("Parent/Guardian", ContactPerson.ROLE_PARENT, legEmail, legPhone));
				} catch (IllegalArgumentException ex) {
					String warn = "Skipped invalid parent/guardian contact: " + ex.getMessage();
					notices.add(warn);
					addWarning(warn);
				}
			}

			// Split a combined full name column if first or last name is missing.
			if ((firstVal.isEmpty() || lastVal.isEmpty()) && fullNameCol >= 0 && fullNameCol < row.size()) {
				String[] parsed = parseFullName(row.get(fullNameCol));
				if (firstVal.isEmpty())
					firstVal = parsed[0];
				if (middleVal.isEmpty())
					middleVal = parsed[1];
				if (lastVal.isEmpty())
					lastVal = parsed[2];
			}

			String stuEmailVal = resolveCsvEmailOrWarn(rawEmail, firstVal, lastVal, idVal, notices);
			// Fall back to matching by email if the CSV row didn't provide a student ID.
			Optional<Student> existingStudent = idVal.isEmpty() ? findStudentByEmail(stuEmailVal)
					: findStudentById(idVal);
			Student targetStudent;

			if (existingStudent.isPresent() && !overrideExisting) {
				targetStudent = existingStudent.get();
				mergeStudentDetails(targetStudent, firstVal, middleVal, lastVal, dobParsed.date, stuEmailVal,
						stuPhoneVal, parsedContacts);
				mergedStudents++;
			} else {
				if (firstVal.isEmpty())
					firstVal = "Student";
				if (lastVal.isEmpty())
					lastVal = "Unknown";
				if (idVal.isEmpty()) {
					idVal = existingStudent.isPresent() ? existingStudent.get().getStudentId()
							: "ID-" + (1000 + students.size() + processedStudents + 1);
				}
				if (existingStudent.isPresent()) {
					targetStudent = existingStudent.get();
					mergeStudentDetails(targetStudent, firstVal, middleVal, lastVal, dobParsed.date, stuEmailVal,
							stuPhoneVal, parsedContacts);
				} else {
					List<ContactPerson> effectiveContacts = new ArrayList<>(parsedContacts);
					// Add a placeholder contact for minor students so they have a contact on file instead of failing.
					if (Student.requiresContactForAge(dobParsed.date) && effectiveContacts.isEmpty()) {
						effectiveContacts.add(new ContactPerson("Parent/Guardian", ContactPerson.ROLE_PARENT,
								"guardian@school.edu", ""));
						String warn = "Added default contact for minor student " + idVal
								+ " (ages 0–17 require a contact).";
						notices.add(warn);
						addWarning(warn);
					}
					targetStudent = new Student(firstVal, middleVal, lastVal, idVal, dobParsed.date, stuEmailVal,
							stuPhoneVal, effectiveContacts);
					for (Assignment a : assignments) {
						targetStudent.getOrCreateScore(a.getId());
					}
					students.add(targetStudent);
				}
			}

			collectBirthdayWarning(targetStudent, dobParsed.warning, notices);
			for (Map.Entry<Integer, String> entry : assignmentColumnMap.entrySet()) {
				if (entry.getKey() < row.size()) {
					applyScoreCellToStudent(targetStudent, entry.getValue(), row.get(entry.getKey()).trim());
				}
			}
			processedStudents++;
		}

		String baseSummary = overrideExisting
				? "Overrode gradebook with " + processedStudents + " student row(s) from " + file.getName() + "."
				: "Processed " + processedStudents + " student row(s) (" + mergedStudents + " merged by ID/email) from "
						+ file.getName() + ".";
		if (notices.isEmpty()) {
			return baseSummary;
		}
		return baseSummary + " Notices: " + String.join(" | ", notices);
	}

	/**
	 * Imports a single student's profile, contacts, and assignment scores from a CSV file
	 * (supporting PowerSchool, Brightspace, and Google Classroom formats).
	 * Merges into the existing student record if matched by ID or email; otherwise adds a new student.
	 *
	 * @param file CSV file containing one student's row.
	 * @return summary message describing the imported/merged student and any notices.
	 * @throws IOException if the file cannot be read or is empty.
	 */
	public String importSingleStudentCsv(File file) throws IOException {
		// Delegate to importCsv with overrideExisting=false so all platform headers,
		// contact merging, and score parsing rules stay consistent.
		String summary = importCsv(file, false);
		return "Single student import complete. " + summary;
	}

	/**
	 * Formats a student's overall mark into a filename-safe string (for example "89.50"
	 * or "N_A" when no graded marks exist yet).
	 *
	 * @param student student whose overall percentage is formatted.
	 * @return filename-safe mark string.
	 */
	public String formatMarkForFilename(Student student) {
		if (student == null) {
			return "N_A";
		}
		Double overall = student.getOverallPercentage(categories, assignments);
		if (overall == null) {
			return "N_A";
		}
		return String.format(Locale.ROOT, "%.2f", overall);
	}

	/**
	 * Exports a single student's profile, contacts, all assignment marks, and overall
	 * percentage to a CSV file in the specified platform format.
	 *
	 * @param file    destination CSV file.
	 * @param format  target platform format (PowerSchool, Brightspace, or Google Classroom).
	 * @param student student to export.
	 * @throws IOException if writing to the file fails.
	 */
	public void exportSingleStudentCsv(File file, String format, Student student) throws IOException {
		clearWarnings();
		if (student == null) {
			addWarning("No student selected for single-student export; nothing was written.");
			return;
		}
		String activeFormat = normalizeExportFormat(format);

		try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
			List<String> header = new ArrayList<>();
			// Build the header row to match the chosen platform's expected column layout.
			if (FORMAT_BRIGHTSPACE.equals(activeFormat)) {
				header.addAll(Arrays.asList("OrgDefinedID", "Username", "Last Name", "First Name", "Date of Birth",
						"Student Email", "Student Phone", "Contacts"));
				for (Assignment a : assignments) {
					header.add(a.getTitle() + " Points Grade");
				}
				header.add("Weighted Grade");
				header.add("End-of-Line Indicator");
			} else if (FORMAT_GOOGLE_CLASSROOM.equals(activeFormat)) {
				header.addAll(Arrays.asList("Last Name", "First Name", "Email Address", "Date of Birth",
						"Student Phone", "Contacts"));
				for (Assignment a : assignments) {
					header.add(a.getTitle());
				}
				header.add("Overall Grade (%)");
			} else {
				header.addAll(Arrays.asList("Student ID", "Last Name", "First Name", "Middle Name", "Date of Birth",
						"Student Email", "Student Phone", "Contacts"));
				for (Assignment a : assignments) {
					header.add(a.getTitle() + " (" + formatNum(a.getRawTotal()) + " pts, w="
							+ formatNum(a.getWeightMultiplier()) + ")");
				}
				header.add("Final Grade (%)");
			}
			writer.write(joinCsvLine(header));
			writer.newLine();

			List<String> row = new ArrayList<>();
			Double overall = student.getOverallPercentage(categories, assignments);
			String overallStr = overall == null ? "" : String.format("%.2f", overall);
			String dobStr = student.getDateOfBirth() == null ? LocalDate.now().toString()
					: student.getDateOfBirth().toString();
			String contactsStr = formatContactsForCsv(student.getContacts());

			if (FORMAT_BRIGHTSPACE.equals(activeFormat)) {
				// Brightspace expects blank for ungraded/excluded scores and "#" at the end of each row.
				row.addAll(Arrays.asList(student.getStudentId(), buildUsername(student), student.getLastName(),
						student.getFirstName(), dobStr, student.getStudentEmail(), student.getStudentPhone(),
						contactsStr));
				for (Assignment a : assignments) {
					ScoreEntry se = student.getScore(a.getId());
					row.add((se == null || se.isExcluded()) ? "" : formatNum(se.getRawEarned()));
				}
				row.add(overallStr);
				row.add("#");
			} else if (FORMAT_GOOGLE_CLASSROOM.equals(activeFormat)) {
				row.addAll(Arrays.asList(student.getLastName(), student.getFirstName(), resolveStudentEmail(student),
						dobStr, student.getStudentPhone(), contactsStr));
				for (Assignment a : assignments) {
					ScoreEntry se = student.getScore(a.getId());
					row.add((se == null || se.isExcluded()) ? "" : formatNum(se.getRawEarned()));
				}
				row.add(overallStr);
			} else {
				// PowerSchool uses "EX" to represent an excused/excluded mark.
				row.addAll(Arrays.asList(student.getStudentId(), student.getLastName(), student.getFirstName(),
						student.getMiddleName(), dobStr, student.getStudentEmail(), student.getStudentPhone(),
						contactsStr));
				for (Assignment a : assignments) {
					ScoreEntry se = student.getScore(a.getId());
					row.add((se == null || se.isExcluded()) ? "EX" : formatNum(se.getRawEarned()));
				}
				row.add(overallStr);
			}
			writer.write(joinCsvLine(row));
			writer.newLine();
		}
	}

	/**
	 * Exports every student in the gradebook to their own individual CSV file inside
	 * the chosen directory, using the single selected platform format and naming
	 * each file {@code <studentId>.csv}.
	 *
	 * @param directory target folder where each student's CSV file will be saved.
	 * @param format    target platform format (PowerSchool, Brightspace, or Google Classroom).
	 * @return list of all generated CSV File objects.
	 * @throws IOException if the directory is invalid or writing any file fails.
	 */
	public List<File> exportAllStudentsIndividuallyById(File directory, String format) throws IOException {
		clearWarnings();
		if (directory == null || !directory.isDirectory()) {
			throw new IOException("Target directory is invalid or does not exist.");
		}

		String activeFormat = normalizeExportFormat(format);
		List<File> exportedFiles = new ArrayList<>();

		for (Student student : students) {
			if (student == null) {
				continue;
			}
			// Strip characters that are unsafe in filenames while preserving the student ID.
			String safeId = student.getStudentId() == null ? "student"
					: student.getStudentId().trim().replaceAll("[^a-zA-Z0-9._-]+", "_");
			if (safeId.isEmpty()) {
				safeId = "student";
			}

			File outFile = new File(directory, safeId + ".csv");
			exportSingleStudentCsv(outFile, activeFormat, student);
			exportedFiles.add(outFile);
		}
		return exportedFiles;
	}

	/**
	 * Exports a single assignment's scores and student info to a CSV file in the
	 * requested format (PowerSchool, Brightspace, or Google Classroom).
	 *
	 * @param file       destination CSV file.
	 * @param format     target platform format name.
	 * @param assignment assignment to export.
	 * @throws IOException if writing to the file fails.
	 */
	public void exportSingleAssignmentCsv(File file, String format, Assignment assignment) throws IOException {
		clearWarnings();
		if (assignment == null) {
			addWarning("No assignment selected for single-assignment export; nothing was written.");
			return;
		}
		String activeFormat = normalizeExportFormat(format);

		try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
			List<String> header = new ArrayList<>();
			// Each platform uses slightly different column names for student info and assignment scores.
			if (FORMAT_BRIGHTSPACE.equals(activeFormat)) {
				header.addAll(Arrays.asList("OrgDefinedID", "Username", "Last Name", "First Name", "Date of Birth",
						"Student Email", "Student Phone", "Contacts", assignment.getTitle() + " Points Grade",
						"End-of-Line Indicator"));
			} else if (FORMAT_GOOGLE_CLASSROOM.equals(activeFormat)) {
				header.addAll(Arrays.asList("Last Name", "First Name", "Email Address", "Date of Birth",
						"Student Phone", "Contacts", assignment.getTitle()));
			} else {
				header.addAll(Arrays.asList("Student ID", "Last Name", "First Name", "Middle Name", "Date of Birth",
						"Student Email", "Student Phone", "Contacts",
						assignment.getTitle() + " (" + formatNum(assignment.getRawTotal()) + " pts, w="
								+ formatNum(assignment.getWeightMultiplier()) + ")"));
			}
			writer.write(joinCsvLine(header));
			writer.newLine();

			for (Student s : students) {
				List<String> row = new ArrayList<>();
				ScoreEntry se = s.getScore(assignment.getId());
				boolean isExcluded = (se == null || se.isExcluded());
				String dobStr = s.getDateOfBirth() == null ? LocalDate.now().toString() : s.getDateOfBirth().toString();
				String contactsStr = formatContactsForCsv(s.getContacts());

				if (FORMAT_BRIGHTSPACE.equals(activeFormat)) {
					// Brightspace expects blank for ungraded/excluded scores and "#" at the end of each row.
					row.addAll(Arrays.asList(s.getStudentId(), buildUsername(s), s.getLastName(), s.getFirstName(),
							dobStr, s.getStudentEmail(), s.getStudentPhone(), contactsStr,
							isExcluded ? "" : formatNum(se.getRawEarned()), "#"));
				} else if (FORMAT_GOOGLE_CLASSROOM.equals(activeFormat)) {
					row.addAll(Arrays.asList(s.getLastName(), s.getFirstName(), resolveStudentEmail(s), dobStr,
							s.getStudentPhone(), contactsStr, isExcluded ? "" : formatNum(se.getRawEarned())));
				} else {
					// PowerSchool uses "EX" to represent an excused/excluded mark.
					row.addAll(Arrays.asList(s.getStudentId(), s.getLastName(), s.getFirstName(), s.getMiddleName(),
							dobStr, s.getStudentEmail(), s.getStudentPhone(), contactsStr,
							isExcluded ? "EX" : formatNum(se.getRawEarned())));
				}
				writer.write(joinCsvLine(row));
				writer.newLine();
			}
		}
	}

	/**
	 * Imports scores for a single target assignment from a CSV file, merging existing
	 * students or adding new students found in the file.
	 *
	 * @param file             source CSV file.
	 * @param targetAssignment assignment that should receive the imported scores.
	 * @return summary message of merged/added students and any notices.
	 * @throws IOException if reading the file fails or the CSV is empty.
	 */
	public String importSingleAssignmentCsv(File file, Assignment targetAssignment) throws IOException {
		clearWarnings();
		if (targetAssignment == null) {
			String warn = "No target assignment selected for single-assignment import; no scores were imported.";
			addWarning(warn);
			return warn;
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
		int studentPhoneCol = findColumnIndex(headers, "student phone", "phone", "student phone number",
				"phone number");
		int contactsCol = findColumnIndex(headers, "contacts", "guardians / contacts", "guardians",
				"emergency contacts");
		int legacyParentEmailCol = findColumnIndex(headers, "parent email", "guardian email", "parent email address");
		int legacyParentPhoneCol = findColumnIndex(headers, "parent phone", "guardian phone", "parent phone number");
		int scoreCol = findAssignmentScoreColumn(headers, targetAssignment.getTitle(), idCol, lastNameCol, firstNameCol,
				middleNameCol, fullNameCol, dobCol, studentEmailCol, studentPhoneCol, contactsCol, legacyParentEmailCol,
				legacyParentPhoneCol);

		int updatedExisting = 0, addedNew = 0;
		List<String> notices = new ArrayList<>();

		for (int r = 1; r < rows.size(); r++) {
			List<String> row = rows.get(r);
			if (isRowBlank(row)) {
				continue;
			}
			String idVal = idCol >= 0 && idCol < row.size() ? cleanBrightspaceHash(row.get(idCol)) : "";
			String lastVal = lastNameCol >= 0 && lastNameCol < row.size() ? stripStrayCommas(row.get(lastNameCol)) : "";
			String firstVal = firstNameCol >= 0 && firstNameCol < row.size() ? stripStrayCommas(row.get(firstNameCol))
					: "";
			String middleVal = middleNameCol >= 0 && middleNameCol < row.size()
					? stripStrayCommas(row.get(middleNameCol))
					: "";
			String rawDob = dobCol >= 0 && dobCol < row.size() ? row.get(dobCol).trim() : "";
			ParsedDate dobParsed = parseIsoDateOrDefaultToday(rawDob);
			String rawEmail = studentEmailCol >= 0 && studentEmailCol < row.size() ? row.get(studentEmailCol).trim()
					: "";
			String stuPhoneVal = studentPhoneCol >= 0 && studentPhoneCol < row.size() ? row.get(studentPhoneCol).trim()
					: "";

			List<ContactPerson> parsedContacts = new ArrayList<>();
			if (contactsCol >= 0 && contactsCol < row.size()) {
				parsedContacts.addAll(parseContactsField(row.get(contactsCol), notices));
			}

			String legEmail = legacyParentEmailCol >= 0 && legacyParentEmailCol < row.size()
					? row.get(legacyParentEmailCol).trim()
					: "";
			String legPhone = legacyParentPhoneCol >= 0 && legacyParentPhoneCol < row.size()
					? row.get(legacyParentPhoneCol).trim()
					: "";
			if (!legEmail.isEmpty() || !legPhone.isEmpty()) {
				try {
					parsedContacts
							.add(new ContactPerson("Parent/Guardian", ContactPerson.ROLE_PARENT, legEmail, legPhone));
				} catch (IllegalArgumentException ex) {
					String warn = "Skipped invalid parent/guardian contact: " + ex.getMessage();
					notices.add(warn);
					addWarning(warn);
				}
			}

			if ((firstVal.isEmpty() || lastVal.isEmpty()) && fullNameCol >= 0 && fullNameCol < row.size()) {
				String[] parsed = parseFullName(row.get(fullNameCol));
				if (firstVal.isEmpty())
					firstVal = parsed[0];
				if (middleVal.isEmpty())
					middleVal = parsed[1];
				if (lastVal.isEmpty())
					lastVal = parsed[2];
			}

			String stuEmailVal = resolveCsvEmailOrWarn(rawEmail, firstVal, lastVal, idVal, notices);
			Optional<Student> existingStudent = idVal.isEmpty() ? findStudentByEmail(stuEmailVal)
					: findStudentById(idVal);
			Student targetStudent;

			if (existingStudent.isPresent()) {
				targetStudent = existingStudent.get();
				mergeStudentDetails(targetStudent, firstVal, middleVal, lastVal, dobParsed.date, stuEmailVal,
						stuPhoneVal, parsedContacts);
				updatedExisting++;
			} else {
				String safeFirst = firstVal.isEmpty() ? "Student" : firstVal;
				String safeLast = lastVal.isEmpty() ? "Unknown" : lastVal;
				String safeId = idVal.isEmpty() ? "ID-" + (1000 + students.size() + addedNew + 1) : idVal;
				List<ContactPerson> effectiveContacts = new ArrayList<>(parsedContacts);
				if (Student.requiresContactForAge(dobParsed.date) && effectiveContacts.isEmpty()) {
					effectiveContacts.add(
							new ContactPerson("Parent/Guardian", ContactPerson.ROLE_PARENT, "guardian@school.edu", ""));
					String warn = "Added default contact for minor student " + safeId
							+ " (ages 0–17 require a contact).";
					notices.add(warn);
					addWarning(warn);
				}
				targetStudent = new Student(safeFirst, middleVal, safeLast, safeId, dobParsed.date, stuEmailVal,
						stuPhoneVal, effectiveContacts);
				for (Assignment a : assignments) {
					targetStudent.getOrCreateScore(a.getId());
				}
				students.add(targetStudent);
				addedNew++;
			}

			collectBirthdayWarning(targetStudent, dobParsed.warning, notices);
			if (scoreCol >= 0 && scoreCol < row.size()) {
				applyScoreCellToStudent(targetStudent, targetAssignment.getId(), row.get(scoreCol).trim());
			}
		}

		String baseSummary = "Single assignment \"" + targetAssignment.getTitle() + "\" imported from " + file.getName()
				+ " (" + updatedExisting + " existing student(s) merged, " + addedNew + " new student(s) added).";
		if (notices.isEmpty()) {
			return baseSummary;
		}
		return baseSummary + " Notices: " + String.join(" | ", notices);
	}

	/**
	 * Exports the entire gradebook (students, contacts, all assignment scores, and
	 * overall percentage) to a CSV file in the chosen platform format.
	 *
	 * @param file   destination CSV file.
	 * @param format target platform format (PowerSchool, Brightspace, or Google Classroom).
	 * @throws IOException if writing to the file fails.
	 */
	public void exportCsv(File file, String format) throws IOException {
		String activeFormat = normalizeExportFormat(format);

		try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
			List<String> header = new ArrayList<>();
			// Build the header row to match the chosen platform's expected column layout.
			if (FORMAT_BRIGHTSPACE.equals(activeFormat)) {
				header.addAll(Arrays.asList("OrgDefinedID", "Username", "Last Name", "First Name", "Date of Birth",
						"Student Email", "Student Phone", "Contacts"));
				for (Assignment a : assignments) {
					header.add(a.getTitle() + " Points Grade");
				}
				header.add("Weighted Grade");
				header.add("End-of-Line Indicator");
			} else if (FORMAT_GOOGLE_CLASSROOM.equals(activeFormat)) {
				header.addAll(Arrays.asList("Last Name", "First Name", "Email Address", "Date of Birth",
						"Student Phone", "Contacts"));
				for (Assignment a : assignments) {
					header.add(a.getTitle());
				}
				header.add("Overall Grade (%)");
			} else {
				header.addAll(Arrays.asList("Student ID", "Last Name", "First Name", "Middle Name", "Date of Birth",
						"Student Email", "Student Phone", "Contacts"));
				for (Assignment a : assignments) {
					header.add(a.getTitle() + " (" + formatNum(a.getRawTotal()) + " pts, w="
							+ formatNum(a.getWeightMultiplier()) + ")");
				}
				header.add("Final Grade (%)");
			}
			writer.write(joinCsvLine(header));
			writer.newLine();

			for (Student s : students) {
				List<String> row = new ArrayList<>();
				Double overall = s.getOverallPercentage(categories, assignments);
				String overallStr = overall == null ? "" : String.format("%.2f", overall);
				String dobStr = s.getDateOfBirth() == null ? LocalDate.now().toString() : s.getDateOfBirth().toString();
				String contactsStr = formatContactsForCsv(s.getContacts());

				if (FORMAT_BRIGHTSPACE.equals(activeFormat)) {
					row.addAll(Arrays.asList(s.getStudentId(), buildUsername(s), s.getLastName(), s.getFirstName(),
							dobStr, s.getStudentEmail(), s.getStudentPhone(), contactsStr));
					for (Assignment a : assignments) {
						ScoreEntry se = s.getScore(a.getId());
						row.add((se == null || se.isExcluded()) ? "" : formatNum(se.getRawEarned()));
					}
					row.add(overallStr);
					row.add("#");
				} else if (FORMAT_GOOGLE_CLASSROOM.equals(activeFormat)) {
					row.addAll(Arrays.asList(s.getLastName(), s.getFirstName(), resolveStudentEmail(s), dobStr,
							s.getStudentPhone(), contactsStr));
					for (Assignment a : assignments) {
						ScoreEntry se = s.getScore(a.getId());
						row.add((se == null || se.isExcluded()) ? "" : formatNum(se.getRawEarned()));
					}
					row.add(overallStr);
				} else {
					row.addAll(Arrays.asList(s.getStudentId(), s.getLastName(), s.getFirstName(), s.getMiddleName(),
							dobStr, s.getStudentEmail(), s.getStudentPhone(), contactsStr));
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
	 * Formats a student's contact list into a single text cell for CSV export,
	 * separating multiple contacts with " ; " and marking emails with &lt;...&gt; and phones with |.
	 *
	 * @param contacts list of contacts to format.
	 * @return formatted single-cell string, or empty string if there are no contacts.
	 */
	private String formatContactsForCsv(List<ContactPerson> contacts) {
		if (contacts == null || contacts.isEmpty()) {
			return "";
		}
		// Pack multiple contacts into one CSV cell using distinct delimiters so parseContactsField
		// can reliably split contacts, roles, names, emails, and phone numbers back apart.
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < contacts.size(); i++) {
			ContactPerson c = contacts.get(i);
			if (i > 0)
				sb.append(" ; ");
			sb.append(c.getRole()).append(": ").append(c.getName());
			if (!c.getEmail().isEmpty())
				sb.append(" <").append(c.getEmail()).append(">");
			if (!c.getPhone().isEmpty())
				sb.append(" | ").append(c.getPhone());
		}
		return sb.toString();
	}

	/**
	 * Parses a semicolon-separated contacts cell from CSV back into ContactPerson objects,
	 * recording warnings for invalid entries instead of throwing an exception.
	 *
	 * @param rawField raw contacts cell text.
	 * @param notices  list collecting warning messages for skipped entries.
	 * @return list of valid ContactPerson objects parsed from the cell.
	 */
	private List<ContactPerson> parseContactsField(String rawField, List<String> notices) {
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
				parsed.add(new ContactPerson(name, role, email, phone));
			} catch (IllegalArgumentException ex) {
				String warn = "Skipped contact \"" + token.trim() + "\": " + ex.getMessage();
				if (notices != null) {
					notices.add(warn);
				}
				addWarning(warn);
			}
		}
		return parsed;
	}

	/**
	 * Parses a strict YYYY-MM-DD birth date string, falling back to today's date with a
	 * warning message if the string is blank, malformed, or in the future.
	 *
	 * @param raw raw date string from CSV.
	 * @return ParsedDate containing the resolved LocalDate and any warning message.
	 */
	private ParsedDate parseIsoDateOrDefaultToday(String raw) {
		LocalDate today = LocalDate.now();
		String trimmed = raw == null ? "" : raw.trim();
		if (trimmed.isEmpty()) {
			return new ParsedDate(today, "Birthday is mandatory and was blank; set to today (" + today + ").");
		}
		// Require 4-digit year, 2-digit month, and 2-digit day so ambiguous dates like 01/02/2026 are flagged.
		if (!trimmed.matches("\\d{4}-\\d{2}-\\d{2}")) {
			return new ParsedDate(today,
					"Birthday \"" + trimmed + "\" is not in YYYY-MM-DD format; set to today (" + today + ").");
		}
		try {
			LocalDate parsed = LocalDate.parse(trimmed, STRICT_ISO_DATE);
			if (parsed.isAfter(today)) {
				return new ParsedDate(today, "Birthday cannot be in the future; set to today (" + today + ").");
			}
			return new ParsedDate(parsed, "");
		} catch (DateTimeParseException ex) {
			return new ParsedDate(today,
					"Birthday \"" + trimmed + "\" is not a valid YYYY-MM-DD date; set to today (" + today + ").");
		}
	}

	/**
	 * Small helper container holding a parsed birth date and any adjustment warning
	 * produced during CSV date validation.
	 */
	private static final class ParsedDate {
		/** Resolved birth date (or today's date if parsing failed or was out of range). */
		final LocalDate date;

		/** Warning message describing why the birth date was adjusted, or empty if valid. */
		final String warning;

		/**
		 * Creates a new `ParsedDate` container.
		 *
		 * @param date resolved `LocalDate` value.
		 * @param warning warning message if the date had to be defaulted or adjusted.
		 */
		ParsedDate(LocalDate date, String warning) {
			this.date = date;
			this.warning = warning;
		}
	}

	/**
	 * Splits a full name string (either "Last, First Middle" or "First Middle Last") into
	 * a 3-element array {firstName, middleName, lastName}.
	 *
	 * @param rawFullName combined name text.
	 * @return array of {firstName, middleName, lastName}.
	 */
	private String[] parseFullName(String rawFullName) {
		if (rawFullName == null || rawFullName.trim().isEmpty()) {
			return new String[] { "", "", "" };
		}
		String trimmed = rawFullName.trim();
		// Handle "Last, First Middle" first since a comma makes the surname unambiguous.
		if (trimmed.contains(",")) {
			String[] commaParts = trimmed.split(",", 2);
			String last = stripStrayCommas(commaParts[0]);
			String remainder = commaParts.length > 1 ? stripStrayCommas(commaParts[1]) : "";
			if (remainder.isEmpty()) {
				return new String[] { last, "", last };
			}
			String[] givenParts = remainder.split("\\s+");
			if (givenParts.length == 1) {
				return new String[] { stripStrayCommas(givenParts[0]), "", last };
			}
			return new String[] { stripStrayCommas(givenParts[0]),
					stripStrayCommas(String.join(" ", Arrays.copyOfRange(givenParts, 1, givenParts.length))), last };
		}
		String[] parts = trimmed.split("\\s+");
		if (parts.length == 1) {
			String single = stripStrayCommas(parts[0]);
			return new String[] { single, "", single };
		}
		if (parts.length == 2) {
			return new String[] { stripStrayCommas(parts[0]), "", stripStrayCommas(parts[1]) };
		}
		// Treat extra middle tokens as the middle name and the final token as the last name.
		return new String[] { stripStrayCommas(parts[0]), stripStrayCommas(parts[1]),
				stripStrayCommas(parts[parts.length - 1]) };
	}

	/**
	 * Replaces stray commas with spaces and collapses repeated whitespace in a name field.
	 *
	 * @param token raw name piece.
	 * @return cleaned string.
	 */
	private String stripStrayCommas(String token) {
		return token == null ? "" : token.replace(",", " ").replaceAll("\\s+", " ").trim();
	}

	/**
	 * Updates an existing student with non-blank imported fields and merges incoming contacts,
	 * recording a warning if a minor ends up with no contacts.
	 *
	 * @param existing         existing student record to update.
	 * @param firstVal         imported first name.
	 * @param middleVal        imported middle name.
	 * @param lastVal          imported last name.
	 * @param dobVal           imported birth date.
	 * @param stuEmailVal      imported student email.
	 * @param stuPhoneVal      imported student phone.
	 * @param importedContacts contacts parsed from the CSV row.
	 */
	private void mergeStudentDetails(Student existing, String firstVal, String middleVal, String lastVal,
			LocalDate dobVal, String stuEmailVal, String stuPhoneVal, List<ContactPerson> importedContacts) {
		// Avoid overwriting a real name with placeholder defaults ("Student" / "Unknown").
		if (firstVal != null && !firstVal.isEmpty() && !firstVal.equalsIgnoreCase("Student")) {
			existing.setFirstName(firstVal);
		}
		if (middleVal != null && !middleVal.isEmpty()) {
			existing.setMiddleName(middleVal);
		}
		if (lastVal != null && !lastVal.isEmpty() && !lastVal.equalsIgnoreCase("Unknown")) {
			existing.setLastName(lastVal);
		}

		// Preview the combined contact list first so we can warn if a minor lacks contacts.
		LocalDate effectiveDob = dobVal != null ? dobVal : existing.getDateOfBirth();
		List<ContactPerson> mergedContactPreview = new ArrayList<>(existing.getContacts());
		if (importedContacts != null) {
			for (ContactPerson cp : importedContacts) {
				if (cp != null && !mergedContactPreview.contains(cp)) {
					mergedContactPreview.add(cp);
				}
			}
		}
		if (Student.requiresContactForAge(effectiveDob) && mergedContactPreview.isEmpty()) {
			addWarning("Minor student \"" + existing.getStudentId() + "\" (ages 0–17) has no contact on file.");
		}

		if (dobVal != null) {
			existing.setDateOfBirth(dobVal);
		}
		if (Student.isValidEmail(stuEmailVal)) {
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
	 * Adds an incoming contact to the student if new, or fills in a missing email or phone
	 * if a contact with the same role and name already exists.
	 *
	 * @param student  student receiving the contact.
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
				// Only call updateContact when an existing blank field gains new info.
				if (existing.getEmail().isEmpty() && !incoming.getEmail().isEmpty()
						|| existing.getPhone().isEmpty() && !incoming.getPhone().isEmpty()) {
					student.updateContact(i,
							new ContactPerson(existing.getName(), existing.getRole(), mergedEmail, mergedPhone));
				}
				return;
			}
		}
		if (!currentList.contains(incoming)) {
			student.addContact(incoming);
		}
	}

	/**
	 * Applies a CSV score cell to a student's ScoreEntry for a given assignment, treating
	 * blank or "EX"/"EXC" as excluded and parsing numeric values as raw earned marks.
	 *
	 * @param student  student whose score entry is updated.
	 * @param assignId assignment ID.
	 * @param cell     trimmed text from the CSV score cell.
	 */
	private void applyScoreCellToStudent(Student student, String assignId, String cell) {
		ScoreEntry scoreEntry = student.getOrCreateScore(assignId);
		if (cell.isEmpty() || cell.equalsIgnoreCase("EX") || cell.equalsIgnoreCase("EXC")) {
			scoreEntry.setExcluded(true);
		} else {
			try {
				// Strip "%" in case a spreadsheet or classroom export includes a percent sign.
				double val = Double.parseDouble(cell.replace("%", "").trim());
				scoreEntry.setExcluded(false);
				scoreEntry.setRawEarned(Math.max(0.0, val));
			} catch (NumberFormatException ignored) {
				addWarning("Ignored non-numeric score \"" + cell + "\" for student " + student.getStudentId() + ".");
			}
		}
	}

	/**
	 * Finds the best matching score column index for a single-assignment CSV import, first
	 * matching by assignment title and falling back to the first non-metadata column.
	 *
	 * @param headers      CSV header row.
	 * @param targetTitle  title of the assignment being imported.
	 * @param excludedCols column indices already used for student/contact metadata.
	 * @return matching column index, or -1 if none is found.
	 */
	private int findAssignmentScoreColumn(List<String> headers, String targetTitle, int... excludedCols) {
		String normalizedTarget = targetTitle.trim().toLowerCase();
		// Pass 1: look for a column whose title matches the target assignment (ignoring format suffixes).
		for (int i = 0; i < headers.size(); i++) {
			if (isIndexInArray(i, excludedCols)) {
				continue;
			}
			String cleaned = headers.get(i).trim().replaceAll("(?i)\\s*points grade$", "")
					.replaceAll("\\s*\\([^)]*\\)$", "").trim().toLowerCase();
			if (!cleaned.isEmpty() && cleaned.equals(normalizedTarget)) {
				return i;
			}
		}
		// Pass 2: fallback to the first remaining non-metadata column so generic score CSVs still work.
		for (int i = 0; i < headers.size(); i++) {
			if (isIndexInArray(i, excludedCols)) {
				continue;
			}
			String lower = headers.get(i).trim().toLowerCase();
			if (lower.isEmpty() || lower.equals("username") || lower.equals("end-of-line indicator")
					|| lower.equals("end of line indicator") || lower.equals("#") || lower.equals("overall grade")
					|| lower.equals("overall points") || lower.equals("weighted grade")
					|| lower.equals("final grade (%)")) {
				continue;
			}
			return i;
		}
		return -1;
	}

	/**
	 * Checks whether index is present in excludedCols.
	 *
	 * @param index        column index to test.
	 * @param excludedCols array of excluded column indices.
	 * @return true if index is in excludedCols; false otherwise.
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
	 * Builds a simple Brightspace-style username from the student's first and last name.
	 *
	 * @param s student record.
	 * @return lowercase username without spaces.
	 */
	private String buildUsername(Student s) {
		return (s.getFirstName() + "." + s.getLastName()).toLowerCase().replaceAll("\\s+", "");
	}

	/**
	 * Returns the student's email if valid, or builds a fallback school email from their name.
	 *
	 * @param s student record.
	 * @return valid email address for export.
	 */
	private String resolveStudentEmail(Student s) {
		if (Student.isValidEmail(s.getStudentEmail())) {
			return s.getStudentEmail();
		}
		return (s.getFirstName() + "." + s.getLastName() + "@school.edu").toLowerCase().replaceAll("\\s+", "");
	}

	/**
	 * Finds the index of the first header matching any of the candidate names (case-insensitive).
	 *
	 * @param headers    list of CSV header names.
	 * @param candidates possible header names to match.
	 * @return matching column index, or -1 if not found.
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
	 * Strips a leading "#" prefix that Brightspace sometimes places in front of IDs.
	 *
	 * @param raw raw ID string.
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
	 * Returns true if every cell in a CSV row is null or whitespace-only.
	 *
	 * @param row list of cell values for one CSV row.
	 * @return true if the row is blank; false otherwise.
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
	 * Formats a number as a whole integer when very close to an integer, or with 2 decimal places.
	 *
	 * @param value numeric value to format.
	 * @return clean string representation.
	 */
	private String formatNum(double value) {
		// Avoid printing ".00" on whole numbers like 20 or 1 so exported numbers stay tidy.
		return Math.abs(value - Math.rint(value)) < 1e-9 ? Long.toString(Math.round(value))
				: String.format("%.2f", value);
	}

	/**
	 * Joins a list of fields into one properly quoted RFC-style CSV line.
	 *
	 * @param fields cell strings for one line.
	 * @return CSV-formatted line string.
	 */
	private String joinCsvLine(List<String> fields) {
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < fields.size(); i++) {
			if (i > 0)
				sb.append(',');
			String f = fields.get(i) == null ? "" : fields.get(i);
			// Quote fields containing commas, quotes, or newlines and double any inner quotes
			// so commas inside contact lists or assignment titles don't break CSV columns.
			if (f.contains(",") || f.contains("\"") || f.contains("\n") || f.contains("\r")) {
				sb.append('"').append(f.replace("\"", "\"\"")).append('"');
			} else {
				sb.append(f);
			}
		}
		return sb.toString();
	}

	/**
	 * Reads a CSV file line by line and splits each line into cells while respecting
	 * quoted strings that may contain commas.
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

				// Walk character-by-character instead of using String.split(",") so commas inside quotes stay together.
				for (int i = 0; i < line.length(); i++) {
					char c = line.charAt(i);
					if (inQuotes) {
						if (c == '"') {
							// Two double-quotes inside quotes represent a literal quote character.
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

	/**
	 * Checks whether at least one assignment currently references the given category name
	 * (case-insensitive).
	 *
	 * @param categoryName category name to check.
	 * @return true if one or more assignments belong to this category; false otherwise.
	 */
	public boolean hasAssignmentsInCategory(String categoryName) {
		if (categoryName == null || categoryName.trim().isEmpty()) {
			return false;
		}
		String target = categoryName.trim();
		for (Assignment a : assignments) {
			if (a.getCategoryName() != null && a.getCategoryName().trim().equalsIgnoreCase(target)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Deletes a category if no assignments are linked to it; if assignments still reference
	 * it, records a warning and returns false instead of throwing an exception.
	 *
	 * @param categoryName name of the category to delete.
	 * @return true if the category was removed; false if blank, not found, or still in use.
	 */
	public boolean deleteCategory(String categoryName) {
		if (categoryName == null || categoryName.trim().isEmpty()) {
			addWarning("Category name cannot be empty.");
			return false;
		}
		String target = categoryName.trim();
		List<String> linkedTitles = new ArrayList<>();
		for (Assignment a : assignments) {
			if (a.getCategoryName() != null && a.getCategoryName().trim().equalsIgnoreCase(target)) {
				linkedTitles.add(a.getTitle());
			}
		}
		// Warn and return false instead of throwing so assignments aren't left pointing to a missing category.
		if (!linkedTitles.isEmpty()) {
			addWarning("Cannot delete category \"" + target + "\" because " + linkedTitles.size()
					+ " assignment(s) are linked to it: " + String.join(", ", linkedTitles)
					+ ". Reassign or delete those assignments first.");
			return false;
		}
		return categories.removeIf(c -> c.getName().equalsIgnoreCase(target));
	}

	/**
	 * Moves all assignments from sourceCategoryName to targetCategoryName (creating the
	 * target category with 0.0% weight if needed) and then removes sourceCategoryName.
	 * If inputs are invalid, records a warning and returns 0 instead of throwing an exception.
	 *
	 * @param sourceCategoryName category to remove after moving its assignments.
	 * @param targetCategoryName category that should receive the moved assignments.
	 * @return number of assignments reassigned, or 0 if invalid.
	 */
	public int reassignAndDeleteCategory(String sourceCategoryName, String targetCategoryName) {
		if (sourceCategoryName == null || sourceCategoryName.trim().isEmpty()) {
			addWarning("Source category name cannot be empty.");
			return 0;
		}
		if (targetCategoryName == null || targetCategoryName.trim().isEmpty()) {
			addWarning("Target category name cannot be empty.");
			return 0;
		}

		String source = sourceCategoryName.trim();
		String target = targetCategoryName.trim();
		if (source.equalsIgnoreCase(target)) {
			addWarning("Target category must be different from \"" + source + "\".");
			return 0;
		}

		// Create the destination category if it doesn't exist yet so reassigned work has a valid home.
		if (findCategoryByName(target).isEmpty()) {
			addOrUpdateCategory(target, 0.0);
		}

		int reassignedCount = 0;
		for (Assignment a : assignments) {
			if (a.getCategoryName() != null && a.getCategoryName().trim().equalsIgnoreCase(source)) {
				a.setCategoryName(target);
				reassignedCount++;
			}
		}

		categories.removeIf(c -> c.getName().equalsIgnoreCase(source));
		return reassignedCount;
	}

	/**
	 * Validates and updates an assignment's title, category, raw total marks, and weight
	 * multiplier, creating the category with 0.0% weight if it does not exist yet.
	 * If validation fails, records a warning and returns the unchanged assignment (or null if null).
	 *
	 * @param assignment        assignment object to update.
	 * @param newTitle          updated assignment title.
	 * @param newCategoryName   updated category name.
	 * @param newRawTotal       updated raw total marks (must be greater than 0).
	 * @param newWeightMultiplier updated weight multiplier (cannot be negative).
	 * @return the updated Assignment object, or the original/null if validation failed.
	 */
	public Assignment updateAssignment(Assignment assignment, String newTitle, String newCategoryName,
			double newRawTotal, double newWeightMultiplier) {
		if (assignment == null) {
			addWarning("Assignment cannot be null.");
			return null;
		}
		if (newTitle == null || newTitle.trim().isEmpty()) {
			addWarning("Assignment title cannot be empty.");
			return assignment;
		}
		if (newCategoryName == null || newCategoryName.trim().isEmpty()) {
			addWarning("Category name cannot be empty.");
			return assignment;
		}
		// Reject zero, negative, or non-finite totals since dividing by rawTotal would break percentages.
		if (newRawTotal <= 0.0 || Double.isNaN(newRawTotal) || Double.isInfinite(newRawTotal)) {
			addWarning("Raw total marks must be greater than 0.");
			return assignment;
		}
		if (newWeightMultiplier < 0.0 || Double.isNaN(newWeightMultiplier) || Double.isInfinite(newWeightMultiplier)) {
			addWarning("Weight multiplier cannot be negative.");
			return assignment;
		}

		String cleanCategory = newCategoryName.trim();
		if (findCategoryByName(cleanCategory).isEmpty()) {
			addOrUpdateCategory(cleanCategory, 0.0);
		}

		assignment.setTitle(newTitle.trim());
		assignment.setCategoryName(cleanCategory);
		assignment.setRawTotal(newRawTotal);
		assignment.setWeightMultiplier(newWeightMultiplier);
		return assignment;
	}
}
