package gradebook_app;

import java.util.Locale;
import java.util.Objects;

/**
 * Date: December 27, 2026
 *
 * Description: Represents a parent, guardian, or emergency contact linked to a
 * student without using an enum. Enforces a non-blank name, a normalized role
 * label, and at least one contact method (email address or phone number).
 * 
 * @author Stanley Weng
 */
public class ContactPerson {

    /**
     * Standard display label for a parent contact.
     */
    public static final String ROLE_PARENT = "Parent";

    /**
     * Standard display label and default fallback for a guardian contact.
     */
    public static final String ROLE_GUARDIAN = "Guardian";

    /**
     * Standard display label for an emergency contact.
     */
    public static final String ROLE_EMERGENCY = "Emergency Contact";

    /**
     * Trimmed full name of the contact person (required, non-blank).
     */
    private String name;

    /**
     * Normalized relationship role label (such as "Parent", "Guardian", or "Emergency Contact").
     */
    private String role;

    /**
     * Trimmed email address for the contact person, or an empty string if not provided.
     */
    private String email;

    /**
     * Trimmed phone number for the contact person, or an empty string if not provided.
     */
    private String phone;

    /**
     * Normalizes raw role text (such as "mother", "emergency-contact", or blank input)
     * into one of the standard role constants.
     *
     * @param raw raw role text from user input or CSV import.
     * @return standardized role label, defaulting to {@link #ROLE_GUARDIAN}.
     */
    public static String normalizeRole(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return ROLE_GUARDIAN;
        }
        // Normalize spacing and punctuation so variations like "emergency-contact" match cleanly.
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
        // Preserve trimmed custom labels if someone passes another non-empty role description.
        return raw.trim();
    }

    /**
     * Creates a contact person with a validated name, normalized role, and at least one contact method.
     *
     * @param name  the contact's full name (cannot be blank).
     * @param role  the relationship role text (defaults to {@link #ROLE_GUARDIAN} if null or blank).
     * @param email optional email address.
     * @param phone optional phone number.
     */
    public ContactPerson(String name, String role, String email, String phone) {
        // Route through setters so name trimming, role normalization, and contact checks run immediately.
        setName(name);
        setRole(role);
        setContactInfo(email, phone);
    }

    /**
     * Returns the contact person's trimmed name.
     *
     * @return the contact name.
     */
    public String getName() {
        return name;
    }

    /**
     * Updates the contact person's name after trimming whitespace.
     *
     * @param name the new contact name.
     * @throws IllegalArgumentException if name is null or blank.
     */
    public void setName(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Contact person name cannot be empty.");
        }
        this.name = name.trim();
    }

    /**
     * Returns the contact person's normalized relationship role label.
     *
     * @return the contact role label.
     */
    public String getRole() {
        return role;
    }

    /**
     * Normalizes and sets the contact person's role, falling back to {@link #ROLE_GUARDIAN} if null/blank.
     *
     * @param role the new contact role label.
     */
    public void setRole(String role) {
        this.role = normalizeRole(role);
    }

    /**
     * Returns the contact person's trimmed email address (empty string if none).
     *
     * @return the email address.
     */
    public String getEmail() {
        return email;
    }

    /**
     * Returns the contact person's trimmed phone number (empty string if none).
     *
     * @return the phone number.
     */
    public String getPhone() {
        return phone;
    }

    /**
     * Sets and trims the email and phone fields, requiring at least one to be non-empty.
     *
     * @param email the new email address, or empty if not provided.
     * @param phone the new phone number, or empty if not provided.
     * @throws IllegalArgumentException if both email and phone are blank.
     */
    public void setContactInfo(String email, String phone) {
        String cleanEmail = email == null ? "" : email.trim();
        String cleanPhone = phone == null ? "" : phone.trim();
        // Require at least one way to reach the contact so an empty contact isn't stored.
        if (cleanEmail.isEmpty() && cleanPhone.isEmpty()) {
            throw new IllegalArgumentException(
                    "At least one of phone number or email address must be provided."
            );
        }
        this.email = cleanEmail;
        this.phone = cleanPhone;
    }

    /**
     * Formats the contact person's role, name, and available phone/email details for display.
     *
     * @return a readable summary string for this contact.
     */
    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append("[").append(role).append("] ").append(name);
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
     * Compares two contacts by case-insensitive role, name, and email, plus exact phone number.
     *
     * @param o the object to compare against.
     * @return true if both represent the same contact details.
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ContactPerson)) return false;
        ContactPerson that = (ContactPerson) o;
        // Compare role case-insensitively since role is stored as a String rather than an enum.
        return Objects.equals(role.toLowerCase(Locale.ROOT), that.role.toLowerCase(Locale.ROOT))
                && Objects.equals(name.toLowerCase(Locale.ROOT), that.name.toLowerCase(Locale.ROOT))
                && Objects.equals(email.toLowerCase(Locale.ROOT), that.email.toLowerCase(Locale.ROOT))
                && Objects.equals(phone, that.phone);
    }

    /**
     * Generates a hash code consistent with {@link #equals(Object)}.
     *
     * @return the hash code.
     */
    @Override
    public int hashCode() {
        return Objects.hash(name.toLowerCase(Locale.ROOT), role.toLowerCase(Locale.ROOT),
                email.toLowerCase(Locale.ROOT), phone);
    }
}