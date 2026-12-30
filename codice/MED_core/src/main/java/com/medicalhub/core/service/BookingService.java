package com.medicalhub.core.service;

import com.medicalhub.core.exception.InvalidPlanStateException;
import com.medicalhub.core.exception.ResourceConflictException;
import com.medicalhub.core.model.clinical.HomeExercise;
import com.medicalhub.core.model.clinical.PlanStatus;
import com.medicalhub.core.model.clinical.RehabPlan;
import com.medicalhub.core.model.clinical.Session;
import com.medicalhub.core.model.identity.PatientRole;
import com.medicalhub.core.model.identity.Persona;
import com.medicalhub.core.model.identity.Role;
import com.medicalhub.core.model.operations.ClinicalAlert;
import com.medicalhub.core.model.operations.Resource;
import com.medicalhub.core.model.operations.SessionPackage;
import com.medicalhub.core.observer.DoctorAlertNotifier;
import com.medicalhub.core.observer.PatientReminderNotifier;
import com.medicalhub.core.repository.MedicalHubRepository;
import com.medicalhub.core.state.RehabPlanState;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Servizio per agenda 45-min (con blocco conflitti e proposte feriali), riprogrammazione,
 * esercizi domiciliari e pacchetti sedute.
 */
public class BookingService {
    private static final int OPEN_HOUR = 8;
    private static final int CLOSE_HOUR = 20;
    private static final int SLOT_DURATION_MINUTES = 45;

    private final MedicalHubRepository repository;
    private final DoctorAlertNotifier doctorNotifier;
    private final PatientReminderNotifier patientNotifier;

    public BookingService(MedicalHubRepository repository,
                          DoctorAlertNotifier doctorNotifier,
                          PatientReminderNotifier patientNotifier) {
        this.repository = repository;
        this.doctorNotifier = doctorNotifier;
        this.patientNotifier = patientNotifier;
    }

    public boolean isJointSlotAvailable(String physioId, String resourceId, String patientId,
                                        LocalDateTime startTime, String ignoreSessionId) {
        LocalDateTime endTime = startTime.plusMinutes(SLOT_DURATION_MINUTES);
        if (startTime.getHour() < OPEN_HOUR || endTime.getHour() > CLOSE_HOUR
                || (endTime.getHour() == CLOSE_HOUR && endTime.getMinute() > 0)) {
            return false;
        }
        Resource resource = repository.findResourceById(resourceId).orElse(null);
        if (resource == null || !resource.isAvailable()) {
            return false;
        }
        List<Session> active = repository.findAllSessions().stream()
                .filter(s -> !s.getId().equals(ignoreSessionId))
                .filter(s -> s.getStatus() == Session.Status.BOOKED && s.overlaps(startTime, SLOT_DURATION_MINUTES))
                .toList();
        boolean physioBusy = active.stream().anyMatch(s -> s.getPhysioId().equals(physioId));
        boolean patientBusy = active.stream().anyMatch(s -> s.getPatientId().equals(patientId));
        long resourceUsed = active.stream().filter(s -> s.getResourceId().equals(resourceId)).count();
        return !physioBusy && !patientBusy && resourceUsed < resource.getCapacity();
    }

    public List<LocalDateTime> proposeAlternativeSlots(String physioId, String resourceId, String patientId,
                                                       LocalDateTime preferredStart) {
        List<LocalDateTime> alternatives = new ArrayList<>();
        LocalDateTime cursor = preferredStart.truncatedTo(ChronoUnit.HOURS).plusHours(1);
        LocalDateTime limit = preferredStart.plusDays(14);
        while (cursor.isBefore(limit) && alternatives.size() < 3) {
            DayOfWeek dow = cursor.getDayOfWeek();
            if (dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY) {
                cursor = cursor.plusDays(1).withHour(OPEN_HOUR).withMinute(0);
                continue;
            }
            if (cursor.getHour() < OPEN_HOUR) {
                cursor = cursor.withHour(OPEN_HOUR).withMinute(0);
            }
            if (cursor.getHour() >= CLOSE_HOUR) {
                cursor = cursor.plusDays(1).withHour(OPEN_HOUR).withMinute(0);
                continue;
            }
            if (isJointSlotAvailable(physioId, resourceId, patientId, cursor, null)) {
                alternatives.add(cursor);
            }
            cursor = cursor.plusHours(1);
        }
        return alternatives;
    }

