module de.mee.dance.complan.nominatim.client.test {
    requires org.junit.jupiter;
    requires jdk.httpserver;

    requires de.mee.dance.complan.nominatim.client;
    requires de.mee.dance.complan.common;

    opens de.mee02.dance.complan.nominatim.client.test to org.junit.platform.commons;
}
