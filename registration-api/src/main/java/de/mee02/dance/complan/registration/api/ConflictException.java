package de.mee02.dance.complan.registration.api;

/** The row was changed by somebody else since it was read: reload and retry. */
public class ConflictException extends RegistrationException {
    public ConflictException(String message) {
        super(message);
    }
}
