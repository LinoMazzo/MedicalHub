package com.medicalhub.database.connection;

import com.medicalhub.core.model.clinical.ExitCriterion;
import com.medicalhub.core.model.clinical.HomeExercise;
import com.medicalhub.core.model.clinical.PlanStatus;
import com.medicalhub.core.model.clinical.RehabPhase;
import com.medicalhub.core.model.clinical.RehabPlan;
import com.medicalhub.core.model.identity.AdminRole;
import com.medicalhub.core.model.identity.DoctorRole;
import com.medicalhub.core.model.identity.PatientRole;
import com.medicalhub.core.model.identity.Persona;
import com.medicalhub.core.model.identity.PhysioRole;
import com.medicalhub.core.model.identity.SecretaryRole;
import com.medicalhub.core.model.operations.Resource;
import com.medicalhub.core.model.operations.SessionPackage;
import com.medicalhub.core.repository.MedicalHubRepository;
import com.medicalhub.core.service.AuthService;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;

public final class SchemaInitializer {

	private SchemaInitializer() {}
    	
        public static void initializeSchema(Connection conn) throws SQLException {
            try (Statement st = conn.createStatement()) {
                st.execute("""
                    CREATE TABLE IF NOT EXISTS persons (
                        id TEXT PRIMARY KEY,
                        username TEXT UNIQUE NOT NULL,
                        password TEXT NOT NULL,
                        full_name TEXT NOT NULL,
                        active INTEGER NOT NULL
                    );
                    """);
                st.execute("""
                    CREATE TABLE IF NOT EXISTS person_roles (
                        person_id TEXT NOT NULL,
                        role TEXT NOT NULL,
                        fiscal_code TEXT UNIQUE,
                        sport TEXT,
                        assigned_doctor_id TEXT,
                        assigned_physio_id TEXT,
                        specialization TEXT,
                        license_number TEXT,
                        desk_department TEXT,
                        admin_code TEXT,
                        PRIMARY KEY (person_id, role),
                        FOREIGN KEY (person_id) REFERENCES persons(id) ON DELETE CASCADE
                    );
                    """);
                st.execute("""
                    CREATE TABLE IF NOT EXISTS resources (
                        id TEXT PRIMARY KEY,
                        name TEXT NOT NULL,
                        type TEXT NOT NULL,
                        capacity INTEGER NOT NULL,
                        available INTEGER NOT NULL
                    );
                    """);
                st.execute("""
                    CREATE TABLE IF NOT EXISTS plans (
                        id TEXT PRIMARY KEY,
                        patient_id TEXT NOT NULL,
                        doctor_id TEXT NOT NULL,
                        title TEXT NOT NULL,
                        diagnosis TEXT,
                        joint TEXT NOT NULL,
                        side TEXT NOT NULL,
                        baseline_rom REAL NOT NULL,
                        baseline_pain INTEGER NOT NULL,
                        baseline_strength REAL NOT NULL,
                        pain_alert_threshold INTEGER NOT NULL,
                        rom_drop_threshold REAL NOT NULL,
                        status TEXT NOT NULL,
                        previous_active_status TEXT,
                        current_phase_index INTEGER NOT NULL,
                        created_at TEXT NOT NULL,
                        state_updated_at TEXT NOT NULL
                    );
                    """);
                st.execute("""
                    CREATE TABLE IF NOT EXISTS phases (
                        id TEXT NOT NULL,
                        plan_id TEXT NOT NULL,
                        order_index INTEGER NOT NULL,
                        name TEXT NOT NULL,
                        planned_sessions INTEGER NOT NULL,
                        completed_sessions INTEGER NOT NULL,
                        therapies TEXT NOT NULL,
                        target_rom REAL NOT NULL,
                        target_pain INTEGER NOT NULL,
                        passed INTEGER NOT NULL,
                        PRIMARY KEY (id, plan_id),
                        FOREIGN KEY (plan_id) REFERENCES plans(id) ON DELETE CASCADE
                    );
                    """);
                st.execute("""
                    CREATE TABLE IF NOT EXISTS exit_criteria (
                        id TEXT NOT NULL,
                        plan_id TEXT NOT NULL,
                        parameter TEXT NOT NULL,
                        operator TEXT NOT NULL,
                        threshold REAL NOT NULL,
                        PRIMARY KEY (id, plan_id),
                        FOREIGN KEY (plan_id) REFERENCES plans(id) ON DELETE CASCADE
                    );
                    """);
                st.execute("""
                    CREATE TABLE IF NOT EXISTS sessions (
                        id TEXT PRIMARY KEY,
                        plan_id TEXT NOT NULL,
                        phase_index INTEGER NOT NULL,
                        patient_id TEXT NOT NULL,
                        physio_id TEXT NOT NULL,
                        resource_id TEXT NOT NULL,
                        therapy_name TEXT NOT NULL,
                        start_time TEXT NOT NULL,
                        duration_minutes INTEGER NOT NULL,
                        status TEXT NOT NULL,
                        rom_flexion REAL,
                        rom_extension REAL,
                        pain_nrs INTEGER,
                        lsi_percent REAL,
                        complication_reported INTEGER NOT NULL,
                        notes TEXT,
                        package_id_used TEXT
                    );
                    """);
                st.execute("""
                        CREATE TABLE IF NOT EXISTS home_exercises (
                            id TEXT PRIMARY KEY,
                            patient_id TEXT NOT NULL,
                            physio_id TEXT NOT NULL,
                            plan_id TEXT,
                            title TEXT NOT NULL,
                            description TEXT,
                            image_url TEXT,
                            difficulty INTEGER NOT NULL,
                            created_at TEXT NOT NULL
                        );
                        """);
                    st.execute("""
                        CREATE TABLE IF NOT EXISTS session_packages (
                            id TEXT PRIMARY KEY,
                            patient_id TEXT NOT NULL,
                            name TEXT NOT NULL,
                            total_sessions INTEGER NOT NULL,
                            remaining_sessions INTEGER NOT NULL,
                            expiry_date TEXT NOT NULL
                        );
                        """);
                    st.execute("""
                        CREATE TABLE IF NOT EXISTS questionnaires (
                            id TEXT PRIMARY KEY,
                            plan_id TEXT NOT NULL,
                            patient_id TEXT NOT NULL,
                            pain_nrs INTEGER NOT NULL,
                            mobility_score INTEGER NOT NULL,
                            notes TEXT,
                            submitted_at TEXT NOT NULL
                        );
                        """);
                    st.execute("""
                        CREATE TABLE IF NOT EXISTS clinical_requests (
                            id TEXT PRIMARY KEY,
                            type TEXT NOT NULL,
                            plan_id TEXT NOT NULL,
                            session_id TEXT,
                            requester_id TEXT NOT NULL,
                            target_assignee_id TEXT NOT NULL,
                            motivation TEXT NOT NULL,
                            status TEXT NOT NULL,
                            created_at TEXT NOT NULL
                        );
                        """);
                    st.execute("""
                        CREATE TABLE IF NOT EXISTS alerts (
                            id TEXT PRIMARY KEY,
                            plan_id TEXT NOT NULL,
                            patient_id TEXT NOT NULL,
                            doctor_id TEXT NOT NULL,
                            source TEXT NOT NULL,
                            message TEXT NOT NULL,
                            outcome TEXT NOT NULL,
                            created_at TEXT NOT NULL
                        );
                        """);
                    st.execute("""
                        CREATE TABLE IF NOT EXISTS certificates (
                            id TEXT PRIMARY KEY,
                            plan_id TEXT UNIQUE NOT NULL,
                            patient_id TEXT NOT NULL,
                            doctor_id TEXT NOT NULL,
                            issued_at TEXT NOT NULL,
                            criteria_summary TEXT NOT NULL,
                            verification_code TEXT NOT NULL
                        );
                        """);
                    st.execute("""
                        CREATE TABLE IF NOT EXISTS notifications (
                            id TEXT PRIMARY KEY,
                            recipient_id TEXT NOT NULL,
                            category TEXT NOT NULL,
                            message TEXT NOT NULL,
                            created_at TEXT NOT NULL
                        );
                        """);
                }
            }  
        public static void seedDemoDataIfEmpty(MedicalHubRepository repo) {
        	
        if (repo.findPersonByUsername("admin").isPresent()) {
            return;
        }
        String defaultPass = "MedicalHub2026!";
        Persona admin = new Persona("ADM-1", "admin", defaultPass, "Amministratore Sistema",
                new AdminRole(AuthService.ADMIN_REGISTRATION_CODE));
        Persona doctor = new Persona("DOC-1", "dr.rossi", defaultPass, "Dr. Elena Rossi",
                new DoctorRole("Medicina dello Sport", "ORD-BG-1042"));
        Persona physio = new Persona("PHY-1", "fisio.bianchi", defaultPass, "Marco Bianchi",
                new PhysioRole("Riabilitazione Ortopedica", "FNOFI-4412"));
        Persona desk = new Persona("SEC-1", "segreteria", defaultPass, "Giulia Neri",
                new SecretaryRole("Accettazione & Agenda"));
        repo.savePerson(admin);
        repo.savePerson(doctor);
        repo.savePerson(physio);
        repo.savePerson(desk);

        PatientRole lucaRole = new PatientRole("VRDLCU98M12A794K", "Calcio");
        lucaRole.setAssignedDoctorId(doctor.getId());
        lucaRole.setAssignedPhysioId(physio.getId());
        Persona luca = new Persona("PAT-LUCA", "luca.verdi", defaultPass, "Luca Verdi", lucaRole);
        repo.savePerson(luca);

        PatientRole saraRole = new PatientRole("CNTSRA01D55A794Z", "Pallavolo");
        saraRole.setAssignedDoctorId(doctor.getId());
        saraRole.setAssignedPhysioId(physio.getId());
        Persona sara = new Persona("PAT-SARA", "sara.conti", defaultPass, "Sara Conti", saraRole);
        repo.savePerson(sara);

        repo.saveResource(new Resource("RES-TECAR", "Box Tecar 1", "Tecar", 1, true));
        repo.saveResource(new Resource("RES-LASER", "Sala Laserterapia", "Laser", 1, true));
        repo.saveResource(new Resource("RES-VASCA", "Vasca Idrokinesi", "Vasca", 2, true));
        repo.saveResource(new Resource("RES-PAL", "Palestra Riabilitativa", "Palestra", 3, true));

        RehabPlan samplePlan = new RehabPlan();
        samplePlan.setId("PLN-LCA1");
        samplePlan.setPatientId(luca.getId());
        samplePlan.setDoctorId(doctor.getId());
        samplePlan.setTitle("Post-Op LCA");
        samplePlan.setDiagnosis("Ricostruzione legamento crociato anteriore");
        samplePlan.setJoint("Ginocchio");
        samplePlan.setSide("Destro");
        samplePlan.setBaselineRom(65.0);
        samplePlan.setBaselinePain(6);
        samplePlan.setBaselineStrength(45.0);
        samplePlan.setStatus(PlanStatus.IN_PROGRESS);
        samplePlan.getPhases().add(new RehabPhase("PHS-1", 0, "Fase 1: Controllo edema e ROM",
                4, List.of("Tecar", "Kinesiterapia"), 95.0, 4));
        samplePlan.getPhases().add(new RehabPhase("PHS-2", 1, "Fase 2: Rinforzo e Return to Sport",
                4, List.of("Palestra", "Idrokinesi"), 130.0, 2));
        samplePlan.getExitCriteria().add(new ExitCriterion("CRT-1", "ROM_FLESSIONE", ExitCriterion.Operator.GE, 130.0));
        samplePlan.getExitCriteria().add(new ExitCriterion("CRT-2", "DOLORE_NRS", ExitCriterion.Operator.LE, 2.0));
        samplePlan.getExitCriteria().add(new ExitCriterion("CRT-3", "LSI_QUADRICIPITE", ExitCriterion.Operator.GE, 90.0));
        repo.savePlan(samplePlan);

        repo.saveExercise(new HomeExercise(
                "EXR-1", luca.getId(), physio.getId(), samplePlan.getId(),
                "Estensione isometrica quadricipite",
                "Contrarre il quadricipite mantenendo il ginocchio esteso per 10 secondi x 3 serie.",
                "https://images.unsplash.com/photo-1571019613454-1cb2f99b2d8b?w=480", 1));
        repo.savePackage(new SessionPackage(
                "PKG-1", luca.getId(), "Pacchetto Recupero LCA 10 Sedute", 10, LocalDate.now().plusMonths(6)));
    }
}