    public Session bookSession(Persona actor, String planId, String physioId, String resourceId,
                               String therapyName, LocalDateTime startTime) {
        if (actor == null || !actor.canBookSessions()) {
            throw new IllegalStateException("Ruolo non autorizzato alla prenotazione sedute.");
        }
        RehabPlan plan = repository.findPlanById(planId)
                .orElseThrow(() -> new IllegalArgumentException("Piano non trovato."));
        if (!RehabPlanState.forStatus(plan.getStatus()).canBookSession()) {
            throw new InvalidPlanStateException("Le sedute possono essere prenotate solo su piani InProgress.");
        }
        Persona patient = repository.findPersonById(plan.getPatientId())
                .orElseThrow(() -> new IllegalArgumentException("Paziente non trovato."));
        PatientRole patientRole = patient.getRole(PatientRole.class)
                .orElseThrow(() -> new IllegalStateException("L'utente associato al piano non possiede il ruolo Paziente."));

        String resolvedPhysio;
        if (actor.getRole() == Role.PHYSIO) {
            if (physioId != null && !physioId.isBlank() && !physioId.equals(actor.getId())) {
                throw new IllegalStateException("Il fisioterapista può prenotare sedute esclusivamente per se stesso.");
            }
            resolvedPhysio = actor.getId();
        } else {
            resolvedPhysio = (physioId != null && !physioId.isBlank())
                    ? physioId
                    : patientRole.getAssignedPhysioId();
        }
        
        if (resolvedPhysio == null || resolvedPhysio.isBlank()) {
            throw new IllegalStateException("Specificare un fisioterapista per la seduta.");
        }
        if (!isJointSlotAvailable(resolvedPhysio, resourceId, patient.getId(), startTime, null)) {
            throw new ResourceConflictException("Conflitto 45 min su stanza, fisioterapista o paziente.");
        }

        Session session = new Session();
        session.setId("SES-" + UUID.randomUUID().toString().substring(0, 8));
        session.setPlanId(planId);
        session.setPhaseIndex(plan.getCurrentPhaseIndex());
        session.setPatientId(patient.getId());
        session.setPhysioId(resolvedPhysio);
        session.setResourceId(resourceId);
        session.setTherapyName(therapyName != null && !therapyName.isBlank() ? therapyName : "Seduta Riabilitativa");
        session.setStartTime(startTime);
        session.setDurationMinutes(SLOT_DURATION_MINUTES);

        // Scalatura automatica dal pacchetto attivo con scadenza più vicina
        repository.findPackagesByPatient(patient.getId()).stream()
                .filter(pkg -> pkg.isActiveOn(startTime.toLocalDate()))
                .min(Comparator.comparing(SessionPackage::getExpiryDate))
                .ifPresent(pkg -> {
                    if (pkg.consumeOne(startTime.toLocalDate())) {
                        repository.savePackage(pkg);
                        session.setPackageIdUsed(pkg.getId());
                    }
                });

        repository.saveSession(session);
        patientNotifier.notifyUser(patient.getId(), "PRENOTAZIONE",
                "Seduta " + session.getTherapyName() + " prenotata per " + startTime);
        return session;
    }

    public Session rescheduleSession(Persona actor, String sessionId, LocalDateTime newStartTime, LocalDate today) {
        if (actor == null || (!actor.canRescheduleRestricted() && !actor.canRescheduleUnrestricted())) {
            throw new IllegalStateException("Solo Segreteria o Amministratore possono riprogrammare le sedute.");
        }
        Session session = requireBookedSession(sessionId);
        RehabPlan plan = repository.findPlanById(session.getPlanId())
                .orElseThrow(() -> new IllegalArgumentException("Piano non trovato."));
        if (!actor.canRescheduleUnrestricted()) {
            if (plan.getStatus() != PlanStatus.IN_PROGRESS) {
                throw new InvalidPlanStateException("La Segreteria può riprogrammare solo sedute di piani InProgress.");
            }
            if (!newStartTime.toLocalDate().isAfter(today)) {
                throw new IllegalArgumentException("La Segreteria può riprogrammare solo verso date future rispetto a oggi.");
            }
        }
        if (!isJointSlotAvailable(session.getPhysioId(), session.getResourceId(), session.getPatientId(), newStartTime, session.getId())) {
            throw new ResourceConflictException("Conflitto 45 min sullo slot selezionato.");
        }
        session.setStartTime(newStartTime);
        repository.saveSession(session);
        patientNotifier.notifyUser(session.getPatientId(), "RIPROGRAMMAZIONE",
                "Seduta " + session.getTherapyName() + " spostata a " + newStartTime);
        return session;
    }

