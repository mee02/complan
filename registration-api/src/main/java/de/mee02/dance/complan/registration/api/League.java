package de.mee02.dance.complan.registration.api;

public enum League {
    LL("LL"), OL("OL"), RL("RL"), BL2("2BL"), BL1("1BL");

    private final String dbName;

    League(String dbName) {
        this.dbName = dbName;
    }

    /** The name as it is written, and stored. */
    public String dbName() {
        return dbName;
    }

    public static League fromDbName(String name) {
        for (League league : values()) if (league.dbName.equals(name)) return league;
        throw new IllegalArgumentException("Unknown league " + name);
    }
}
