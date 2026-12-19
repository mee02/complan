import de.mee02.dance.complan.common.ConfigurationProvider;
import de.mee02.dance.complan.model.CarFinder;
import de.mee02.dance.complan.stadtmobil.client.StadtmobilClient;

module de.mee.dance.complan.stadtmobil.client {
    requires spring.web;
    requires spring.boot.restclient;
    requires tools.jackson.databind;

    requires de.mee.dance.complan.common;
    requires de.mee.dance.complan.model;

    exports de.mee02.dance.complan.stadtmobil.client;
    exports de.mee02.dance.complan.stadtmobil.client.entities;
    opens de.mee02.dance.complan.stadtmobil.client.entities to tools.jackson.databind;

    uses ConfigurationProvider;
    provides CarFinder with StadtmobilClient;
}
