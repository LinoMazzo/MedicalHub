package com.medicalhub.core.service;

import com.medicalhub.core.exception.InvalidPlanStateException;
import com.medicalhub.core.model.clinical.Certificate;
import com.medicalhub.core.model.clinical.ExitCriterion;
import com.medicalhub.core.model.clinical.PlanStatus;
import com.medicalhub.core.model.clinical.Questionnaire;
import com.medicalhub.core.model.clinical.RehabPhase;
import com.medicalhub.core.model.clinical.RehabPlan;
import com.medicalhub.core.model.clinical.Session;
import com.medicalhub.core.model.identity.Persona;
import com.medicalhub.core.model.identity.Role;
import com.medicalhub.core.model.operations.ClinicalAlert;
import com.medicalhub.core.model.operations.ClinicalRequest;
import com.medicalhub.core.observer.DoctorAlertNotifier;
import com.medicalhub.core.observer.PatientReminderNotifier;
import com.medicalhub.core.repository.MedicalHubRepository;
import com.medicalhub.core.state.RehabPlanState;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Servizio per piani riabilitativi (State Pattern), LSI, certificati, questionari NRS e richieste.
 */
public class PlanService {
    private static final long STALLED_PLAN_DAYS = 14;

    private final MedicalHubRepository repository;
    private final DoctorAlertNotifier doctorNotifier;
    private final PatientReminderNotifier patientNotifier;

    public PlanService(MedicalHubRepository repository,
                       DoctorAlertNotifier doctorNotifier,
                       PatientReminderNotifier patientNotifier) {
        this.repository = repository;
        this.doctorNotifier = doctorNotifier;
        this.patientNotifier = patientNotifier;
    }

    public RehabPlan createDraftPlan(Persona actor, String patientId, String doctorId, String protocolName,
                                     String diagnosis, String joint, String side,
                                     double baselineRom, int baselinePain, double baselineStrength,
                                     int plannedSessions) {
        requirePlanManager(actor);
        validateClinicalRanges(baselineRom, baselinePain);
        if (plannedSessions < 1) {
            throw new IllegalArgumentException("Il numero di sedute pianificate deve essere almeno 1.");
        }
        String resolvedDoctorId = actor.getRole() == Role.DOCTOR ? actor.getId() : doctorId;
        RehabPlan plan = new RehabPlan();
        plan.setId("PLN-" + UUID.randomUUID().toString().substring(0, 8));
        plan.setPatientId(patientId);
        plan.setDoctorId(resolvedDoctorId);
        plan.setTitle(protocolName != null && !protocolName.isBlank() ? protocolName.trim() : "Piano Personalizzato");
        plan.setDiagnosis(diagnosis != null ? diagnosis.trim() : "");
        plan.setJoint(joint != null ? joint.trim() : "");
        plan.setSide(side != null ? side.trim() : "");
        plan.setBaselineRom(baselineRom);
        plan.setBaselinePain(baselinePain);
        plan.setBaselineStrength(baselineStrength);
        plan.setStatus(PlanStatus.DRAFT);
        if ("Post-Op LCA".equalsIgnoreCase(plan.getTitle())) {
            applyPostOpLcaTemplate(plan, plannedSessions);
        } else {
            plan.getPhases().add(new RehabPhase("PHS-1", 0, "Fase 1: Recupero iniziale",
                    plannedSessions, List.of("Fisioterapia manuale", "Laser"), 115.0, 4));
            plan.getExitCriteria().add(new ExitCriterion("CRT-1", "ROM_FLESSIONE", ExitCriterion.Operator.GE, 120.0));
            plan.getExitCriteria().add(new ExitCriterion("CRT-2", "DOLORE_NRS", ExitCriterion.Operator.LE, 2.0));
        }
        repository.savePlan(plan);
        return plan;
    }

    public void deletePlanCascade(Persona actor, String planId) {
        requirePlanManager(actor);
        RehabPlan plan = requirePlan(planId);
        requireDoctorOwnershipOrAdmin(actor, plan);
        repository.deleteSessionsByPlan(planId);
        repository.deletePlan(planId);
    }

