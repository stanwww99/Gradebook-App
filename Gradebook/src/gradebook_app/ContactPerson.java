package gradebook_app;

import java.util.Locale;
import java.util.Objects;

/**
 * Date: December 27, 2026
 *
 * Description: Represents a parent, guardian, or emergency contact connected to a
 * student in the gradebook. Uses plain String constants instead of an enum,
 * normalizes flexible role labels (such as from user forms or CSV imports), requires a
 * non-blank name, and ensures at least one valid contact method (a valid email, a
 * non-blank phone number, or both) is provided.
 *
 * @author Stanley Weng
 */
public class ContactPerson {

    /** Standard role label for a parent contact. */
    public static final String ROLE_PARENT = "Parent";

    /** Standard role label and default fallback when no role is specified. */
    public static final String ROLE_GUARDIAN = "Guardian";

    /** Standard role label for an emergency contact. */
    public static final String ROLE_EMERGENCY = "Emergency Contact";

    /** Contact person's full name; required and cannot be blank. */
    private String name;

    /** Normalized relationship role label (such as "Parent", "Guardian", or "Emergency Contact"). */
    private String role;

    /** Contact person's email address, or an empty string if omitted. */
    private String email;

    /** Contact person's phone number, or an empty string if omitted. */
    private String phone;

    /**
     * Converts raw role text (like "mother", "emergency-contact", or a blank string)
     * into a clean, consistent role label.
     *
     * @param raw raw role text from a UI field or CSV file.
     * @return a standardized role label, defaulting to ROLE_GUARDIAN if null or empty.
     */
    public static String normalizeRole(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return ROLE_GUARDIAN;
        }

        // Convert to uppercase and replace spaces, slashes, or hyphens with underscores
        // so slight formatting differences match the same rules.
        String normalized = raw.trim().toUpperCase(Locale.ROOT).replaceAll("[\\s/-]+", "_");

        if (normalized.equals("PARENT") || normalized.equals("MOTHER") || normalized.equals("FATHER")) {
            return ROLE_PARENT;
        }
        if (normalized.startsWith("EMERGENCY")) {
            return ROLE_EMERGENCY;
        }
        if (normalized.equals("GUARDIAN")) {
            return ROLE_GUARDIAN;
        }

        // Keep custom roles (for example "Aunt" or "Coach") as trimmed text instead of losing them.
        return raw.trim();
    }

    /**
     * Creates a new ContactPerson and validates all fields immediately.
     *
     * @param name  the contact's full name (cannot be blank).
     * @param role  the contact's relationship role (defaults to ROLE_GUARDIAN if blank).
     * @param email optional or conditional email address (must be valid if non-blank).
     * @param phone optional or conditional phone number.
     * @throws IllegalArgumentException if name is blank, email is invalid, or both email and phone are blank.
     */
    public ContactPerson(String name, String role, String email, String phone) {
        // Call setters during construction so invalid data is rejected right away.
        setName(name);
        setRole(role);
        setContactInfo(email, phone);
    }

    /**
     * Returns the contact person's trimmed name.
     *
     * @return contact name.
     */
    public String getName() {
        return name;
    }

    /**
     * Updates the contact person's name after checking that it is not null or blank.
     *
     * @param name new contact name.
     * @throws IllegalArgumentException if name is null or whitespace-only.
     */
    public void setName(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Contact person name cannot be empty.");
        }
        this.name = name.trim();
    }

    /**
     * Returns the contact person's normalized role label.
     *
     * @return relationship role label.
     */
    public String getRole() {
        return role;
    }

    /**
     * Normalizes and sets the contact person's role.
     *
     * @param role new relationship role text.
     */
    public void setRole(String role) {
        this.role = normalizeRole(role);
    }

    /**
     * Returns the contact person's email address, or an empty string if none was provided.
     *
     * @return email address.
     */
    public String getEmail() {
        return email;
    }

    /**
     * Returns the contact person's phone number, or an empty string if none was provided.
     *
     * @return phone number.
     */
    public String getPhone() {
        return phone;
    }

    /**
     * Sets and validates the contact person's email and/or phone number.
     * Either email or phone must be provided (or both can be provided), and any
     * non-blank email must pass Student.isValidEmail.
     *
     * @param email optional or conditional email address.
     * @param phone optional or conditional phone number.
     * @throws IllegalArgumentException if both fields are blank or if a non-blank email is invalid.
     */
    public void setContactInfo(String email, String phone) {
        // Normalize null inputs to empty strings so later checks don't risk NullPointerException.
        String cleanEmail = email == null ? "" : email.trim();
        String cleanPhone = phone == null ? "" : phone.trim();

        // Only validate email format when an email was actually typed in.
        if (!cleanEmail.isEmpty() && !Student.isValidEmail(cleanEmail)) {
            throw new IllegalArgumentException("please enter a valid email");
        }

        // Require at least one way to reach the contact so an incomplete entry isn't saved.
        if (cleanEmail.isEmpty() && cleanPhone.isEmpty()) {
            throw new IllegalArgumentException(
                    "At least one of email address or phone number must be provided (or both)."
            );
        }

        this.email = cleanEmail;
        this.phone = cleanPhone;
    }

    /**
     * Formats the contact's role, name, and whichever contact methods (phone, email, or both)
     * are present into a readable string for lists and dialogs.
     *
     * @return readable summary of this contact.
     */
    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append("[").append(role).append("] ").append(name);

        // Show both details if present; otherwise display whichever single method is non-empty.
        if (!phone.isEmpty() && !email.isEmpty()) {
            sb.append(" — Phone: ").append(phone).append(" | Email: ").append(email);
        } else if (!phone.isEmpty()) {
            sb.append(" — Phone: ").append(phone);
        } else {
            sb.append(" — Email: ").append(email);
        }
        return sb.toString();
    }

    /**
     * Checks whether two ContactPerson objects have matching role, name,
     * email (case-insensitive), and phone number.
     *
     * @param o object to compare with.
     * @return true if both represent the same contact details.
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ContactPerson)) return false;
        ContactPerson that = (ContactPerson) o;

        // Compare text fields with Locale.ROOT so casing differences don't create duplicates.
        return Objects.equals(role.toLowerCase(Locale.ROOT), that.role.toLowerCase(Locale.ROOT))
                && Objects.equals(name.toLowerCase(Locale.ROOT), that.name.toLowerCase(Locale.ROOT))
                && Objects.equals(email.toLowerCase(Locale.ROOT), that.email.toLowerCase(Locale.ROOT))
                && Objects.equals(phone, that.phone);
    }

    /**
     * Computes a hash code using the exact same fields checked in equals,
     * which is required whenever you override equals in Java.
     *
     * @return hash code for this contact.
     */
    @Override
    public int hashCode() {
        return Objects.hash(name.toLowerCase(Locale.ROOT), role.toLowerCase(Locale.ROOT),
                email.toLowerCase(Locale.ROOT), phone);
    }
}