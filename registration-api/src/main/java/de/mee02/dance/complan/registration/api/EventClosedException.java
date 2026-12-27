package de.mee02.dance.complan.registration.api;

/** The deadline has passed or the plan is locked; somebody with {@link Permission#EVENT_LOCK} can reopen it. */
public class EventClosedException extends RegistrationException {
    public EventClosedException(String message) {
        super(message);
    }
}
