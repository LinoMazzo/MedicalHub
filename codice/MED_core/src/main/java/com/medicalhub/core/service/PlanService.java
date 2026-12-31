package com.medicalhub.core.service;

import com.medicalhub.core.exception.InvalidPlanStateException;
import com.medicalhub.core.clinical.Certificate;
import com.medicalhub.core.clinical.ExitCriterion;
import com.medicalhub.core.clinical.PlanStatus;
import com.medicalhub.core.clinical.RehabPhase;
import com.medicalhub.core.clinical.RehabPlan;
import com.medicalhub.core.clinical.Session;
import com.medicalhub.core.identity.Persona;
import com.medicalhub.core.identity.Role;
import com.medicalhub.core.observer.DoctorAlertNotifier;
import com.medicalhub.core.observer.PatientReminderNotifier;
import com.medicalhub.core.repository.MedicalHubRepository;
import com.medicalhub.core.state.RehabPlanState;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Servizio per piani riabilitativi (State Pattern), LSI, certificati, questionari NRS e richieste.
 */
public class PlanService {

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

    public List<RehabPlan> listPlansForActor(Persona actor) {
        if (actor == null) return List.of();
        if (actor.getRole() == Role.PATIENT) {
            return repository.findPlansByPatient(actor.getId());
        }
        return repository.findAllPlans();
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