package com.medicalhub.core;

import com.medicalhub.core.exception.ResourceConflictException;
import com.medicalhub.core.service.ClinicalMonitoringService;
import com.medicalhub.core.clinical.HomeExercise;
import com.medicalhub.core.clinical.RehabPlan;
import com.medicalhub.core.clinical.Session;
import com.medicalhub.core.identity.AdminRole;
import com.medicalhub.core.identity.DoctorRole;
import com.medicalhub.core.identity.PatientRole;
import com.medicalhub.core.identity.Persona;
import com.medicalhub.core.identity.PhysioRole;
import com.medicalhub.core.identity.SecretaryRole;
import com.medicalhub.core.operations.ClinicalRequest;
import com.medicalhub.core.operations.Resource;
import com.medicalhub.core.operations.SessionPackage;
import com.medicalhub.core.observer.DoctorAlertNotifier;
import com.medicalhub.core.observer.PatientReminderNotifier;
import com.medicalhub.core.service.BookingService;
import com.medicalhub.core.service.PlanService;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BookingAndPackagesTest {

    @Test
    void bookingPackagesPhysioSelfLockWeekdayAlternativesAndExercisesWork() {
        InMemoryTestRepo repo = new InMemoryTestRepo();
        DoctorAlertNotifier docN = new DoctorAlertNotifier();
        PatientReminderNotifier patN = new PatientReminderNotifier();
        Persona doc = new Persona("DOC-1", "doc", "pw", "Dr. Rossi", new DoctorRole("Sport", "ORD-1"));
        Persona physio = new Persona("PHY-1", "phy", "pw", "Marco Bianchi", new PhysioRole("Ortho", "FNO-1"));
        Persona otherPhysio = new Persona("PHY-2", "phy2", "pw", "Laura Verdi", new PhysioRole("Ortho", "FNO-2"));
        Persona sec = new Persona("SEC-1", "sec", "pw", "Giulia Neri", new SecretaryRole("Accettazione"));
        Persona admin = new Persona("ADM-1", "adm", "pw", "Admin", new AdminRole("ADMIN-2026"));
        PatientRole patRole = new PatientRole("CNTSRA01D55A794Z", "Volley");
        patRole.setAssignedDoctorId(doc.getId());
        patRole.setAssignedPhysioId(physio.getId());
        Persona pat = new Persona("PAT-1", "pat", "pw", "Sara Conti", patRole);
        repo.savePerson(doc);
        repo.savePerson(physio);
        repo.savePerson(otherPhysio);
        repo.savePerson(sec);
        repo.savePerson(admin);
        repo.savePerson(pat);
        repo.saveResource(new Resource("RES-1", "Box Tecar", "Tecar", 1, true));

        PlanService ps = new PlanService(repo, docN, patN);
        BookingService bs = new BookingService(repo, docN, patN);
        ClinicalMonitoringService ms = new ClinicalMonitoringService(repo, docN, patN, ps);

        RehabPlan plan = ps.createDraftPlan(doc, pat.getId(), doc.getId(), "Spalla", "Diag", "Spalla", "Destra", 80, 5, 60, 8);
        assertEquals(8, plan.getTotalPlannedSessions());
        ps.prescribePlan(doc, plan.getId());
        ps.startPlanInProgress(doc, plan.getId());

        // Il fisioterapista non può prenotare indicando un altro fisioterapista
        LocalDateTime slot = LocalDateTime.of(2026, 6, 12, 19, 0); // Venerdì 19:00
        assertThrows(IllegalStateException.class,
                () -> bs.bookSession(physio, plan.getId(), otherPhysio.getId(), "RES-1", "Tecar", slot));

        // Emissione pacchetto sedute + auto-scalatura alla prenotazione del fisioterapista su se stesso
        SessionPackage pkg = bs.issuePackage(sec, pat.getId(), "Pack 5", 5, LocalDate.of(2026, 12, 31));
        Session s = bs.bookSession(physio, plan.getId(), physio.getId(), "RES-1", "Tecar", slot);
        assertEquals(physio.getId(), s.getPhysioId());
        assertEquals(pkg.getId(), s.getPackageIdUsed());
        assertEquals(4, repo.findPackageById(pkg.getId()).orElseThrow().getRemainingSessions());

        // Conflitto 45 minuti + slot alternativi SOLO nei giorni feriali (salta sabato/domenica -> lunedì 08:00)
        assertThrows(ResourceConflictException.class,
                () -> bs.bookSession(physio, plan.getId(), physio.getId(), "RES-1", "Tecar", slot.plusMinutes(30)));
        List<LocalDateTime> alts = bs.proposeAlternativeSlots(physio.getId(), "RES-1", pat.getId(), slot);
        assertFalse(alts.isEmpty());
        assertTrue(alts.stream().noneMatch(dt ->
                dt.getDayOfWeek() == DayOfWeek.SATURDAY || dt.getDayOfWeek() == DayOfWeek.SUNDAY));
        assertEquals(DayOfWeek.MONDAY, alts.get(0).getDayOfWeek());

        // Segreteria non può riprogrammare nel passato, Admin sì
        LocalDate today = LocalDate.of(2026, 6, 5);
        assertThrows(IllegalArgumentException.class,
                () -> bs.rescheduleSession(sec, s.getId(), LocalDateTime.of(2026, 6, 4, 11, 0), today));
        bs.rescheduleSession(admin, s.getId(), LocalDateTime.of(2026, 6, 4, 11, 0), today);
        bs.rescheduleSession(sec, s.getId(), LocalDateTime.of(2026, 6, 15, 11, 0), today);

        // Esercizi domiciliari (difficoltà 1-3)
        HomeExercise ex = bs.assignExercise(physio, pat.getId(), plan.getId(), "Squat bipodalico",
                "3 serie da 12 ripetizioni", "https://example.org/squat.png", 2);
        assertEquals(1, bs.listExercisesForActor(pat).size());
        bs.deleteExercise(physio, ex.getId());
        assertEquals(0, bs.listExercisesForActor(pat).size());

        // Richiesta DELETE_SESSION approvata annulla la seduta
        ClinicalRequest req = ms.createRequest(pat, ClinicalRequest.Type.DELETE_SESSION, plan.getId(), s.getId(), "Imprevisto");
        ms.decideRequest(physio, req.getId(), true, LocalDateTime.of(2026, 6, 15, 8, 0));
        assertEquals(Session.Status.CANCELLED, repo.findSessionById(s.getId()).orElseThrow().getStatus());
    }
}