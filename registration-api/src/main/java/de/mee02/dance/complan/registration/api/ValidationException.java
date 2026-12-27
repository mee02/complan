package de.mee02.dance.complan.registration.api;

/** Input that cannot be saved; {@link #field()} names the form field it belongs to. */
public class ValidationException extends RegistrationException {
    private final String field;

    public ValidationException(String field, String message) {
        super(field + ": " + message);
        this.field = field;
    }

    public String field() {
        return field;
    }
}