    public void deleteSession(Persona actor, String sessionId) {
        if (actor == null || !actor.canDeleteSessions()) {
            throw new IllegalStateException("Ruolo non autorizzato ad eliminare sedute.");
        }
        repository.deleteSession(sessionId);
    }

    public Session recordSessionOutcome(Persona actor, String sessionId, double romFlexion, double romExtension,
                                        int painNrs, Double lsiPercent, boolean complication, String notes) {
        if (actor == null || !actor.canBookSessions()) {
            throw new IllegalStateException("Ruolo non autorizzato alla registrazione esiti seduta.");
        }
        validateMeasurements(romFlexion, romExtension, painNrs, lsiPercent);
        Session session = requireBookedSession(sessionId);
        RehabPlan plan = repository.findPlanById(session.getPlanId())
                .orElseThrow(() -> new IllegalArgumentException("Piano non trovato."));
        Double previousFlexion = findPreviousFlexion(plan.getId());

        session.setStatus(Session.Status.COMPLETED);
        session.setRomFlexion(romFlexion);
        session.setRomExtension(romExtension);
        session.setPainNrs(painNrs);
        session.setLsiPercent(lsiPercent);
        session.setComplicationReported(complication);
        session.setNotes(notes);
        repository.saveSession(session);

        if (plan.getCurrentPhase() != null) {
            plan.getCurrentPhase().setCompletedSessions(plan.getCurrentPhase().getCompletedSessions() + 1);
            repository.savePlan(plan);
        }
        checkAndRaiseClinicalAlerts(plan, session, previousFlexion);
        return session;
    }

