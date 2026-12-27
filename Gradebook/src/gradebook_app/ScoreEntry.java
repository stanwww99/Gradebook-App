package gradebook_app;

/**
 * Date: December 26, 2026
 * 
 * Description: Stores a student's score state for a single assignment, distinguishing
 * between an actual zero mark and an excluded mark that is omitted from grading totals.
 * 
 * @author Stanley Weng
 */
public class ScoreEntry {

    /**
     * Raw points earned by the student on this assignment; must be finite and non-negative.
     */
    private double rawEarned;

    /**
     * Whether this score is excluded ({@code true}) or counted ({@code false}) in percentage
     * and weight calculations.
     */
    private boolean excluded;

    /**
     * Creates a default score entry with 0.0 raw marks earned and excluded set to false,
     * so a zero mark counts toward totals unless marked as excluded.
     */
    public ScoreEntry() {
        this.rawEarned = 0.0;
        this.excluded = false;
    }

    /**
     * Creates a score entry with a given raw mark and exclusion setting.
     *
     * @param rawEarned raw points earned on the assignment (must be a finite non-negative number).
     * @param excluded  true to leave this score out of percentage and weight calculations.
     * @throws IllegalArgumentException if rawEarned is NaN, infinite, or negative.
     */
    public ScoreEntry(double rawEarned, boolean excluded) {
        setRawEarned(rawEarned);
        this.excluded = excluded;
    }

    /**
     * Returns the raw points earned on the assignment.
     *
     * @return the raw earned mark.
     */
    public double getRawEarned() {
        return rawEarned;
    }

    /**
     * Sets the raw points earned after checking that it is a finite, non-negative number.
     *
     * @param rawEarned raw points earned.
     * @throws IllegalArgumentException if rawEarned is NaN, infinite, or less than 0.0.
     */
    public void setRawEarned(double rawEarned) {
        if (Double.isNaN(rawEarned) || Double.isInfinite(rawEarned) || rawEarned < 0.0) {
            throw new IllegalArgumentException("Raw earned mark cannot be negative.");
        }
        this.rawEarned = rawEarned;
    }

    /**
     * Checks whether this score is excluded from grading calculations.
     *
     * @return true if excluded, false if included.
     */
    public boolean isExcluded() {
        return excluded;
    }

    /**
     * Sets whether this score is excluded from grading calculations.
     *
     * @param excluded true to exclude the score, or false to include it.
     */
    public void setExcluded(boolean excluded) {
        this.excluded = excluded;
    }

    /**
     * Calculates the percentage mark for this score based on the assignment's raw total.
     *
     * @param assignment the assignment that provides the raw point total.
     * @return percentage mark, or null if excluded or if the assignment is null or has a raw total of 0 or less.
     */
    public Double getAssignmentPercentage(Assignment assignment) {
        if (excluded || assignment == null || assignment.getRawTotal() <= 0.0) {
            return null;
        }
        return (rawEarned / assignment.getRawTotal()) * 100.0;
    }

    /**
     * Calculates how many weight points this score earns toward its category.
     *
     * @param assignment the assignment that provides the raw total and weight multiplier.
     * @return earned weight points, or 0.0 if excluded or if the assignment is invalid.
     */
    public double getEarnedWeightPoints(Assignment assignment) {
        // Excluded marks return 0.0 so they don't count toward earned weight points.
        if (excluded || assignment == null || assignment.getRawTotal() <= 0.0) {
            return 0.0;
        }
        return (rawEarned / assignment.getRawTotal()) * assignment.getWeightMultiplier();
    }

    /**
     * Returns the weight points available from this assignment when the score is included.
     *
     * @param assignment the assignment that provides the weight multiplier.
     * @return the assignment's weight multiplier, or 0.0 if excluded or if assignment is null.
     */
    public double getTotalWeightPoints(Assignment assignment) {
        if (excluded || assignment == null) {
            return 0.0;
        }
        return assignment.getWeightMultiplier();
    }
}