    public RehabPlan prescribePlan(Persona actor, String planId) {
        requirePlanManager(actor);
        RehabPlan plan = requirePlan(planId);
        requireDoctorOwnershipOrAdmin(actor, plan);
        boolean conflict = repository.findPlansByPatient(plan.getPatientId()).stream()
                .anyMatch(other -> !other.getId().equals(plan.getId())
                        && other.getStatus().isOpen()
                        && other.getJoint().equalsIgnoreCase(plan.getJoint())
                        && other.getSide().equalsIgnoreCase(plan.getSide()));
        RehabPlanState.forStatus(plan.getStatus()).prescribe(plan, conflict);
        repository.savePlan(plan);
        patientNotifier.notifyUser(plan.getPatientId(), "STATO_PIANO",
                "Il piano " + plan.getTitle() + " è stato prescritto.");
        return plan;
    }

    public RehabPlan startPlanInProgress(Persona actor, String planId) {
        requirePlanManager(actor);
        RehabPlan plan = requirePlan(planId);
        requireDoctorOwnershipOrAdmin(actor, plan);
        RehabPlanState.forStatus(plan.getStatus()).startInProgress(plan);
        repository.savePlan(plan);
        patientNotifier.notifyUser(plan.getPatientId(), "STATO_PIANO",
                "Il piano " + plan.getTitle() + " è ora attivo (InProgress).");
        return plan;
    }

    public RehabPlan approveNextPhase(Persona actor, String planId, double currentRom, int currentPain) {
        requirePlanManager(actor);
        RehabPlan plan = requirePlan(planId);
        requireDoctorOwnershipOrAdmin(actor, plan);
        RehabPhase phase = plan.getCurrentPhase();
        boolean criteriaMet = phase != null && currentRom >= phase.getTargetRom() && currentPain <= phase.getTargetPain();
        RehabPlanState.forStatus(plan.getStatus()).approveNextPhase(plan, criteriaMet);
        repository.savePlan(plan);
        return plan;
    }

    public RehabPlan extendPhase(Persona actor, String planId, int extraSessions) {
        requirePlanManager(actor);
        RehabPlan plan = requirePlan(planId);
        requireDoctorOwnershipOrAdmin(actor, plan);
        RehabPlanState.forStatus(plan.getStatus()).extendPhase(plan, extraSessions);
        repository.savePlan(plan);
        return plan;
    }

    public RehabPlan suspendPlan(Persona actor, String planId, String reason) {
        requirePlanManager(actor);
        RehabPlan plan = requirePlan(planId);
        requireDoctorOwnershipOrAdmin(actor, plan);
        RehabPlanState.forStatus(plan.getStatus()).suspend(plan);
        cancelFutureBookedSessions(planId);
        repository.savePlan(plan);
        patientNotifier.notifyUser(plan.getPatientId(), "STATO_PIANO",
                "Piano sospeso: " + reason + ". Sedute future annullate.");
        return plan;
    }

    public RehabPlan resumePlan(Persona actor, String planId) {
        requirePlanManager(actor);
        RehabPlan plan = requirePlan(planId);
        requireDoctorOwnershipOrAdmin(actor, plan);
        RehabPlanState.forStatus(plan.getStatus()).resume(plan);
        repository.savePlan(plan);
        return plan;
    }

    public static double calculateLsi(double operatedValue, double healthyValue) {
        if (healthyValue <= 0) {
            throw new IllegalArgumentException("Il valore dell'arto sano deve essere > 0.");
        }
        return Math.round((operatedValue / healthyValue) * 1000.0) / 10.0;
    }

    public List<String> findUnmetExitCriteria(RehabPlan plan, Map<String, Double> measurements) {
        List<String> unmet = new ArrayList<>();
        for (ExitCriterion criterion : plan.getExitCriteria()) {
            Double actual = measurements.get(criterion.getParameter());
            if (!criterion.isSatisfied(actual)) {
                unmet.add(criterion.describe() + " (attuale: " + (actual == null ? "N/D" : actual) + ")");
            }
        }
        return unmet;
    }

    public RehabPlan completePlan(Persona actor, String planId, Map<String, Double> measurements) {
        requirePlanManager(actor);
        RehabPlan plan = requirePlan(planId);
        requireDoctorOwnershipOrAdmin(actor, plan);
        List<String> unmet = findUnmetExitCriteria(plan, measurements);
        if (!unmet.isEmpty()) {
            throw new InvalidPlanStateException("Criteri di uscita non superati: " + String.join("; ", unmet));
        }
        RehabPlanState.forStatus(plan.getStatus()).complete(plan, true);
        repository.savePlan(plan);
        return plan;
    }

