package de.mee02.dance.complan.registration.api;

/** Base of everything the repositories report on purpose; the web layer maps the subclasses to answers. */
public abstract class RegistrationException extends RuntimeException {
    protected RegistrationException(String message) {
        super(message);
    }
}
