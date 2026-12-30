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

    // --- PERSON & PLAYER-ROLE (Transazionale per persons + person_roles) ---
    @Override
    public void savePerson(Persona person) {
        executeInTransaction(conn -> personDao.save(conn, person));
    }

    @Override
    public Optional<Persona> findPersonById(String id) {
        return execute(conn -> personDao.findById(conn, id));
    }

    @Override
    public Optional<Persona> findPersonByUsername(String username) {
        return execute(conn -> personDao.findByUsername(conn, username));
    }

    @Override
    public Optional<Persona> findPatientByFiscalCode(String fiscalCode) {
        return execute(conn -> personDao.findByFiscalCode(conn, fiscalCode));
    }

    @Override
    public List<Persona> findAllPersons() {
        return execute(personDao::findAll);
    }

    @Override
    public List<Persona> findAllPatients() {
        return execute(personDao::findAllPatients);
    }

    @Override
    public List<Persona> findPersonsByRole(Role role) {
        return execute(conn -> personDao.findByRole(conn, role));
    }

    // --- RISORSE ---
    @Override
    public void saveResource(Resource resource) {
        executeVoid(conn -> sessionDao.saveResource(conn, resource));
    }

    @Override
    public Optional<Resource> findResourceById(String id) {
        return execute(conn -> sessionDao.findResourceById(conn, id));
    }

    @Override
    public List<Resource> findAllResources() {
        return execute(sessionDao::findAllResources);
    }

    // --- PIANI RIABILITATIVI (Transazionale per plans + phases + exit_criteria) ---
    @Override
    public void savePlan(RehabPlan plan) {
        executeInTransaction(conn -> planDao.savePlan(conn, plan));
    }

    @Override
    public void deletePlan(String planId) {
        executeInTransaction(conn -> planDao.deletePlan(conn, planId));
    }

    @Override
    public Optional<RehabPlan> findPlanById(String id) {
        return execute(conn -> planDao.findPlanById(conn, id));
    }

    @Override
    public List<RehabPlan> findPlansByPatient(String patientId) {
        return execute(conn -> planDao.findPlansByPatient(conn, patientId));
    }

    @Override
    public List<RehabPlan> findAllPlans() {
        return execute(planDao::findAllPlans);
    }

    // --- SEDUTE ---
    @Override
    public void saveSession(Session session) {
        executeVoid(conn -> sessionDao.saveSession(conn, session));
    }

    @Override
    public void deleteSession(String sessionId) {
        executeVoid(conn -> sessionDao.deleteSession(conn, sessionId));
    }

    @Override
    public void deleteSessionsByPlan(String planId) {
        executeVoid(conn -> sessionDao.deleteSessionsByPlan(conn, planId));
    }

    @Override
    public Optional<Session> findSessionById(String id) {
        return execute(conn -> sessionDao.findSessionById(conn, id));
    }

    @Override
    public List<Session> findSessionsByPlan(String planId) {
        return execute(conn -> sessionDao.findSessionsWhere(conn, "plan_id", planId));
    }

    @Override
    public List<Session> findSessionsByPhysio(String physioId) {
        return execute(conn -> sessionDao.findSessionsWhere(conn, "physio_id", physioId));
    }

    @Override
    public List<Session> findSessionsByPatient(String patientId) {
        return execute(conn -> sessionDao.findSessionsWhere(conn, "patient_id", patientId));
    }

    @Override
    public List<Session> findAllSessions() {
        return execute(conn -> sessionDao.findSessionsWhere(conn, null, null));
    }

    // --- ESERCIZI DOMICILIARI ---
    @Override
    public void saveExercise(HomeExercise exercise) {
        executeVoid(conn -> operationsDao.saveExercise(conn, exercise));
    }

    @Override
    public void deleteExercise(String exerciseId) {
        executeVoid(conn -> operationsDao.deleteExercise(conn, exerciseId));
    }

    @Override
    public Optional<HomeExercise> findExerciseById(String exerciseId) {
        return execute(conn -> operationsDao.findExerciseById(conn, exerciseId));
    }

    @Override
    public List<HomeExercise> findExercisesByPatient(String patientId) {
        return execute(conn -> operationsDao.findExercises(conn, patientId));
    }

    @Override
    public List<HomeExercise> findAllExercises() {
        return execute(conn -> operationsDao.findExercises(conn, null));
    }

    // --- PACCHETTI SEDUTE ---
    @Override
    public void savePackage(SessionPackage sessionPackage) {
        executeVoid(conn -> operationsDao.savePackage(conn, sessionPackage));
    }

    @Override
    public Optional<SessionPackage> findPackageById(String packageId) {
        return execute(conn -> operationsDao.findPackageById(conn, packageId));
    }

    @Override
    public List<SessionPackage> findPackagesByPatient(String patientId) {
        return execute(conn -> operationsDao.findPackages(conn, patientId));
    }

    @Override
    public List<SessionPackage> findAllPackages() {
        return execute(conn -> operationsDao.findPackages(conn, null));
    }

    // --- QUESTIONARI NRS ---
    @Override
    public void saveQuestionnaire(Questionnaire questionnaire) {
        executeVoid(conn -> operationsDao.saveQuestionnaire(conn, questionnaire));
    }

    @Override
    public List<Questionnaire> findQuestionnairesByPatient(String patientId) {
        return execute(conn -> operationsDao.findQuestionnaires(conn, patientId));
    }

    @Override
    public List<Questionnaire> findAllQuestionnaires() {
        return execute(conn -> operationsDao.findQuestionnaires(conn, null));
    }

    // --- RICHIESTE FORMALI (ChangeRequest) ---
    @Override
    public void saveRequest(ClinicalRequest request) {
        executeVoid(conn -> planDao.saveRequest(conn, request));
    }

    @Override
    public Optional<ClinicalRequest> findRequestById(String id) {
        return execute(conn -> planDao.findRequestById(conn, id));
    }

    @Override
    public List<ClinicalRequest> findAllRequests() {
        return execute(planDao::findAllRequests);
    }

    // --- ALERT CLINICI ---
    @Override
    public void saveAlert(ClinicalAlert alert) {
        executeVoid(conn -> sessionDao.saveAlert(conn, alert));
    }

    @Override
    public Optional<ClinicalAlert> findAlertById(String id) {
        return execute(conn -> sessionDao.findAlertById(conn, id));
    }

    @Override
    public List<ClinicalAlert> findAlertsByDoctor(String doctorId) {
        return execute(conn -> sessionDao.findAlertsByDoctor(conn, doctorId));
    }

    @Override
    public List<ClinicalAlert> findAllAlerts() {
        return execute(conn -> sessionDao.findAlertsByDoctor(conn, null));
    }

    // --- CERTIFICATI IDONEITÀ ---
    @Override
    public void saveCertificate(Certificate certificate) {
        executeVoid(conn -> planDao.saveCertificate(conn, certificate));
    }

    @Override
    public Optional<Certificate> findCertificateByPlan(String planId) {
        return execute(conn -> planDao.findCertificateByPlan(conn, planId));
    }

    // --- NOTIFICHE INTERNE ---
    @Override
    public void saveNotification(String recipientId, String category, String message) {
        executeVoid(conn -> sessionDao.saveNotification(conn, recipientId, category, message));
    }

    @Override
    public List<String> findNotificationsByRecipient(String recipientId) {
        return execute(conn -> sessionDao.findNotifications(conn, recipientId));
    }

    // --- SQLITE INSPECTOR ---
    @Override
    public List<String> listTableNames() {
        return execute(operationsDao::listTableNames);
    }

    @Override
    public TableSnapshot inspectTable(String tableName) {
        return execute(conn -> operationsDao.inspectTable(conn, tableName));
    }

    // --- HELPER FUNZIONALI PER ESECUZIONE QUERY & TRANSAZIONI ---
    @FunctionalInterface
    private interface SqlFunction<T> {
        T apply(Connection conn) throws SQLException;
    }

    @FunctionalInterface
    private interface SqlConsumer {
        void accept(Connection conn) throws SQLException;
    }

    private synchronized <T> T execute(SqlFunction<T> fn) {
        try {
            return fn.apply(DatabaseConnection.getInstance().getConnection());
        } catch (SQLException e) {
            throw new IllegalStateException("Errore accesso database SQLite", e);
        }
    }

    private synchronized void executeVoid(SqlConsumer action) {
        try {
            action.accept(DatabaseConnection.getInstance().getConnection());
        } catch (SQLException e) {
            throw new IllegalStateException("Errore scrittura database SQLite", e);
        }
    }

    private synchronized void executeInTransaction(SqlConsumer action) {
        try {
            Connection conn = DatabaseConnection.getInstance().getConnection();
            boolean previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                action.accept(conn);
                conn.commit();
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(previousAutoCommit);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Errore transazione database SQLite", e);
        }
    }
}
