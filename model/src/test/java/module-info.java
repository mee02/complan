import de.mee02.dance.complan.common.DistanceCalculator;
import de.mee02.dance.complan.model.test.DummyDistanceCalculator;

module de.mee.dance.complan.model.test {
    requires org.junit.jupiter;

    requires de.mee.dance.complan.model;
    requires de.mee.dance.complan.common;

    opens de.mee02.dance.complan.model.test to org.junit.platform.commons;

    uses DistanceCalculator;
    provides DistanceCalculator with DummyDistanceCalculator;
}
