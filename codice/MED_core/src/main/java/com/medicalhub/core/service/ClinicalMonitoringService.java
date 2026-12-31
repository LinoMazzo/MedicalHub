package com.medicalhub.core.service;

import com.medicalhub.core.exception.InvalidPlanStateException;
import com.medicalhub.core.identity.Persona;
import com.medicalhub.core.clinical.PlanStatus;
import com.medicalhub.core.clinical.Questionnaire;
import com.medicalhub.core.clinical.RehabPlan;
import com.medicalhub.core.clinical.Session;
import com.medicalhub.core.identity.Role;
import com.medicalhub.core.observer.DoctorAlertNotifier;
import com.medicalhub.core.observer.PatientReminderNotifier;
import com.medicalhub.core.operations.ClinicalAlert;
import com.medicalhub.core.operations.ClinicalRequest;
import com.medicalhub.core.repository.MedicalHubRepository;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

/**
 * Servizio dedicato a monitoraggio clinico, questionari NRS, richieste tra ruoli, alert e promemoria.
 */
public class ClinicalMonitoringService {
    private static final long STALLED_PLAN_DAYS = 14;

    private final MedicalHubRepository repository;
    private final DoctorAlertNotifier doctorNotifier;
    private final PatientReminderNotifier patientNotifier;
    private final PlanService planService;

    public ClinicalMonitoringService(MedicalHubRepository repository,
                                     DoctorAlertNotifier doctorNotifier,
                                     PatientReminderNotifier patientNotifier,
                                     PlanService planService) {
        this.repository = repository;
        this.doctorNotifier = doctorNotifier;
        this.patientNotifier = patientNotifier;
        this.planService = planService;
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
        validateRequestCreation(actor, type, plan);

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
        validateDecisionPermissions(actor, req);

        req.setStatus(approved ? ClinicalRequest.Status.APPROVED : ClinicalRequest.Status.REJECTED);
        repository.saveRequest(req);

        if (approved) {
            applyApprovedRequestEffect(req);
        }
        patientNotifier.notifyUser(req.getRequesterId(), "ESITO_RICHIESTA",
                req.getType().getLabel() + " -> " + req.getStatus().getLabel());
        return req;
    }

    public void resolveAlert(Persona actor, String alertId, ClinicalAlert.Outcome outcome) {
        if (actor == null || !actor.canManagePlans()) {
            throw new IllegalStateException("Solo Medico e Amministratore possono gestire gli alert.");
        }
        if (outcome == ClinicalAlert.Outcome.APERTO) {
            throw new IllegalArgumentException("Selezionare un esito di chiusura valido.");
        }
        ClinicalAlert alert = repository.findAlertById(alertId)
                .orElseThrow(() -> new IllegalArgumentException("Alert non trovato."));
        alert.setOutcome(outcome);
        repository.saveAlert(alert);
        if (outcome == ClinicalAlert.Outcome.SOSPENSIONE_PIANO) {
            planService.suspendPlan(actor, alert.getPlanId(), "Sospensione da alert " + alertId);
        }
    }

    public int triggerReminders(LocalDateTime now) {
        int sent = notifyUpcomingSessions(now);
        for (RehabPlan plan : repository.findAllPlans()) {
            if (plan.getStatus() == PlanStatus.IN_PROGRESS) {
                patientNotifier.notifyUser(plan.getPatientId(), "SOLLECITO_NRS",
                        "Compila il questionario NRS periodico per il piano " + plan.getTitle() + ".");
                sent++;
                if (isPlanStalled(plan, now)) {
                    doctorNotifier.notifyDoctor(plan.getDoctorId(), "PIANO_FERMO",
                            "Piano " + plan.getTitle() + " fermo da oltre " + STALLED_PLAN_DAYS + " giorni senza sedute recenti.");
                    sent++;
                }
            }
        }
        return sent;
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

    private void validateRequestCreation(Persona actor, ClinicalRequest.Type type, RehabPlan plan) {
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
    }

    private void validateDecisionPermissions(Persona actor, ClinicalRequest req) {
        if (req.getType() == ClinicalRequest.Type.DELETE_SESSION) {
            if (!actor.hasRole(Role.PHYSIO) && !actor.hasRole(Role.SECRETARY) && !actor.hasRole(Role.ADMIN)) {
                throw new IllegalStateException("Solo Fisioterapista, Segreteria o Admin possono gestire annullamenti seduta.");
            }
            return;
        }
        if (!actor.hasRole(Role.DOCTOR) && !actor.hasRole(Role.ADMIN)) {
            throw new IllegalStateException("Solo il Medico o l'Admin possono approvare questa richiesta.");
        }
    }

    private void applyApprovedRequestEffect(ClinicalRequest req) {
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

    private int notifyUpcomingSessions(LocalDateTime now) {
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
        return sent;
    }

    private boolean isPlanStalled(RehabPlan plan, LocalDateTime now) {
        long daysSinceStateUpdate = ChronoUnit.DAYS.between(plan.getStateUpdatedAt(), now);
        boolean hasRecentSession = repository.findSessionsByPlan(plan.getId()).stream()
                .anyMatch(s -> ChronoUnit.DAYS.between(s.getStartTime(), now) < STALLED_PLAN_DAYS);
        return daysSinceStateUpdate >= STALLED_PLAN_DAYS && !hasRecentSession;
    }

    private RehabPlan requirePlan(String planId) {
        return repository.findPlanById(planId)
                .orElseThrow(() -> new IllegalArgumentException("Piano non trovato: " + planId));
    }
}