    public Certificate issueClearance(Persona actor, String planId) {
        requirePlanManager(actor);
        RehabPlan plan = requirePlan(planId);
        requireDoctorOwnershipOrAdmin(actor, plan);
        RehabPlanState.forStatus(plan.getStatus()).clear(plan);
        repository.savePlan(plan);

        String certId = "CERT-" + UUID.randomUUID().toString().substring(0, 8);
        String summary = plan.getExitCriteria().stream()
                .map(ExitCriterion::describe)
                .reduce((a, b) -> a + "; " + b)
                .orElse("Tutti i criteri soddisfatti");
        String code = "MEDHUB-" + certId.substring(5).toUpperCase();
        Certificate cert = new Certificate(certId, planId, plan.getPatientId(),
                plan.getDoctorId(), LocalDateTime.now(), summary, code);
        repository.saveCertificate(cert);
        patientNotifier.notifyUser(plan.getPatientId(), "IDONEITA",
                "Certificato di idoneità disponibile (" + certId + ") per il piano " + plan.getTitle());
        return cert;
    }

    public Certificate completeAndIssueClearance(Persona actor, String planId, Map<String, Double> measurements) {
        completePlan(actor, planId, measurements);
        return issueClearance(actor, planId);
    }

    public Optional<Certificate> findCertificateForActor(Persona actor, String planId) {
        RehabPlan plan = requirePlan(planId);
        if (actor == null) {
            return Optional.empty();
        }
        if (actor.getRole() == Role.PATIENT && !plan.getPatientId().equals(actor.getId())) {
            throw new IllegalStateException("Il paziente può consultare solo i propri certificati.");
        }
        if (!actor.canViewCertificate(plan.getStatus() == PlanStatus.CLEARED)) {
            throw new IllegalStateException("Accesso al certificato PDF non consentito per il ruolo " + actor.getRole().getDisplayName());
        }
        return repository.findCertificateByPlan(planId);
    }

    public Questionnaire submitQuestionnaire(Persona actor, String planId, int painNrs, int mobilityScore, String notes) {
        if (painNrs < 0 || painNrs > 10 || mobilityScore < 0 || mobilityScore > 10) {
            throw new IllegalArgumentException("Dolore NRS e mobilità devono essere compresi tra 0 e 10.");
        }
        RehabPlan plan = requirePlan(planId);
        String patientId = actor.getRole() == Role.PATIENT ? actor.getId() : plan.getPatientId();
        if (actor.getRole() == Role.PATIENT && !plan.getPatientId().equals(actor.getId())) {
            throw new IllegalStateException("Non puoi compilare il questionario per un altro paziente.");
        }
        Questionnaire q = new Questionnaire(
                "QST-" + UUID.randomUUID().toString().substring(0, 8),
                planId, patientId, painNrs, mobilityScore, notes);
        repository.saveQuestionnaire(q);
        if (painNrs >= 7) {
            ClinicalAlert alert = new ClinicalAlert(
                    "ALT-" + UUID.randomUUID().toString().substring(0, 8),
                    planId, patientId, plan.getDoctorId(),
                    "Questionario NRS",
                    "Dolore NRS " + painNrs + "/10 (mobilità " + mobilityScore + "/10). " + (notes != null ? notes : ""));
            repository.saveAlert(alert);
            doctorNotifier.notifyDoctor(plan.getDoctorId(), "ALERT_CLINICO", alert.getMessage());
        }
        return q;
    }

    public ClinicalRequest createRequest(Persona actor, ClinicalRequest.Type type, String planId,
                                         String sessionId, String motivation) {
        if (motivation == null || motivation.isBlank()) {
            throw new IllegalArgumentException("La motivazione è obbligatoria.");
        }
        RehabPlan plan = requirePlan(planId);
        if (actor.getRole() == Role.PATIENT) {
            if (!plan.getPatientId().equals(actor.getId())) {
                throw new IllegalStateException("Il paziente può inviare richieste solo per i propri piani.");
            }
            if (type == ClinicalRequest.Type.MODIFY_PLAN) {
                throw new IllegalStateException("Il paziente non può richiedere modifiche al protocollo del piano.");
            }
        } else if (actor.getRole() == Role.PHYSIO && type != ClinicalRequest.Type.MODIFY_PLAN) {
            throw new IllegalStateException("Il fisioterapista invia proposte di tipo MODIFY_PLAN al Medico.");
        }

        String assigneeId = plan.getDoctorId();
        if (type == ClinicalRequest.Type.DELETE_SESSION && sessionId != null) {
            Session s = repository.findSessionById(sessionId)
                    .orElseThrow(() -> new IllegalArgumentException("Seduta non trovata."));
            assigneeId = s.getPhysioId();
        }
        ClinicalRequest req = new ClinicalRequest(
                "REQ-" + UUID.randomUUID().toString().substring(0, 8),
                type, planId, sessionId, actor.getId(), assigneeId, motivation.trim());
        repository.saveRequest(req);
        doctorNotifier.notifyDoctor(assigneeId, "RICHIESTA_" + type.name(),
                type.getLabel() + ": " + req.getMotivation());
        return req;
    }

