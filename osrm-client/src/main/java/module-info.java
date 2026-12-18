import de.mee02.dance.complan.common.ConfigurationProvider;
import de.mee02.dance.complan.common.DistanceCalculator;
import de.mee02.dance.complan.osrm.client.OsrmClient;

module de.mee.dance.complan.osrm.client {
    requires spring.web;
    requires spring.boot.restclient;
    requires tools.jackson.databind;

    requires de.mee.dance.complan.common;
    requires org.apache.commons.lang3;

    exports de.mee02.dance.complan.osrm.client;
    opens de.mee02.dance.complan.osrm.client.entities to tools.jackson.databind;

    uses ConfigurationProvider;
    provides DistanceCalculator with OsrmClient;
}
