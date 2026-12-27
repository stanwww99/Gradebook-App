
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Core classroom gradebook model managing categories, assignments, students,
 * weighted point calculations, class mean/median statistics, and score sorting.
 *
 * @author ICS4U Gradebook System
 * @version 1.0
 */
public class GradebookModel {

    private String courseTitle;
    private final Map<String, CategoryWeight> categories = new LinkedHashMap<>();
    private final List<Assignment> assignments = new ArrayList<>();
    private final List<Student> students = new ArrayList<>();
    private String activeSortAssignmentId;
    private boolean sortDescending = true;

    /**
     * Creates a gradebook with default ICS4U-style categories totaling 100%.
     *
     * @param courseTitle the title of the class/course
     */
    public GradebookModel(String courseTitle) {
        this.courseTitle = (courseTitle == null || courseTitle.isBlank()) ? "ICS4U Computer Science" : courseTitle.trim();
        addOrUpdateCategory("Knowledge", 25.0);
        addOrUpdateCategory("Thinking", 25.0);
        addOrUpdateCategory("Application", 25.0);
        addOrUpdateCategory("Communication", 25.0);
    }

    /**
     * Returns the course title.
     *
     * @return course title
     */
    public String getCourseTitle() {
        return courseTitle;
    }

    /**
     * Updates the course title.
     *
     * @param courseTitle new course title
     */
    public void setCourseTitle(String courseTitle) {
        if (courseTitle != null && !courseTitle.isBlank()) {
            this.courseTitle = courseTitle.trim();
        }
    }

    /**
     * Adds or updates a grading category and its percentage weight.
     *
     * @param categoryName     category name
     * @param weightPercentage category weight percentage
     */
    public void addOrUpdateCategory(String categoryName, double weightPercentage) {
        CategoryWeight cw = new CategoryWeight(categoryName, weightPercentage);
        categories.put(cw.getName().toLowerCase(), cw);
    }

    /**
     * Returns all registered categories in insertion order.
     *
     * @return list of category weights
     */
    public List<CategoryWeight> getCategories() {
        return new ArrayList<>(categories.values());
    }

    /**
     * Finds a category by name (case-insensitive).
     *
     * @param name category name
     * @return optional category weight
     */
    public Optional<CategoryWeight> findCategory(String name) {
        if (name == null) return Optional.empty();
        return Optional.ofNullable(categories.get(name.trim().toLowerCase()));
    }

    /**
     * Adds a new assignment to the gradebook.
     *
     * @param assignment assignment to add
     */
    public void addAssignment(Assignment assignment) {
        assignments.removeIf(a -> a.getId().equals(assignment.getId()));
        assignments.add(assignment);
    }

    /**
     * Returns an unmodifiable list of assignments.
     *
     * @return list of assignments
     */
    public List<Assignment> getAssignments() {
        return Collections.unmodifiableList(assignments);
    }

    /**
     * Finds an assignment by ID.
     *
     * @param assignmentId assignment ID
     * @return optional assignment
     */
    public Optional<Assignment> findAssignmentById(String assignmentId) {
        return assignments.stream().filter(a -> a.getId().equals(assignmentId)).findFirst();
    }

    /**
     * Adds or replaces a student in the classroom.
     *
     * @param student student to add
     */
    public void addOrUpdateStudent(Student student) {
        students.removeIf(s -> s.getStudentId().equals(student.getStudentId()));
        students.add(student);
    }

    /**
     * Returns the list of students, applying active assignment score sorting if enabled.
     *
     * @return ordered list of students
     */
    public List<Student> getStudents() {
        List<Student> copy = new ArrayList<>(students);
        if (activeSortAssignmentId != null) {
            Comparator<Student> comparator = Comparator.comparingDouble(
                s -> getAssignmentPercentage(s, activeSortAssignmentId).orElse(-1.0)
            );
            if (sortDescending) {
                comparator = comparator.reversed();
            }
            copy.sort(comparator);
        }
        return copy;
    }

    /**
     * Toggles sorting on an assignment column. First click sorts highest-to-lowest (descending);
     * toggling again switches to lowest-to-highest (ascending).
     *
     * @param assignmentId assignment ID to toggle sort on
     */
    public void toggleSortByAssignment(String assignmentId) {
        if (assignmentId.equals(activeSortAssignmentId)) {
            sortDescending = !sortDescending;
        } else {
            activeSortAssignmentId = assignmentId;
            sortDescending = true;
        }
    }

    /**
     * Returns the ID of the assignment currently driving column sort, or {@code null}.
     *
     * @return active assignment ID or null
     */
    public String getActiveSortAssignmentId() {
        return activeSortAssignmentId;
    }

    /**
     * Returns whether the active assignment sort is highest-to-lowest.
     *
     * @return true if descending (highest to lowest)
     */
    public boolean isSortDescending() {
        return sortDescending;
    }