    public ClinicalRequest decideRequest(Persona actor, String requestId, boolean approved, LocalDateTime now) {
        ClinicalRequest req = repository.findRequestById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Richiesta non trovata."));
        if (req.getStatus() != ClinicalRequest.Status.PENDING) {
            throw new InvalidPlanStateException("La richiesta è già stata gestita.");
        }
        if (req.getType() == ClinicalRequest.Type.DELETE_PLAN || req.getType() == ClinicalRequest.Type.MODIFY_PLAN) {
            if (actor.getRole() != Role.DOCTOR && actor.getRole() != Role.ADMIN) {
                throw new IllegalStateException("Solo il Medico o l'Admin possono approvare questa richiesta.");
            }
        } else if (req.getType() == ClinicalRequest.Type.DELETE_SESSION) {
            if (actor.getRole() != Role.PHYSIO && actor.getRole() != Role.SECRETARY && actor.getRole() != Role.ADMIN) {
                throw new IllegalStateException("Solo Fisioterapista, Segreteria o Admin possono gestire annullamenti seduta.");
            }
        }
        req.setStatus(approved ? ClinicalRequest.Status.APPROVED : ClinicalRequest.Status.REJECTED);
        repository.saveRequest(req);

        if (approved) {
            if (req.getType() == ClinicalRequest.Type.DELETE_PLAN) {
                repository.deleteSessionsByPlan(req.getPlanId());
                repository.deletePlan(req.getPlanId());
            } else if (req.getType() == ClinicalRequest.Type.DELETE_SESSION && req.getSessionId() != null) {
                repository.findSessionById(req.getSessionId()).ifPresent(session -> {
                    session.setStatus(Session.Status.CANCELLED);
                    repository.saveSession(session);
                });
            }
        }
        patientNotifier.notifyUser(req.getRequesterId(), "ESITO_RICHIESTA",
                req.getType().getLabel() + " -> " + req.getStatus().getLabel());
        return req;
    }

    public void resolveAlert(Persona actor, String alertId, ClinicalAlert.Outcome outcome) {
        requirePlanManager(actor);
        if (outcome == ClinicalAlert.Outcome.APERTO) {
            throw new IllegalArgumentException("Selezionare un esito di chiusura valido.");
        }
        ClinicalAlert alert = repository.findAlertById(alertId)
                .orElseThrow(() -> new IllegalArgumentException("Alert non trovato."));
        alert.setOutcome(outcome);
        repository.saveAlert(alert);
        if (outcome == ClinicalAlert.Outcome.SOSPENSIONE_PIANO) {
            suspendPlan(actor, alert.getPlanId(), "Sospensione da alert " + alertId);
        }
    }

    public int triggerReminders(LocalDateTime now) {
        int sent = 0;
        for (Session s : repository.findAllSessions()) {
            if (s.getStatus() == Session.Status.BOOKED) {
                long hours = ChronoUnit.HOURS.between(now, s.getStartTime());
                if (hours >= 0 && hours <= 24) {
                    patientNotifier.notifyUser(s.getPatientId(), "PROMEMORIA_24H",
                            "Promemoria visita " + s.getTherapyName() + " tra " + hours + "h.");
                    sent++;
                }
            }
        }
        for (RehabPlan plan : repository.findAllPlans()) {
            if (plan.getStatus() == PlanStatus.IN_PROGRESS) {
                patientNotifier.notifyUser(plan.getPatientId(), "SOLLECITO_NRS",
                        "Compila il questionario NRS periodico per il piano " + plan.getTitle() + ".");
                sent++;
                long daysSinceStateUpdate = ChronoUnit.DAYS.between(plan.getStateUpdatedAt(), now);
                boolean hasRecentSession = repository.findSessionsByPlan(plan.getId()).stream()
                        .anyMatch(s -> ChronoUnit.DAYS.between(s.getStartTime(), now) < STALLED_PLAN_DAYS);
                if (daysSinceStateUpdate >= STALLED_PLAN_DAYS && !hasRecentSession) {
                    doctorNotifier.notifyDoctor(plan.getDoctorId(), "PIANO_FERMO",
                            "Piano " + plan.getTitle() + " fermo da oltre " + STALLED_PLAN_DAYS + " giorni senza sedute recenti.");
                    sent++;
                }
            }
        }
        return sent;
    }

