import de.mee02.dance.complan.common.ConfigurationProvider;

module de.mee.dance.complan.osrm.client.test {
    requires org.junit.jupiter;

    requires de.mee.dance.complan.osrm.client;
    requires de.mee.dance.complan.common;

    opens de.mee02.dance.complan.osrm.client.test to org.junit.platform.commons;

    uses ConfigurationProvider;
}
