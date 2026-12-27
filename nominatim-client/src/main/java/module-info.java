import de.mee02.dance.complan.common.ConfigurationProvider;
import de.mee02.dance.complan.common.Geocoder;
import de.mee02.dance.complan.nominatim.client.NominatimClient;

module de.mee.dance.complan.nominatim.client {
    requires java.net.http;
    requires spring.web;
    requires spring.boot.restclient;
    requires tools.jackson.databind;

    requires de.mee.dance.complan.common;

    exports de.mee02.dance.complan.nominatim.client;
    opens de.mee02.dance.complan.nominatim.client.entities to tools.jackson.databind;

    uses ConfigurationProvider;
    provides Geocoder with NominatimClient;
}
