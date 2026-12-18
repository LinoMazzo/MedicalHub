package com.medicalhub.core.repository;

import com.medicalhub.core.clinical.Certificate;
import com.medicalhub.core.clinical.HomeExercise;
import com.medicalhub.core.clinical.RehabPlan;
import com.medicalhub.core.clinical.Session;
import com.medicalhub.core.identity.Persona;
import com.medicalhub.core.identity.Role;
import com.medicalhub.core.operations.ClinicalAlert;
import com.medicalhub.core.operations.ClinicalRequest;
import com.medicalhub.core.operations.Resource;
import com.medicalhub.core.operations.SessionPackage;
import com.medicalhub.core.clinical.Questionnaire;
import java.util.List;
import java.util.Optional;

public interface MedicalHubRepository {

    record TableSnapshot(String tableName, List<String> columns, List<List<String>> rows) {}

    void savePlan(RehabPlan plan);
    void deletePlan(String planId);
    Optional<RehabPlan> findPlanById(String id);
    List<RehabPlan> findPlansByPatient(String patientId);
    List<RehabPlan> findAllPlans();

    void saveSession(Session session);
    void deleteSession(String sessionId);
    void deleteSessionsByPlan(String planId);
    Optional<Session> findSessionById(String id);
    List<Session> findSessionsByPlan(String planId);
    List<Session> findSessionsByPhysio(String physioId);
    List<Session> findSessionsByPatient(String patientId);
    List<Session> findAllSessions();

    void saveExercise(HomeExercise exercise);
    void deleteExercise(String exerciseId);
    Optional<HomeExercise> findExerciseById(String exerciseId);
    List<HomeExercise> findExercisesByPatient(String patientId);
    List<HomeExercise> findAllExercises();

    void saveCertificate(Certificate certificate);
    Optional<Certificate> findCertificateByPlan(String planId);

    void saveNotification(String recipientId, String category, String message);
    List<String> findNotificationsByRecipient(String recipientId);

    List<String> listTableNames();
    TableSnapshot inspectTable(String tableName);
    
    void savePerson(Persona person);
    Optional<Persona> findPersonById(String id);
    Optional<Persona> findPersonByUsername(String username);
    Optional<Persona> findPatientByFiscalCode(String fiscalCode);
    List<Persona> findAllPersons();
    List<Persona> findAllPatients();
    List<Persona> findPersonsByRole(Role role);

    void saveResource(Resource resource);
    Optional<Resource> findResourceById(String id);
    List<Resource> findAllResources();

    void savePackage(SessionPackage sessionPackage);
    Optional<SessionPackage> findPackageById(String packageId);
    List<SessionPackage> findPackagesByPatient(String patientId);
    List<SessionPackage> findAllPackages();

    void saveRequest(ClinicalRequest request);
    Optional<ClinicalRequest> findRequestById(String id);
    List<ClinicalRequest> findAllRequests();

    void saveAlert(ClinicalAlert alert);
    Optional<ClinicalAlert> findAlertById(String id);
    List<ClinicalAlert> findAlertsByDoctor(String doctorId);
    List<ClinicalAlert> findAllAlerts();
    
    void saveQuestionnaire(Questionnaire questionnaire);
    List<Questionnaire> findQuestionnairesByPatient(String patientId);
    List<Questionnaire> findAllQuestionnaires();

}
