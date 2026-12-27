package de.mee02.dance.complan.common;

/** The geocoding service could not be asked or did not answer properly. Not caused by the address itself. */
public class GeocodingException extends RuntimeException {
    public GeocodingException(String message, Throwable cause) {
        super(message, cause);
    }
}
