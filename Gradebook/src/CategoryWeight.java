
import java.util.Objects;

/**
 * Represents a grading category (e.g., Knowledge, Thinking, Application, Communication)
 * and its percentage weight toward the final course grade.
 *
 * @author ICS4U Gradebook System
 * @version 1.0
 */
public class CategoryWeight {

    private final String name;
    private double weightPercentage;

    /**
     * Constructs a new grading category with a specified percentage weight.
     *
     * @param name             the display name of the grading category
     * @param weightPercentage the percentage weight of this category (0 to 100)
     * @throws IllegalArgumentException if name is blank or weightPercentage is negative
     */
    public CategoryWeight(String name, double weightPercentage) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Category name cannot be blank.");
        }
        if (weightPercentage < 0) {
            throw new IllegalArgumentException("Category weight percentage cannot be negative.");
        }
        this.name = name.trim();
        this.weightPercentage = weightPercentage;
    }

    /**
     * Returns the category name.
     *
     * @return the category name
     */
    public String getName() {
        return name;
    }

    /**
     * Returns the category's percentage weight toward the course grade.
     *
     * @return the category weight percentage
     */
    public double getWeightPercentage() {
        return weightPercentage;
    }

    /**
     * Updates the category's percentage weight toward the course grade.
     *
     * @param weightPercentage the new weight percentage (must be non-negative)
     * @throws IllegalArgumentException if weightPercentage is negative
     */
    public void setWeightPercentage(double weightPercentage) {
        if (weightPercentage < 0) {
            throw new IllegalArgumentException("Category weight percentage cannot be negative.");
        }
        this.weightPercentage = weightPercentage;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CategoryWeight that)) return false;
        return name.equalsIgnoreCase(that.name);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name.toLowerCase());
    }

    @Override
    public String toString() {
        return String.format("%s (%.1f%%)", name, weightPercentage);
    }
}