    public HomeExercise assignExercise(Persona actor, String patientId, String planId,
                                       String title, String description, String imageUrl, int difficulty) {
        if (actor == null || !actor.canAssignExercises()) {
            throw new IllegalStateException("Solo Fisioterapista o Amministratore possono assegnare esercizi.");
        }
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Il titolo dell'esercizio è obbligatorio.");
        }
        HomeExercise exercise = new HomeExercise(
                "EXR-" + UUID.randomUUID().toString().substring(0, 8),
                patientId, actor.getId(), planId, title.trim(),
                description != null ? description.trim() : "", imageUrl, difficulty);
        repository.saveExercise(exercise);
        patientNotifier.notifyUser(patientId, "ESERCIZIO",
                "Nuovo esercizio domiciliare assegnato: " + exercise.getTitle());
        return exercise;
    }

    public void deleteExercise(Persona actor, String exerciseId) {
        if (actor == null || !actor.canAssignExercises()) {
            throw new IllegalStateException("Ruolo non autorizzato alla rimozione esercizi.");
        }
        HomeExercise ex = repository.findExerciseById(exerciseId)
                .orElseThrow(() -> new IllegalArgumentException("Esercizio non trovato."));
        if (actor.getRole() == Role.PHYSIO && !ex.getPhysioId().equals(actor.getId())) {
            throw new IllegalStateException("Il fisioterapista può rimuovere solo i propri esercizi.");
        }
        repository.deleteExercise(exerciseId);
    }

    public SessionPackage issuePackage(Persona actor, String patientId, String name, int totalSessions, LocalDate expiryDate) {
        requirePackageManager(actor);
        if (expiryDate == null) {
            throw new IllegalArgumentException("Data di scadenza obbligatoria.");
        }
        SessionPackage pkg = new SessionPackage(
                "PKG-" + UUID.randomUUID().toString().substring(0, 8),
                patientId, name != null && !name.isBlank() ? name.trim() : "Pacchetto Riabilitazione",
                totalSessions, expiryDate);
        repository.savePackage(pkg);
        return pkg;
    }

    public SessionPackage renewPackage(Persona actor, String packageId, int extraSessions, LocalDate newExpiryDate) {
        requirePackageManager(actor);
        SessionPackage pkg = repository.findPackageById(packageId)
                .orElseThrow(() -> new IllegalArgumentException("Pacchetto non trovato."));
        pkg.renew(extraSessions, newExpiryDate);
        repository.savePackage(pkg);
        return pkg;
    }

    public List<Session> listSessionsForActor(Persona actor) {
        if (actor == null) return List.of();
        return switch (actor.getRole()) {
            case PATIENT -> repository.findSessionsByPatient(actor.getId());
            case PHYSIO -> repository.findSessionsByPhysio(actor.getId());
            case DOCTOR, SECRETARY, ADMIN -> repository.findAllSessions();
        };
    }

    public List<HomeExercise> listExercisesForActor(Persona actor) {
        if (actor == null) return List.of();
        if (actor.getRole() == Role.PATIENT) {
            return repository.findExercisesByPatient(actor.getId());
        }
        return repository.findAllExercises();
    }

    public List<SessionPackage> listPackagesForActor(Persona actor) {
        if (actor == null || actor.getRole() == Role.DOCTOR) return List.of();
        if (actor.getRole() == Role.PATIENT) {
            return repository.findPackagesByPatient(actor.getId());
        }
        return repository.findAllPackages();
    }

    public List<Resource> listResources() {
        return repository.findAllResources();
    }

    private void requirePackageManager(Persona actor) {
        if (actor == null || !actor.canManagePackages()) {
            throw new IllegalStateException("Solo Segreteria o Amministratore possono gestire i pacchetti sedute.");
        }
    }

    private Session requireBookedSession(String sessionId) {
        Session session = repository.findSessionById(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("Seduta non trovata."));
        if (session.getStatus() != Session.Status.BOOKED) {
            throw new InvalidPlanStateException("Solo una seduta Prenotata può cambiare stato.");
        }
        return session;
    }

    private void checkAndRaiseClinicalAlerts(RehabPlan plan, Session session, Double previousFlexion) {
        List<String> triggers = new ArrayList<>();
        if (session.getPainNrs() >= plan.getPainAlertThreshold()) {
            triggers.add("Dolore NRS " + session.getPainNrs() + "/10 >= soglia " + plan.getPainAlertThreshold());
        }
        if (previousFlexion != null && (previousFlexion - session.getRomFlexion()) >= plan.getRomDropThreshold()) {
            triggers.add("Calo flessione di " + round2(previousFlexion - session.getRomFlexion()) + "°");
        }
        if (session.isComplicationReported()) {
            triggers.add("Complicanza segnalata dal fisioterapista");
        }
        if (!triggers.isEmpty()) {
            ClinicalAlert alert = new ClinicalAlert(
                    "ALT-" + UUID.randomUUID().toString().substring(0, 8),
                    plan.getId(), plan.getPatientId(), plan.getDoctorId(),
                    "Esito seduta " + session.getId(),
                    String.join(" · ", triggers));
            repository.saveAlert(alert);
            doctorNotifier.notifyDoctor(plan.getDoctorId(), "ALERT_CLINICO", alert.getMessage());
        }
    }

    private Double findPreviousFlexion(String planId) {
        return repository.findSessionsByPlan(planId).stream()
                .filter(s -> s.getStatus() == Session.Status.COMPLETED && s.getRomFlexion() != null)
                .max(Comparator.comparing(Session::getStartTime))
                .map(Session::getRomFlexion)
                .orElse(null);
    }

    private void validateMeasurements(double flexion, double extension, int pain, Double lsi) {
        if (flexion < -30 || flexion > 180 || extension < -30 || extension > 180) {
            throw new IllegalArgumentException("Valore ROM fuori intervallo [-30°, 180°].");
        }
        if (pain < 0 || pain > 10) {
            throw new IllegalArgumentException("Il dolore NRS deve essere compreso tra 0 e 10.");
        }
        if (lsi != null && (lsi < 0 || lsi > 150)) {
            throw new IllegalArgumentException("LSI deve essere compreso tra 0% e 150%.");
        }
    }

    private static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}