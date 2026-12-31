package com.medicalhub.gui.session;

import com.lowagie.text.Document;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfWriter;
import com.medicalhub.core.clinical.Certificate;
import com.medicalhub.core.clinical.RehabPlan;
import com.medicalhub.core.identity.Persona;
import com.medicalhub.core.observer.DoctorAlertNotifier;
import com.medicalhub.core.observer.PatientReminderNotifier;
import com.medicalhub.core.repository.MedicalHubRepository;
import com.medicalhub.core.service.AuthService;
import com.medicalhub.core.service.BookingService;
import com.medicalhub.core.service.ClinicalMonitoringService;
import com.medicalhub.core.service.PlanService;
import com.medicalhub.database.connection.DatabaseConnection;
import com.medicalhub.database.connection.SchemaInitializer;
import com.medicalhub.database.dao.SqliteMedicalHubRepository;
import com.vaadin.flow.server.VaadinSession;
import java.io.ByteArrayOutputStream;
import java.util.Optional;

/**
 * Composition Root di MedicalHub: collega MED_core e MED_database e gestisce la sessione utente Vaadin.
 */
public final class ServiceLocator {
    private static final String SESSION_USER_KEY = "medicalhub.currentUser";
    private static ServiceLocator instance;
    private final ClinicalMonitoringService monitoringService;

    private final MedicalHubRepository repository;
    private final DoctorAlertNotifier doctorNotifier;
    private final PatientReminderNotifier patientNotifier;
    private final AuthService authService;
    private final PlanService planService;
    private final BookingService bookingService;

    private ServiceLocator() {
        this.repository = new SqliteMedicalHubRepository();
        SchemaInitializer.seedDemoDataIfEmpty(repository);

        this.doctorNotifier = new DoctorAlertNotifier();
        this.patientNotifier = new PatientReminderNotifier();
        this.doctorNotifier.addListener(repository::saveNotification);
        this.patientNotifier.addListener(repository::saveNotification);

        this.authService = new AuthService(repository);
        this.planService = new PlanService(repository, doctorNotifier, patientNotifier);
        this.monitoringService = new ClinicalMonitoringService(repository, doctorNotifier, patientNotifier, planService);
        this.bookingService = new BookingService(repository, doctorNotifier, patientNotifier);
    }

    public static synchronized ServiceLocator getInstance() {
        if (instance == null) {
            instance = new ServiceLocator();
        }
        return instance;
    }

    public static synchronized void resetForTests(String jdbcUrl) {
        DatabaseConnection.getInstance().configureForTests(jdbcUrl);
        instance = null;
    }

    public MedicalHubRepository getRepository() { return repository; }
    public AuthService getAuthService() { return authService; }
    public PlanService getPlanService() { return planService; }
    public BookingService getBookingService() { return bookingService; }

    public static Optional<Persona> getCurrentUser() {
        VaadinSession session = VaadinSession.getCurrent();
        if (session == null) {
            return Optional.empty();
        }
        return Optional.ofNullable((Persona) session.getAttribute(SESSION_USER_KEY));
    }

    public static void setCurrentUser(Persona persona) {
        VaadinSession session = VaadinSession.getCurrent();
        if (session != null) {
            session.setAttribute(SESSION_USER_KEY, persona);
        }
    }

    public static void logout() {
        VaadinSession session = VaadinSession.getCurrent();
        if (session != null) {
            session.setAttribute(SESSION_USER_KEY, null);
            session.close();
        }
    }

    public static byte[] buildCertificatePdf(Certificate cert, RehabPlan plan, Persona patient, Persona doctor) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document();
        PdfWriter.getInstance(doc, out);
        doc.open();
        doc.add(new Paragraph("MEDICALHUB - CERTIFICATO DI IDONEITA' SPORTIVA"));
        doc.add(new Paragraph("------------------------------------------------------------"));
        doc.add(new Paragraph("Identificativo Certificato: " + cert.id()));
        doc.add(new Paragraph("Data emissione: " + cert.issuedAt()));
        doc.add(new Paragraph("Atleta: " + (patient != null ? patient.getFullName() : cert.patientId())));
        doc.add(new Paragraph("Piano riabilitativo: " + plan.getTitle() + " (" + plan.getJoint() + " " + plan.getSide() + ")"));
        doc.add(new Paragraph("Medico firmatario: " + (doctor != null ? doctor.getFullName() : cert.doctorId())));
        doc.add(new Paragraph("Criteri di uscita superati: " + cert.criteriaSummary()));
        doc.add(new Paragraph("Codice verifica: " + cert.verificationCode()));
        doc.close();
        return out.toByteArray();
    }
    
    public ClinicalMonitoringService getMonitoringService() { return monitoringService; }
}
