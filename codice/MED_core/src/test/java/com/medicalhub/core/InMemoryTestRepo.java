package com.medicalhub.core;

import com.medicalhub.core.clinical.Certificate;
import com.medicalhub.core.clinical.HomeExercise;
import com.medicalhub.core.clinical.Questionnaire;
import com.medicalhub.core.clinical.RehabPlan;
import com.medicalhub.core.clinical.Session;
import com.medicalhub.core.identity.PatientRole;
import com.medicalhub.core.identity.Persona;
import com.medicalhub.core.identity.Role;
import com.medicalhub.core.operations.ClinicalAlert;
import com.medicalhub.core.operations.ClinicalRequest;
import com.medicalhub.core.operations.Resource;
import com.medicalhub.core.operations.SessionPackage;
import com.medicalhub.core.repository.MedicalHubRepository;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class InMemoryTestRepo implements MedicalHubRepository {
    private final Map<String, Persona> persons = new LinkedHashMap<>();
    private final Map<String, Resource> resources = new LinkedHashMap<>();
    private final Map<String, RehabPlan> plans = new LinkedHashMap<>();
    private final Map<String, Session> sessions = new LinkedHashMap<>();
    private final Map<String, HomeExercise> exercises = new LinkedHashMap<>();
    private final Map<String, SessionPackage> packages = new LinkedHashMap<>();
    private final List<Questionnaire> questionnaires = new ArrayList<>();
    private final Map<String, ClinicalRequest> requests = new LinkedHashMap<>();
    private final Map<String, ClinicalAlert> alerts = new LinkedHashMap<>();
    private final Map<String, Certificate> certificates = new LinkedHashMap<>();
    private final List<String[]> notifications = new ArrayList<>();

    @Override
    public void savePerson(Persona person) { persons.put(person.getId(), person); }

    @Override
    public Optional<Persona> findPersonById(String id) { return Optional.ofNullable(persons.get(id)); }

    @Override
    public Optional<Persona> findPersonByUsername(String username) {
        return persons.values().stream().filter(p -> p.getUsername().equals(username)).findFirst();
    }

    @Override
    public Optional<Persona> findPatientByFiscalCode(String fiscalCode) {
        return persons.values().stream()
                .filter(p -> p.getRole(PatientRole.class)
                        .map(r -> r.getFiscalCode().equalsIgnoreCase(fiscalCode))
                        .orElse(false))
                .findFirst();
    }

    @Override
    public List<Persona> findAllPersons() {
        return new ArrayList<>(persons.values());
    }

    @Override
    public List<Persona> findAllPatients() {
        return persons.values().stream().filter(p -> p.hasRole(Role.PATIENT)).toList();
    }

    @Override
    public List<Persona> findPersonsByRole(Role role) {
        return persons.values().stream().filter(p -> p.hasRole(role)).toList();
    }

    @Override
    public void saveResource(Resource resource) { resources.put(resource.getId(), resource); }

    @Override
    public Optional<Resource> findResourceById(String id) { return Optional.ofNullable(resources.get(id)); }

    @Override
    public List<Resource> findAllResources() { return new ArrayList<>(resources.values()); }

    @Override
    public void savePlan(RehabPlan plan) { plans.put(plan.getId(), plan); }

    @Override
    public void deletePlan(String planId) { plans.remove(planId); }

    @Override
    public Optional<RehabPlan> findPlanById(String id) { return Optional.ofNullable(plans.get(id)); }

    @Override
    public List<RehabPlan> findPlansByPatient(String patientId) {
        return plans.values().stream().filter(p -> p.getPatientId().equals(patientId)).toList();
    }

    @Override
    public List<RehabPlan> findAllPlans() { return new ArrayList<>(plans.values()); }

    @Override
    public void saveSession(Session session) { sessions.put(session.getId(), session); }

    @Override
    public void deleteSession(String sessionId) { sessions.remove(sessionId); }

    @Override
    public void deleteSessionsByPlan(String planId) {
        sessions.values().removeIf(s -> s.getPlanId().equals(planId));
    }

    @Override
    public Optional<Session> findSessionById(String id) { return Optional.ofNullable(sessions.get(id)); }

    @Override
    public List<Session> findSessionsByPlan(String planId) {
        return sessions.values().stream().filter(s -> s.getPlanId().equals(planId)).toList();
    }

    @Override
    public List<Session> findSessionsByPhysio(String physioId) {
        return sessions.values().stream().filter(s -> s.getPhysioId().equals(physioId)).toList();
    }

    @Override
    public List<Session> findSessionsByPatient(String patientId) {
        return sessions.values().stream().filter(s -> s.getPatientId().equals(patientId)).toList();
    }

    @Override
    public List<Session> findAllSessions() { return new ArrayList<>(sessions.values()); }

    @Override
    public void saveExercise(HomeExercise exercise) { exercises.put(exercise.getId(), exercise); }

    @Override
    public void deleteExercise(String exerciseId) { exercises.remove(exerciseId); }

    @Override
    public Optional<HomeExercise> findExerciseById(String exerciseId) { return Optional.ofNullable(exercises.get(exerciseId)); }

    @Override
    public List<HomeExercise> findExercisesByPatient(String patientId) {
        return exercises.values().stream().filter(e -> e.getPatientId().equals(patientId)).toList();
    }

    @Override
    public List<HomeExercise> findAllExercises() { return new ArrayList<>(exercises.values()); }

    @Override
    public void savePackage(SessionPackage sessionPackage) { packages.put(sessionPackage.getId(), sessionPackage); }

    @Override
    public Optional<SessionPackage> findPackageById(String packageId) { return Optional.ofNullable(packages.get(packageId)); }

    @Override
    public List<SessionPackage> findPackagesByPatient(String patientId) {
        return packages.values().stream().filter(p -> p.getPatientId().equals(patientId)).toList();
    }

    @Override
    public List<SessionPackage> findAllPackages() { return new ArrayList<>(packages.values()); }

    @Override
    public void saveQuestionnaire(Questionnaire questionnaire) { questionnaires.add(questionnaire); }

    @Override
    public List<Questionnaire> findQuestionnairesByPatient(String patientId) {
        return questionnaires.stream().filter(q -> q.getPatientId().equals(patientId)).toList();
    }

    @Override
    public List<Questionnaire> findAllQuestionnaires() { return new ArrayList<>(questionnaires); }

    @Override
    public void saveRequest(ClinicalRequest request) { requests.put(request.getId(), request); }

    @Override
    public Optional<ClinicalRequest> findRequestById(String id) { return Optional.ofNullable(requests.get(id)); }

    @Override
    public List<ClinicalRequest> findAllRequests() { return new ArrayList<>(requests.values()); }

    @Override
    public void saveAlert(ClinicalAlert alert) { alerts.put(alert.getId(), alert); }

    @Override
    public Optional<ClinicalAlert> findAlertById(String id) { return Optional.ofNullable(alerts.get(id)); }

    @Override
    public List<ClinicalAlert> findAlertsByDoctor(String doctorId) {
        return alerts.values().stream().filter(a -> a.getDoctorId().equals(doctorId)).toList();
    }

    @Override
    public List<ClinicalAlert> findAllAlerts() { return new ArrayList<>(alerts.values()); }

    @Override
    public void saveCertificate(Certificate certificate) { certificates.put(certificate.planId(), certificate); }

    @Override
    public Optional<Certificate> findCertificateByPlan(String planId) { return Optional.ofNullable(certificates.get(planId)); }

    @Override
    public void saveNotification(String recipientId, String category, String message) {
        notifications.add(new String[]{recipientId, category, message});
    }

    @Override
    public List<String> findNotificationsByRecipient(String recipientId) {
        return notifications.stream().filter(n -> n[0].equals(recipientId))
                .map(n -> "[" + n[1] + "] " + n[2]).toList();
    }

    @Override
    public List<String> listTableNames() {
        return List.of("persons", "plans", "sessions", "home_exercises", "session_packages");
    }

    @Override
    public TableSnapshot inspectTable(String tableName) {
        return new TableSnapshot(tableName, List.of("id"), List.of());
    }
}