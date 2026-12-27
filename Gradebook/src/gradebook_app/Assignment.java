package gradebook_app;

import java.util.Objects;
import java.util.UUID;

/**
 * Date: December 26, 2026
 * 
 * Description: Represents an individual assignment within a grading category,
 * storing its raw point total and weight multiplier for weighted grade calculations.
 * 
 * @author Stanley Weng
 */
public class Assignment {

    /**
     * Immutable unique identifier for this assignment so score links stay tied to
     * the same assignment even if its title or other details are edited.
     */
    private final String id;

    /**
     * Trimmed display title of the assignment (required, non-blank).
     */
    private String title;

    /**
     * Trimmed name of the grading category this assignment belongs to (required, non-blank).
     */
    private String categoryName;

    /**
     * Maximum raw points available on this assignment; must be finite and greater than zero.
     */
    private double rawTotal;

    /**
     * Weight multiplier applied to this assignment's points; must be finite and non-negative.
     */
    private double weightMultiplier;

    /**
     * Creates an assignment with a randomly generated ID.
     *
     * @param title            the name of the assignment.
     * @param categoryName     the grading category this assignment belongs to.
     * @param rawTotal         the maximum raw points possible (must be greater than 0).
     * @param weightMultiplier the weight multiplier applied to this assignment.
     */
    public Assignment(String title, String categoryName, double rawTotal, double weightMultiplier) {
        // Generate a UUID automatically so two assignments with the same title won't collide.
        this(UUID.randomUUID().toString(), title, categoryName, rawTotal, weightMultiplier);
    }

    /**
     * Creates an assignment with a specific ID and validates all fields right away.
     *
     * @param id               the unique ID for this assignment.
     * @param title            the name of the assignment.
     * @param categoryName     the grading category this assignment belongs to.
     * @param rawTotal         the maximum raw points possible (must be greater than 0).
     * @param weightMultiplier the weight multiplier applied to this assignment.
     */
    public Assignment(String id, String title, String categoryName, double rawTotal, double weightMultiplier) {
        // Use the setters during construction so invalid values are caught immediately.
        this.id = Objects.requireNonNull(id, "Assignment ID cannot be null.");
        setTitle(title);
        setCategoryName(categoryName);
        setRawTotal(rawTotal);
        setWeightMultiplier(weightMultiplier);
    }

    /**
     * Returns the assignment's unique ID.
     *
     * @return the assignment ID.
     */
    public String getId() {
        return id;
    }

    /**
     * Returns the assignment's trimmed title.
     *
     * @return the assignment title.
     */
    public String getTitle() {
        return title;
    }

    /**
     * Updates the assignment's title after trimming whitespace.
     *
     * @param title the new assignment title.
     * @throws IllegalArgumentException if title is null or blank.
     */
    public void setTitle(String title) {
        if (title == null || title.trim().isEmpty()) {
            throw new IllegalArgumentException("Assignment title cannot be empty.");
        }
        this.title = title.trim();
    }

    /**
     * Returns the name of the category this assignment belongs to.
     *
     * @return the category name.
     */
    public String getCategoryName() {
        return categoryName;
    }

    /**
     * Updates the assignment's category name after trimming whitespace.
     *
     * @param categoryName the new category name.
     * @throws IllegalArgumentException if categoryName is null or blank.
     */
    public void setCategoryName(String categoryName) {
        if (categoryName == null || categoryName.trim().isEmpty()) {
            throw new IllegalArgumentException("Assignment category cannot be empty.");
        }
        this.categoryName = categoryName.trim();
    }

    /**
     * Returns the maximum raw points available on this assignment.
     *
     * @return the raw point total.
     */
    public double getRawTotal() {
        return rawTotal;
    }

    /**
     * Sets the maximum raw points available on this assignment.
     *
     * @param rawTotal the new raw point total (must be finite and greater than 0).
     * @throws IllegalArgumentException if rawTotal is NaN, infinite, or 0 or less.
     */
    public void setRawTotal(double rawTotal) {
        // Block NaN, Infinity, or non-positive totals so percentage math never divides by zero.
        if (Double.isNaN(rawTotal) || Double.isInfinite(rawTotal) || rawTotal <= 0.0) {
            throw new IllegalArgumentException("Raw total must be greater than zero.");
        }
        this.rawTotal = rawTotal;
    }

    /**
     * Returns the weight multiplier used when calculating weighted points.
     *
     * @return the weight multiplier.
     */
    public double getWeightMultiplier() {
        return weightMultiplier;
    }

    /**
     * Sets the weight multiplier for this assignment.
     *
     * @param weightMultiplier the new weight multiplier (must be finite and 0 or greater).
     * @throws IllegalArgumentException if weightMultiplier is NaN, infinite, or negative.
     */
    public void setWeightMultiplier(double weightMultiplier) {
        // Allow 0.0 for uncounted tasks (like a diagnostic), but reject negative numbers.
        if (Double.isNaN(weightMultiplier) || Double.isInfinite(weightMultiplier) || weightMultiplier < 0.0) {
            throw new IllegalArgumentException("Weight multiplier must be non-negative.");
        }
        this.weightMultiplier = weightMultiplier;
    }

    /**
     * Formats the assignment with its category and weight multiplier for display.
     *
     * @return a readable summary string for this assignment.
     */
    @Override
    public String toString() {
        return title + " [" + categoryName + "] (w=" + weightMultiplier + ")";
    }
}