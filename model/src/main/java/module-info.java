import de.mee02.dance.complan.common.DistanceCalculator;

module de.mee.dance.complan.model {
    requires de.mee.dance.complan.common;
    requires org.apache.commons.lang3;

    exports de.mee02.dance.complan.model;

    uses DistanceCalculator;
}
