package gradebook_app;

import java.util.Objects;

/**
 * Date: December 26, 2026
 * 
 * Description: Represents a grading category in the classroom gradebook with a
 * percentage weight allocation used to evaluate student achievement.
 * 
 * @author Stanley Weng
 */
public class Category {

    /**
     * Trimmed display name of the grading category (required, non-blank, compared case-insensitively).
     */
    private String name;

    /**
     * Percentage weight allocated to this category in the course; must be finite and non-negative.
     */
    private double weightPercentage;

    /**
     * Creates a grading category with a trimmed name and validated percentage weight.
     *
     * @param name             the display name of the category (cannot be blank).
     * @param weightPercentage the category weight as a percentage, such as 25.0 for 25%.
     */
    public Category(String name, double weightPercentage) {
        // Use the setters so validation runs right when the category is created.
        setName(name);
        setWeightPercentage(weightPercentage);
    }

    /**
     * Returns the category's trimmed name.
     *
     * @return the category name.
     */
    public String getName() {
        return name;
    }

    /**
     * Updates the category's name after trimming whitespace.
     *
     * @param name the new category name.
     * @throws IllegalArgumentException if name is null or blank.
     */
    public void setName(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Category name cannot be empty.");
        }
        this.name = name.trim();
    }

    /**
     * Returns the category's percentage weight in the gradebook.
     *
     * @return the weight percentage.
     */
    public double getWeightPercentage() {
        return weightPercentage;
    }

    /**
     * Updates the category's percentage weight after checking that it is finite and non-negative.
     *
     * @param weightPercentage the new weight percentage (must be 0 or greater).
     * @throws IllegalArgumentException if weightPercentage is NaN, infinite, or negative.
     */
    public void setWeightPercentage(double weightPercentage) {
        // Reject NaN, Infinity, or negative numbers so category weighting math stays predictable.
        if (Double.isNaN(weightPercentage) || Double.isInfinite(weightPercentage) || weightPercentage < 0.0) {
            throw new IllegalArgumentException("Category weight must be a non-negative number.");
        }
        this.weightPercentage = weightPercentage;
    }

    /**
     * Formats the category name and percentage weight for display.
     *
     * @return a readable summary string for this category.
     */
    @Override
    public String toString() {
        return name + " (" + String.format("%.1f%%", weightPercentage) + ")";
    }

    /**
     * Treats two categories as equal if their names match ignoring case.
     *
     * @param o the object to compare against.
     * @return true if o is a Category with the same name case-insensitively.
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Category)) {
            return false;
        }
        Category category = (Category) o;
        // Compare lowercase names so "Application" and "application" aren't treated as separate categories.
        return Objects.equals(name.toLowerCase(), category.name.toLowerCase());
    }

    /**
     * Generates a hash code from the lowercase category name to match equals.
     *
     * @return the hash code.
     */
    @Override
    public int hashCode() {
        return Objects.hash(name.toLowerCase());
    }
}