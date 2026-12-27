import java.util.Objects;
import java.util.UUID;

/**
 * Date: December 26, 2026
 * Author: Stanley Weng
 * Description: Represents an individual assignment within a grading category,
 * storing its raw point total and weight multiplier for weighted grade calculations.
 */
public class Assignment {

    // "final" means the ID cannot be reassigned after construction, keeping score links reliable.
    private final String id;
    private String title;
    private String categoryName;
    private double rawTotal;
    private double weightMultiplier;

    /**
     * Constructs an assignment with a generated unique identifier.
     *
     * @param title            the assignment title.
     * @param categoryName     the parent category name.
     * @param rawTotal         the maximum raw points available (must be greater than 0).
     * @param weightMultiplier the weight multiplier applied to the assignment ratio.
     */
    public Assignment(String title, String categoryName, double rawTotal, double weightMultiplier) {
        // UUID creates a unique string ID automatically so two assignments with the same title never collide.
        this(UUID.randomUUID().toString(), title, categoryName, rawTotal, weightMultiplier);
    }

    /**
     * Constructs an assignment with a specific identifier and validates all fields.
     *
     * @param id               the unique assignment identifier.
     * @param title            the assignment title.
     * @param categoryName     the parent category name.
     * @param rawTotal         the maximum raw points available (must be greater than 0).
     * @param weightMultiplier the weight multiplier applied to the assignment ratio.
     */
    public Assignment(String id, String title, String categoryName, double rawTotal, double weightMultiplier) {
        // Calling setters inside the constructor ensures invalid data is rejected immediately on creation.
        this.id = Objects.requireNonNull(id, "Assignment ID cannot be null.");
        setTitle(title);
        setCategoryName(categoryName);
        setRawTotal(rawTotal);
        setWeightMultiplier(weightMultiplier);
    }

    /**
     * Returns the unique identifier for this assignment.
     *
     * @return the assignment ID.
     */
    public String getId() {
        return id;
    }

    /**
     * Returns the assignment title.
     *
     * @return the assignment title.
     */
    public String getTitle() {
        return title;
    }

    /**
     * Sets the assignment title after validating that it is not blank.
     *
     * @param title the new assignment title.
     */
    public void setTitle(String title) {
        if (title == null || title.trim().isEmpty()) {
            throw new IllegalArgumentException("Assignment title cannot be empty.");
        }
        this.title = title.trim();
    }

    /**
     * Returns the category name this assignment belongs to.
     *
     * @return the category name.
     */
    public String getCategoryName() {
        return categoryName;
    }

    /**
     * Sets the category name for this assignment after validating that it is not blank.
     *
     * @param categoryName the new category name.
     */
    public void setCategoryName(String categoryName) {
        if (categoryName == null || categoryName.trim().isEmpty()) {
            throw new IllegalArgumentException("Assignment category cannot be empty.");
        }
        this.categoryName = categoryName.trim();
    }

    /**
     * Returns the raw point total for the assignment.
     *
     * @return the raw total points.
     */
    public double getRawTotal() {
        return rawTotal;
    }

    /**
     * Sets the raw point total for the assignment after confirming it is positive and finite.
     *
     * @param rawTotal the positive maximum raw points available.
     */
    public void setRawTotal(double rawTotal) {
        // Reject NaN, Infinity, or <= 0 so percentage calculations never divide by zero or produce invalid numbers.
        if (Double.isNaN(rawTotal) || Double.isInfinite(rawTotal) || rawTotal <= 0.0) {
            throw new IllegalArgumentException("Raw total must be greater than zero.");
        }
        this.rawTotal = rawTotal;
    }

    /**
     * Returns the weight multiplier for this assignment.
     *
     * @return the weight multiplier.
     */
    public double getWeightMultiplier() {
        return weightMultiplier;
    }

    /**
     * Sets the weight multiplier for this assignment after confirming it is non-negative and finite.
     *
     * @param weightMultiplier the non-negative weight multiplier to apply.
     */
    public void setWeightMultiplier(double weightMultiplier) {
        // A multiplier of 0.0 is allowed (for example, an uncounted diagnostic), but negative numbers are invalid.
        if (Double.isNaN(weightMultiplier) || Double.isInfinite(weightMultiplier) || weightMultiplier < 0.0) {
            throw new IllegalArgumentException("Weight multiplier must be non-negative.");
        }
        this.weightMultiplier = weightMultiplier;
    }

    /**
     * Returns a formatted summary containing the assignment title, category name, and weight multiplier.
     *
     * @return a readable string representation of the assignment.
     */
    @Override
    public String toString() {
        return title + " [" + categoryName + "] (w=" + weightMultiplier + ")";
    }
}