    /**
     * Computes earned weighted points ({@code rawEarned * weightMultiplier}) for a student on an assignment.
     *
     * @param student      student record
     * @param assignmentId assignment ID
     * @return optional earned weighted points
     */
    public Optional<Double> getEarnedWeightedPoints(Student student, String assignmentId) {
        Double raw = student.getRawMark(assignmentId);
        Optional<Assignment> assignmentOpt = findAssignmentById(assignmentId);
        if (raw == null || assignmentOpt.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(raw * assignmentOpt.get().getWeightMultiplier());
    }

    /**
     * Computes percentage earned on a single assignment for a student.
     *
     * @param student      student record
     * @param assignmentId assignment ID
     * @return optional percentage (0 to 100+)
     */
    public Optional<Double> getAssignmentPercentage(Student student, String assignmentId) {
        Double raw = student.getRawMark(assignmentId);
        Optional<Assignment> assignmentOpt = findAssignmentById(assignmentId);
        if (raw == null || assignmentOpt.isEmpty()) {
            return Optional.empty();
        }
        Assignment a = assignmentOpt.get();
        return Optional.of((raw / a.getRawTotal()) * 100.0);
    }

    /**
     * Computes a student's total earned weighted points in a category.
     *
     * @param student      student record
     * @param categoryName category name
     * @return sum of {@code rawEarned * weightMultiplier} across graded assignments in the category
     */
    public double getCategoryEarnedWeight(Student student, String categoryName) {
        double sum = 0.0;
        for (Assignment a : assignments) {
            if (a.getCategoryName().equalsIgnoreCase(categoryName)) {
                Double raw = student.getRawMark(a.getId());
                if (raw != null) {
                    sum += raw * a.getWeightMultiplier();
                }
            }
        }
        return sum;
    }

    /**
     * Computes total possible weighted points across graded assignments for a student in a category.
     *
     * @param student      student record
     * @param categoryName category name
     * @return sum of {@code rawTotal * weightMultiplier} for assignments graded for this student in the category
     */
    public double getCategoryTotalWeight(Student student, String categoryName) {
        double sum = 0.0;
        for (Assignment a : assignments) {
            if (a.getCategoryName().equalsIgnoreCase(categoryName)) {
                Double raw = student.getRawMark(a.getId());
                if (raw != null) {
                    sum += a.getTotalWeightedPoints();
                }
            }
        }
        return sum;
    }

    /**
     * Computes a student's percentage earned within a specific category.
     *
     * @param student      student record
     * @param categoryName category name
     * @return category percentage (0 to 100+), or 0.0 if no weighted total exists yet
     */
    public double getCategoryPercentage(Student student, String categoryName) {
        double totalWeight = getCategoryTotalWeight(student, categoryName);
        if (totalWeight <= 0.0) {
            return 0.0;
        }
        return (getCategoryEarnedWeight(student, categoryName) / totalWeight) * 100.0;
    }

    /**
     * Computes the percentage earned from a category out of the category's total course percentage weight.
     * For example, if a category has weight 25% and the student earns 80% in it, this returns 20.0%.
     *
     * @param student      student record
     * @param categoryName category name
     * @return weighted course points earned from this category
     */
    public double getCategoryWeightedCoursePoints(Student student, String categoryName) {
        double catPct = getCategoryPercentage(student, categoryName);
        double catWeight = findCategory(categoryName).map(CategoryWeight::getWeightPercentage).orElse(0.0);
        return catPct * (catWeight / 100.0);
    }

    /**
     * Computes a student's overall course percentage across all categories with graded work.
     * Scales by active category weights if some categories have no graded marks yet.
     *
     * @param student student record
     * @return overall percentage mark (0 to 100+)
     */
    public double getOverallPercentage(Student student) {
        double weightedEarned = 0.0;
        double activeCategoryWeightSum = 0.0;
        for (CategoryWeight cw : categories.values()) {
            double totalWeight = getCategoryTotalWeight(student, cw.getName());
            if (totalWeight > 0.0) {
                double catPct = (getCategoryEarnedWeight(student, cw.getName()) / totalWeight) * 100.0;
                weightedEarned += catPct * (cw.getWeightPercentage() / 100.0);
                activeCategoryWeightSum += cw.getWeightPercentage();
            }
        }
        if (activeCategoryWeightSum <= 0.0) {
            return 0.0;
        }
        return (weightedEarned / activeCategoryWeightSum) * 100.0;
    }

    /**
     * Computes the arithmetic mean (average) overall percentage across all students.
     *
     * @return class mean percentage, or 0.0 if there are no students
     */
    public double getClassMeanPercentage() {
        if (students.isEmpty()) {
            return 0.0;
        }
        double sum = 0.0;
        for (Student s : students) {
            sum += getOverallPercentage(s);
        }
        return sum / students.size();
    }

    /**
     * Computes the median overall percentage across all students.
     *
     * @return class median percentage, or 0.0 if there are no students
     */
    public double getClassMedianPercentage() {
        if (students.isEmpty()) {
            return 0.0;
        }
        List<Double> scores = new ArrayList<>();
        for (Student s : students) {
            scores.add(getOverallPercentage(s));
        }
        Collections.sort(scores);
        int mid = scores.size() / 2;
        if (scores.size() % 2 == 1) {
            return scores.get(mid);
        }
        return (scores.get(mid - 1) + scores.get(mid)) / 2.0;
    }
}