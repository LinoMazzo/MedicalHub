package com.medicalhub.core;

import com.medicalhub.core.exception.InvalidPlanStateException;
import com.medicalhub.core.service.ClinicalMonitoringService;
import com.medicalhub.core.clinical.Certificate;
import com.medicalhub.core.clinical.PlanStatus;
import com.medicalhub.core.clinical.RehabPlan;
import com.medicalhub.core.clinical.Session;
import com.medicalhub.core.identity.DoctorRole;
import com.medicalhub.core.identity.PatientRole;
import com.medicalhub.core.identity.Persona;
import com.medicalhub.core.identity.PhysioRole;
import com.medicalhub.core.operations.ClinicalRequest;
import com.medicalhub.core.operations.Resource;
import com.medicalhub.core.observer.DoctorAlertNotifier;
import com.medicalhub.core.observer.PatientReminderNotifier;
import com.medicalhub.core.service.BookingService;
import com.medicalhub.core.service.PlanService;
import java.time.LocalDateTime;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RehabPlanStateTest {

    @Test
    void fullLifecycleLsiCascadeDeleteNrsAlertAndStalledReminderWork() {
        InMemoryTestRepo repo = new InMemoryTestRepo();
        DoctorAlertNotifier docN = new DoctorAlertNotifier();
        PatientReminderNotifier patN = new PatientReminderNotifier();
        docN.addListener(repo::saveNotification);
        patN.addListener(repo::saveNotification);

        Persona doc = new Persona("DOC-1", "doc", "pw", "Dr. Rossi", new DoctorRole("Sport", "ORD-1"));
        Persona physio = new Persona("PHY-1", "phy", "pw", "Marco Bianchi", new PhysioRole("Ortho", "FNO-1"));
        PatientRole patRole = new PatientRole("CNTSRA01D55A794Z", "Volley");
        patRole.setAssignedDoctorId(doc.getId());
        patRole.setAssignedPhysioId(physio.getId());
        Persona pat = new Persona("PAT-1", "pat", "pw", "Sara Conti", patRole);
        repo.savePerson(doc);
        repo.savePerson(physio);
        repo.savePerson(pat);
        repo.saveResource(new Resource("RES-1", "Palestra", "Palestra", 2, true));

        PlanService planService = new PlanService(repo, docN, patN);
        BookingService bookingService = new BookingService(repo, docN, patN);
        ClinicalMonitoringService ms = new ClinicalMonitoringService(repo, docN, patN, planService);

        RehabPlan plan = planService.createDraftPlan(doc, pat.getId(), doc.getId(), "Post-Op LCA",
                "LCA destro", "Ginocchio", "Destro", 65.0, 6, 45.0, 12);
        assertEquals(PlanStatus.DRAFT, plan.getStatus());
        assertEquals(12, plan.getTotalPlannedSessions());

        planService.prescribePlan(doc, plan.getId());
        assertEquals(PlanStatus.PRESCRIBED, plan.getStatus());

        planService.startPlanInProgress(doc, plan.getId());
        assertEquals(PlanStatus.IN_PROGRESS, plan.getStatus());

        // Scheduler segnala piano fermo dopo 14 giorni senza sedute recenti
        plan.setStateUpdatedAt(LocalDateTime.now().minusDays(20));
        repo.savePlan(plan);
        int sent = ms.triggerReminders(LocalDateTime.now());
        assertTrue(sent >= 2);
        assertTrue(repo.findNotificationsByRecipient(doc.getId()).stream().anyMatch(n -> n.contains("PIANO_FERMO")));

        double lsi = PlanService.calculateLsi(92.0, 100.0);
        assertEquals(92.0, lsi);

        // Paziente invia questionario NRS alto -> alert automatico al Medico
        ms.submitQuestionnaire(pat, plan.getId(), 8, 5, "Dolore acuto");
        assertEquals(1, repo.findAlertsByDoctor(doc.getId()).size());

        // Paziente non può inviare MODIFY_PLAN
        assertThrows(IllegalStateException.class,
                () -> ms.createRequest(pat, ClinicalRequest.Type.MODIFY_PLAN, plan.getId(), null, "Cambio"));

        Certificate cert = planService.completeAndIssueClearance(doc, plan.getId(),
                Map.of("ROM_FLESSIONE", 135.0, "DOLORE_NRS", 1.0, "LSI_QUADRICIPITE", lsi));
        assertEquals(PlanStatus.CLEARED, repo.findPlanById(plan.getId()).orElseThrow().getStatus());
        assertTrue(planService.findCertificateForActor(pat, plan.getId()).isPresent());
        assertThrows(IllegalStateException.class, () -> planService.findCertificateForActor(physio, plan.getId()));
        assertNotNull(cert.id());

        // Verifica cascade delete su un secondo piano con seduta collegata
        RehabPlan temp = planService.createDraftPlan(doc, pat.getId(), doc.getId(), "Spalla",
                "Tendinopatia", "Spalla", "Sinistra", 90.0, 5, 50.0, 6);
        planService.prescribePlan(doc, temp.getId());
        planService.startPlanInProgress(doc, temp.getId());
        Session s = bookingService.bookSession(physio, temp.getId(), physio.getId(), "RES-1", "Tecar",
                LocalDateTime.of(2026, 6, 15, 10, 0));
        assertTrue(repo.findSessionById(s.getId()).isPresent());
        planService.deletePlanCascade(doc, temp.getId());
        assertTrue(repo.findPlanById(temp.getId()).isEmpty());
        assertTrue(repo.findSessionById(s.getId()).isEmpty());
    }

    @Test
    void cannotPrescribeDuplicateJointAndSide() {
        InMemoryTestRepo repo = new InMemoryTestRepo();
        Persona doc = new Persona("DOC-1", "doc", "pw", "Dr. Rossi", new DoctorRole("Sport", "ORD-1"));
        repo.savePerson(doc);
        PlanService ps = new PlanService(repo, new DoctorAlertNotifier(), new PatientReminderNotifier());
        RehabPlan p1 = ps.createDraftPlan(doc, "PAT-1", doc.getId(), "LCA", "Diag", "Ginocchio", "Destro", 60, 5, 40, 6);
        ps.prescribePlan(doc, p1.getId());
        RehabPlan p2 = ps.createDraftPlan(doc, "PAT-1", doc.getId(), "Menisco", "Diag2", "Ginocchio", "Destro", 70, 4, 50, 6);
        assertThrows(InvalidPlanStateException.class, () -> ps.prescribePlan(doc, p2.getId()));
    }
}