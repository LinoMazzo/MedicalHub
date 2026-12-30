package com.medicalhub.core;

import com.medicalhub.core.identity.DoctorRole;
import com.medicalhub.core.identity.PatientRole;
import com.medicalhub.core.identity.Persona;
import com.medicalhub.core.identity.PhysioRole;
import com.medicalhub.core.identity.Role;
import com.medicalhub.core.identity.SecretaryRole;
import com.medicalhub.core.service.AuthService;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AuthPlayerRoleTest {

    @Test
    void playerRoleDynamicAssignmentAndAdminExclusiveStaffCreationWork() {
        InMemoryTestRepo repo = new InMemoryTestRepo();
        AuthService auth = new AuthService(repo);

        Persona admin = auth.registerAdminWithCode("admin", "pass1234", "Super Admin", AuthService.ADMIN_REGISTRATION_CODE);
        Persona doc = auth.createStaffAccount(admin, "dr.rossi", "pass1234", "Elena Rossi", Role.DOCTOR, "Sport", "ORD-1");
        Persona physio = auth.createStaffAccount(admin, "fisio.bianchi", "pass1234", "Marco Bianchi", Role.PHYSIO, "Ortopedia", "FNO-2");
        Persona sec = auth.createStaffAccount(admin, "segreteria", "pass1234", "Giulia Neri", Role.SECRETARY, "Accettazione", "");
        Persona pat = auth.registerPatientSelf("luca.verdi", "pass1234", "Luca Verdi",
                "VRDLCU98M12A794K", "Calcio", doc.getId(), physio.getId());

        assertTrue(doc.getRole(DoctorRole.class).isPresent());
        assertTrue(physio.getRole(PhysioRole.class).isPresent());
        assertTrue(sec.getRole(SecretaryRole.class).isPresent());
        assertTrue(pat.getRole(PatientRole.class).isPresent());

        assertTrue(admin.canCreateStaff());
        assertFalse(sec.canCreateStaff());
        assertFalse(doc.canManagePackages());
        assertTrue(sec.canManagePackages());
        assertFalse(physio.canViewCertificate(true));
        assertTrue(pat.canViewCertificate(true));
        assertFalse(pat.canViewCertificate(false));
        assertTrue(sec.canAccessDatabase());
        assertThrows(IllegalStateException.class,
                () -> auth.createStaffAccount(sec, "illegal", "pass1234", "No", Role.DOCTOR, "", ""));

        // Multi-ruolo dinamico (Player-Role): il medico diventa anche Paziente
        auth.assignAdditionalRole(admin, doc.getId(), new PatientRole("RSSELE80A41A794X", "Tennis"));
        assertTrue(doc.hasRole(Role.DOCTOR));
        assertTrue(doc.hasRole(Role.PATIENT));
        assertEquals(2, doc.getRoles().size());
        assertTrue(doc.canManagePlans());
    }
}