import java.util.Objects;

/**
 * Date: December 26, 2026
 * Author: Stanley Weng
 * Description: Represents a grading category in the classroom gradebook with a
 * percentage weight allocation used to evaluate student achievement.
 */
public class Category {

    private String name;
    private double weightPercentage;

    /**
     * Constructs a new grading category with a validated name and percentage weight.
     *
     * @param name             the display name of the category.
     * @param weightPercentage the category weight as a percentage (for example, 25.0 for 25%).
     */
    public Category(String name, double weightPercentage) {
        // Route through setters so validation runs on every newly constructed Category.
        setName(name);
        setWeightPercentage(weightPercentage);
    }

    /**
     * Returns the name of this grading category.
     *
     * @return the category name.
     */
    public String getName() {
        return name;
    }

    /**
     * Updates the name of this grading category after validating non-blank input.
     *
     * @param name the new category name.
     */
    public void setName(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Category name cannot be empty.");
        }
        this.name = name.trim();
    }

    /**
     * Returns the percentage weight assigned to this category.
     *
     * @return the category weight percentage.
     */
    public double getWeightPercentage() {
        return weightPercentage;
    }

    /**
     * Updates the percentage weight of this category after verifying it is finite and non-negative.
     *
     * @param weightPercentage the non-negative percentage weight to store.
     */
    public void setWeightPercentage(double weightPercentage) {
        // Guard against NaN/Infinity/negative weights so category weighting math stays predictable.
        if (Double.isNaN(weightPercentage) || Double.isInfinite(weightPercentage) || weightPercentage < 0.0) {
            throw new IllegalArgumentException("Category weight must be a non-negative number.");
        }
        this.weightPercentage = weightPercentage;
    }

    /**
     * Formats the category as a readable label showing its name and percentage weight.
     *
     * @return a formatted string representation of the category.
     */
    @Override
    public String toString() {
        return name + " (" + String.format("%.1f%%", weightPercentage) + ")";
    }

    /**
     * Compares two categories by name in a case-insensitive manner so names differing
     * only in capitalization match.
     *
     * @param o the reference object with which to compare.
     * @return true if the other object is a Category with the same case-insensitive name.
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
        // Treating "Application" and "application" as equal prevents accidental duplicate categories.
        return Objects.equals(name.toLowerCase(), category.name.toLowerCase());
    }

    /**
     * Computes a hash code from the lower-case category name so it stays consistent with uppercase and lowercase.
     *
     * @return the hash code for this category.
     */
    @Override
    public int hashCode() {
        // Java requires equal objects (under equals) to return the exact same hashCode.
        return Objects.hash(name.toLowerCase());
    }
}