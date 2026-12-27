/**
 * Date: December 26, 2026
 * Author: Stanley Weng
 * Description: Stores a student's score state for a single assignment, distinguishing
 * between an actual zero mark and an excluded mark that is omitted from grading totals.
 */
public class ScoreEntry {

    private double rawEarned;
    private boolean excluded;

    /**
     * Creates a default score entry with a raw mark of 0.0 and included in grading.
     */
    public ScoreEntry() {
        // Defaulting to included (excluded = false) means a newly created entry counts unless marked excluded.
        this.rawEarned = 0.0;
        this.excluded = false;
    }

    /**
     * Creates a score entry with a specified raw earned mark and exclusion flag.
     *
     * @param rawEarned raw points earned by the student
     * @param excluded  true if the assignment is excluded for this student
     */
    public ScoreEntry(double rawEarned, boolean excluded) {
        setRawEarned(rawEarned);
        this.excluded = excluded;
    }

    /**
     * Returns the raw earned points for this entry.
     *
     * @return raw earned points
     */
    public double getRawEarned() {
        return rawEarned;
    }

    /**
     * Sets the raw earned points for this entry.
     *
     * @param rawEarned non-negative raw points earned
     */
    public void setRawEarned(double rawEarned) {
        if (Double.isNaN(rawEarned) || Double.isInfinite(rawEarned) || rawEarned < 0.0) {
            throw new IllegalArgumentException("Raw earned mark cannot be negative.");
        }
        this.rawEarned = rawEarned;
    }

    /**
     * Returns whether this score entry is excluded from grade calculations.
     *
     * @return true if excluded, false if counted (including 0 marks)
     */
    public boolean isExcluded() {
        return excluded;
    }

    /**
     * Sets whether this score entry is excluded from grade calculations.
     *
     * @param excluded true to exclude, false to include
     */
    public void setExcluded(boolean excluded) {
        this.excluded = excluded;
    }

    /**
     * Computes the percentage earned on the assignment relative to its raw total.
     *
     * @param assignment the assignment being evaluated
     * @return percentage (0.0 to 100.0+), or null if excluded
     */
    public Double getAssignmentPercentage(Assignment assignment) {
        // Returning Double (the wrapper class) instead of primitive double allows null when excluded or N/A.
        if (excluded || assignment == null || assignment.getRawTotal() <= 0.0) {
            return null;
        }
        return (rawEarned / assignment.getRawTotal()) * 100.0;
    }

    /**
     * Computes the earned weight points for this assignment:
     * (rawEarned / rawTotal) * weightMultiplier.
     *
     * @param assignment the assignment being evaluated
     * @return earned weight points, or 0.0 if excluded
     */
    public double getEarnedWeightPoints(Assignment assignment) {
        // Excluded assignments contribute 0 earned weight points and 0 total weight points so they do not hurt marks.
        if (excluded || assignment == null || assignment.getRawTotal() <= 0.0) {
            return 0.0;
        }
        return (rawEarned / assignment.getRawTotal()) * assignment.getWeightMultiplier();
    }

    /**
     * Computes the total possible weight points contributed by this assignment.
     *
     * @param assignment the assignment being evaluated
     * @return total weight points, or 0.0 if excluded
     */
    public double getTotalWeightPoints(Assignment assignment) {
        if (excluded || assignment == null) {
            return 0.0;
        }
        return assignment.getWeightMultiplier();
    }
}