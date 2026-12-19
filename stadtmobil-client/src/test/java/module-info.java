import de.mee02.dance.complan.model.CarFinder;

module de.mee.dance.complan.stadtmobil.client.test {
    requires org.junit.jupiter;

    requires de.mee.dance.complan.stadtmobil.client;
    requires de.mee.dance.complan.model;

    opens de.mee02.dance.complan.stadtmobil.client.test to org.junit.platform.commons;

    uses CarFinder;
}