    public List<RehabPlan> listPlansForActor(Persona actor) {
        if (actor == null) return List.of();
        if (actor.getRole() == Role.PATIENT) {
            return repository.findPlansByPatient(actor.getId());
        }
        return repository.findAllPlans();
    }

    public List<Questionnaire> listQuestionnairesForActor(Persona actor) {
        if (actor == null) return List.of();
        if (actor.getRole() == Role.PATIENT) {
            return repository.findQuestionnairesByPatient(actor.getId());
        }
        return repository.findAllQuestionnaires();
    }

    public List<ClinicalRequest> listRequestsForActor(Persona actor) {
        if (actor == null) return List.of();
        if (actor.getRole() == Role.PATIENT) {
            return repository.findAllRequests().stream()
                    .filter(r -> r.getRequesterId().equals(actor.getId()))
                    .toList();
        }
        return repository.findAllRequests();
    }

    public List<ClinicalAlert> listAlertsForActor(Persona actor) {
        if (actor == null || actor.getRole() == Role.PATIENT) return List.of();
        if (actor.getRole() == Role.DOCTOR) {
            return repository.findAlertsByDoctor(actor.getId());
        }
        return repository.findAllAlerts();
    }

    private void requirePlanManager(Persona actor) {
        if (actor == null || !actor.canManagePlans()) {
            throw new IllegalStateException("Solo Medico e Amministratore possono gestire i piani.");
        }
    }

    private void requireDoctorOwnershipOrAdmin(Persona actor, RehabPlan plan) {
        if (actor.getRole() == Role.DOCTOR && !plan.getDoctorId().equals(actor.getId())) {
            throw new IllegalStateException("Il Medico può gestire solo i piani da lui prescritti.");
        }
    }

    private RehabPlan requirePlan(String planId) {
        return repository.findPlanById(planId)
                .orElseThrow(() -> new IllegalArgumentException("Piano non trovato: " + planId));
    }

    private void cancelFutureBookedSessions(String planId) {
        LocalDateTime now = LocalDateTime.now();
        for (Session s : repository.findSessionsByPlan(planId)) {
            if (s.getStatus() == Session.Status.BOOKED && s.getStartTime().isAfter(now)) {
                s.setStatus(Session.Status.CANCELLED);
                repository.saveSession(s);
            }
        }
    }

    private void applyPostOpLcaTemplate(RehabPlan plan, int totalPlannedSessions) {
        int p1 = Math.max(1, totalPlannedSessions / 3);
        int p2 = Math.max(1, totalPlannedSessions / 3);
        int p3 = Math.max(1, totalPlannedSessions - p1 - p2);
        plan.getPhases().add(new RehabPhase("PHS-1", 0, "Fase 1: Controllo edema e ROM iniziale",
                p1, List.of("Tecar", "Kinesiterapia passiva"), 95.0, 4));
        plan.getPhases().add(new RehabPhase("PHS-2", 1, "Fase 2: Rinforzo muscolare e propriocezione",
                p2, List.of("Palestra riabilitativa", "Idrokinesi"), 125.0, 2));
        plan.getPhases().add(new RehabPhase("PHS-3", 2, "Fase 3: Return to Sport",
                p3, List.of("Test isocinetico", "Campo riabilitativo"), 135.0, 1));
        plan.getExitCriteria().add(new ExitCriterion("CRT-1", "ROM_FLESSIONE", ExitCriterion.Operator.GE, 130.0));
        plan.getExitCriteria().add(new ExitCriterion("CRT-2", "DOLORE_NRS", ExitCriterion.Operator.LE, 2.0));
        plan.getExitCriteria().add(new ExitCriterion("CRT-3", "LSI_QUADRICIPITE", ExitCriterion.Operator.GE, 90.0));
    }

    private void validateClinicalRanges(double rom, int pain) {
        if (rom < -30 || rom > 180) {
            throw new IllegalArgumentException("Il ROM deve essere compreso tra -30° e 180°.");
        }
        if (pain < 0 || pain > 10) {
            throw new IllegalArgumentException("Il dolore NRS deve essere compreso tra 0 e 10.");
        }
    }
}