package com.medicalhub.core.service;

import com.medicalhub.core.model.identity.AdminRole;
import com.medicalhub.core.model.identity.DoctorRole;
import com.medicalhub.core.model.identity.PatientRole;
import com.medicalhub.core.model.identity.Persona;
import com.medicalhub.core.model.identity.PhysioRole;
import com.medicalhub.core.model.identity.Role;
import com.medicalhub.core.model.identity.SecretaryRole;
import com.medicalhub.core.model.identity.UserRole;
import com.medicalhub.core.repository.MedicalHubRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Servizio di autenticazione, registrazione e gestione ruoli (Player-Role Pattern).
 */
public class AuthService {
    public static final String ADMIN_REGISTRATION_CODE = "ADMIN-2026";
    private static final Pattern FISCAL_CODE_PATTERN =
            Pattern.compile("^[A-Z]{6}[0-9]{2}[A-Z][0-9]{2}[A-Z][0-9]{3}[A-Z]$");

    private final MedicalHubRepository repository;

    public AuthService(MedicalHubRepository repository) {
        this.repository = repository;
    }

    public Persona authenticate(String username, String rawPassword) {
        Persona user = repository.findPersonByUsername(username != null ? username.trim() : "")
                .orElseThrow(() -> new IllegalArgumentException("Credenziali non valide."));
        if (!user.isActive()) {
            throw new IllegalStateException("Account disattivato. Contattare l'Amministratore.");
        }
        if (!user.getPassword().equals(rawPassword)) {
            throw new IllegalArgumentException("Credenziali non valide.");
        }
        return user;
    }

    public Persona registerPatientSelf(String username, String password, String fullName,
                                       String fiscalCode, String sport,
                                       String doctorId, String physioId) {
        validateCredentials(username, password, fullName);
        String normalizedCf = fiscalCode != null ? fiscalCode.trim().toUpperCase() : "";
        if (!FISCAL_CODE_PATTERN.matcher(normalizedCf).matches()) {
            throw new IllegalArgumentException("Codice fiscale non valido formalmente.");
        }
        if (repository.findPatientByFiscalCode(normalizedCf).isPresent()) {
            throw new IllegalArgumentException("Codice fiscale già registrato: " + normalizedCf);
        }
        PatientRole patientRole = new PatientRole(normalizedCf, sport);
        patientRole.setAssignedDoctorId(doctorId);
        patientRole.setAssignedPhysioId(physioId);
        Persona patient = new Persona(
                "PAT-" + UUID.randomUUID().toString().substring(0, 8),
                username.trim(), password, fullName.trim(), patientRole);
        repository.savePerson(patient);
        return patient;
    }

    public Persona registerAdminWithCode(String username, String password, String fullName, String adminCode) {
        validateCredentials(username, password, fullName);
        if (adminCode == null || !ADMIN_REGISTRATION_CODE.equals(adminCode.trim())) {
            throw new IllegalArgumentException("Codice speciale amministratore non valido.");
        }
        Persona admin = new Persona(
                "ADM-" + UUID.randomUUID().toString().substring(0, 8),
                username.trim(), password, fullName.trim(), new AdminRole(adminCode.trim()));
        repository.savePerson(admin);
        return admin;
    }

    public Persona createStaffAccount(Persona actor, String username, String password, String fullName,
                                      Role role, String specializationOrDept, String licenseNumber) {
        if (actor == null || !actor.canCreateStaff()) {
            throw new IllegalStateException("Solo l'Amministratore può creare account per il personale.");
        }
        if (role == Role.PATIENT) {
            throw new IllegalArgumentException("I pazienti si registrano autonomamente tramite /register.");
        }
        validateCredentials(username, password, fullName);
        String idPrefix = switch (role) {
            case DOCTOR -> "DOC-";
            case PHYSIO -> "PHY-";
            case SECRETARY -> "SEC-";
            case ADMIN -> "ADM-";
            case PATIENT -> "PAT-";
        };
        UserRole userRole = switch (role) {
            case DOCTOR -> new DoctorRole(specializationOrDept, licenseNumber);
            case PHYSIO -> new PhysioRole(specializationOrDept, licenseNumber);
            case SECRETARY -> new SecretaryRole(specializationOrDept);
            case ADMIN -> new AdminRole(ADMIN_REGISTRATION_CODE);
            case PATIENT -> throw new IllegalArgumentException("Ruolo non valido.");
        };
        Persona staff = new Persona(
                idPrefix + UUID.randomUUID().toString().substring(0, 8),
                username.trim(), password, fullName.trim(), userRole);
        repository.savePerson(staff);
        return staff;
    }

    /**
     * Aggiunge un ruolo supplementare a una Persona esistente (es. un Medico diventa anche Paziente).
     */
    public Persona assignAdditionalRole(Persona actor, String userId, UserRole newRole) {
        if (actor == null || !actor.canCreateStaff()) {
            throw new IllegalStateException("Solo l'Amministratore può assegnare ruoli aggiuntivi.");
        }
        Persona person = repository.findPersonById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Utente non trovato."));
        person.addRole(newRole);
        repository.savePerson(person);
        return person;
    }

    public void setAccountActive(Persona actor, String userId, boolean active) {
        if (actor == null || !actor.canCreateStaff()) {
            throw new IllegalStateException("Solo l'Amministratore può modificare lo stato degli account.");
        }
        Persona person = repository.findPersonById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Utente non trovato."));
        person.setActive(active);
        repository.savePerson(person);
    }

    public List<Persona> listAllUsers() { return repository.findAllPersons(); }
    public List<Persona> listPatients() { return repository.findAllPatients(); }
    public List<Persona> listByRole(Role role) { return repository.findPersonsByRole(role); }
    public Optional<Persona> findById(String id) { return repository.findPersonById(id); }

    private void validateCredentials(String username, String password, String fullName) {
        if (username == null || username.trim().isEmpty()) {
            throw new IllegalArgumentException("Username obbligatorio.");
        }
        if (password == null || password.trim().length() < 4) {
            throw new IllegalArgumentException("La password deve contenere almeno 4 caratteri.");
        }
        if (fullName == null || fullName.trim().isEmpty()) {
            throw new IllegalArgumentException("Nome completo obbligatorio.");
        }
        if (repository.findPersonByUsername(username.trim()).isPresent()) {
            throw new IllegalArgumentException("Username già esistente: " + username.trim());
        }
    }
}