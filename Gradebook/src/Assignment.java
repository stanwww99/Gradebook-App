import java.util.Objects;

/**
 * Represents an evaluated assignment inside a grading category, including its
 * raw total marks and weight multiplier.
 *
 * @author ICS4U Gradebook System
 * @version 1.0
 */
public class Assignment {

    private final String id;
    private String title;
    private String categoryName;
    private double rawTotal;
    private double weightMultiplier;

    /**
     * Creates a new assignment definition.
     *
     * @param id               unique identifier for the assignment
     * @param title            assignment title
     * @param categoryName     parent category name
     * @param rawTotal         maximum raw marks possible (must be positive)
     * @param weightMultiplier multiplier applied to raw marks (must be positive)
     * @throws IllegalArgumentException if arguments are invalid
     */
    public Assignment(String id, String title, String categoryName, double rawTotal, double weightMultiplier) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Assignment ID cannot be blank.");
        }
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Assignment title cannot be blank.");
        }
        if (categoryName == null || categoryName.isBlank()) {
            throw new IllegalArgumentException("Category name cannot be blank.");
        }
        if (rawTotal <= 0) {
            throw new IllegalArgumentException("Raw total marks must be greater than zero.");
        }
        if (weightMultiplier <= 0) {
            throw new IllegalArgumentException("Weight multiplier must be greater than zero.");
        }
        this.id = id.trim();
        this.title = title.trim();
        this.categoryName = categoryName.trim();
        this.rawTotal = rawTotal;
        this.weightMultiplier = weightMultiplier;
    }

    /**
     * Returns the unique assignment identifier.
     *
     * @return the assignment ID
     */
    public String getId() {
        return id;
    }

    /**
     * Returns the assignment title.
     *
     * @return the title
     */
    public String getTitle() {
        return title;
    }

    /**
     * Updates the assignment title.
     *
     * @param title the new title
     */
    public void setTitle(String title) {
        if (title != null && !title.isBlank()) {
            this.title = title.trim();
        }
    }

    /**
     * Returns the category name this assignment belongs to.
     *
     * @return the category name
     */
    public String getCategoryName() {
        return categoryName;
    }

    /**
     * Updates the category name for this assignment.
     *
     * @param categoryName the new category name
     */
    public void setCategoryName(String categoryName) {
        if (categoryName != null && !categoryName.isBlank()) {
            this.categoryName = categoryName.trim();
        }
    }

    /**
     * Returns the raw total marks possible.
     *
     * @return the raw total marks
     */
    public double getRawTotal() {
        return rawTotal;
    }

    /**
     * Updates the raw total marks possible.
     *
     * @param rawTotal new raw total (must be greater than zero)
     * @throws IllegalArgumentException if rawTotal is not positive
     */
    public void setRawTotal(double rawTotal) {
        if (rawTotal <= 0) {
            throw new IllegalArgumentException("Raw total marks must be greater than zero.");
        }
        this.rawTotal = rawTotal;
    }

    /**
     * Returns the weight multiplier applied to marks.
     *
     * @return the weight multiplier
     */
    public double getWeightMultiplier() {
        return weightMultiplier;
    }

    /**
     * Updates the weight multiplier applied to marks.
     *
     * @param weightMultiplier new weight multiplier (must be greater than zero)
     * @throws IllegalArgumentException if weightMultiplier is not positive
     */
    public void setWeightMultiplier(double weightMultiplier) {
        if (weightMultiplier <= 0) {
            throw new IllegalArgumentException("Weight multiplier must be greater than zero.");
        }
        this.weightMultiplier = weightMultiplier;
    }

    /**
     * Computes the total possible weighted points for this assignment
     * ({@code rawTotal * weightMultiplier}).
     *
     * @return total weighted points possible
     */
    public double getTotalWeightedPoints() {
        return rawTotal * weightMultiplier;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Assignment that)) return false;
        return id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}