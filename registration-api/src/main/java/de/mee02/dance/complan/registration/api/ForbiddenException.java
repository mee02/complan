package de.mee02.dance.complan.registration.api;

public class ForbiddenException extends RegistrationException {
    public ForbiddenException(String message) {
        super(message);
    }
}
