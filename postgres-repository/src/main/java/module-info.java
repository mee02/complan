import de.mee02.dance.complan.common.ConfigurationProvider;
import de.mee02.dance.complan.model.PlanningRepository;
import de.mee02.dance.complan.postgres.repository.PostgresPlanningRepository;

module de.mee.dance.complan.postgres.repository {
    requires java.sql;
    requires org.postgresql.jdbc;
    requires flyway.core;   // no module name of its own: derived from the jar name
    requires com.zaxxer.hikari;

    requires de.mee.dance.complan.common;
    requires de.mee.dance.complan.model;
    requires transitive de.mee.dance.complan.registration.api;

    exports de.mee02.dance.complan.postgres.repository;
    // Flyway reads the migration scripts through the class loader
    opens db.migration;

    uses ConfigurationProvider;
    provides PlanningRepository with PostgresPlanningRepository;
}
