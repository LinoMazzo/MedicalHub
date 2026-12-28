package com.medicalhub.database.dao;

import com.medicalhub.core.model.clinical.Certificate;
import com.medicalhub.core.model.clinical.HomeExercise;
import com.medicalhub.core.model.clinical.Questionnaire;
import com.medicalhub.core.model.clinical.RehabPlan;
import com.medicalhub.core.model.clinical.Session;
import com.medicalhub.core.model.identity.Persona;
import com.medicalhub.core.model.identity.Role;
import com.medicalhub.core.model.operations.ClinicalAlert;
import com.medicalhub.core.model.operations.ClinicalRequest;
import com.medicalhub.core.model.operations.Resource;
import com.medicalhub.core.model.operations.SessionPackage;
import com.medicalhub.core.repository.MedicalHubRepository;
import com.medicalhub.database.connection.DatabaseConnection;
import com.medicalhub.database.connection.SchemaInitializer;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/**
 * Implementazione SQLite di MedicalHubRepository con supporto al pattern Player-Role
 * e gestione transazionale per le entità complesse.
 */
public class SqliteMedicalHubRepository implements MedicalHubRepository {
    private final PersonDao personDao = new PersonDao();
    private final PlanDao planDao = new PlanDao();
    private final SessionDao sessionDao = new SessionDao();
    private final OperationsDao operationsDao = new OperationsDao();

    public SqliteMedicalHubRepository() {
        try {
            SchemaInitializer.initializeSchema(DatabaseConnection.getInstance().getConnection());
        } catch (SQLException e) {
            throw new IllegalStateException("Errore inizializzazione schema SQLite", e);
        }
    }
}
