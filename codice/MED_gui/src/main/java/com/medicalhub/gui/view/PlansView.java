package com.medicalhub.gui.view;
import com.medicalhub.core.clinical.PlanStatus;
import com.medicalhub.core.clinical.RehabPlan;
import com.medicalhub.core.identity.Persona;
import com.medicalhub.core.identity.Role;
import com.medicalhub.core.operations.ClinicalRequest;
import com.medicalhub.core.service.PlanService;
import com.medicalhub.gui.session.ServiceLocator;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.NumberField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.StreamResource;
import java.io.ByteArrayInputStream;
import java.util.Map;


@Route(value = "plans", layout = MainLayout.class)
@PageTitle("Piani Riabilitativi | MedicalHub")
public class PlansView extends VerticalLayout{
	private static final long serialVersionUID = 1L;
    private final Grid<RehabPlan> grid = new Grid<>(RehabPlan.class, false);
    private final Persona actor = ServiceLocator.getCurrentUser().orElse(null);

    public PlansView() {
        setPadding(true);
        setSpacing(true);
        if (actor == null) return;

        add(new H2("Piani Riabilitativi"));

        if (actor.canManagePlans()) {
            add(buildCreateDraftBar());
        }

        grid.addColumn(RehabPlan::getId).setHeader("ID").setAutoWidth(true);
        grid.addColumn(RehabPlan::getTitle).setHeader("Titolo").setAutoWidth(true);
        grid.addColumn(p -> p.getJoint() + " (" + p.getSide() + ")").setHeader("Distretto");
        grid.addColumn(RehabPlan::getTotalPlannedSessions).setHeader("Sedute pianif.");
        grid.addColumn(p -> p.getStatus().getLabel()).setHeader("Stato");
        grid.addComponentColumn(this::buildRowActions).setHeader("Azioni").setAutoWidth(true);
        refresh();
        add(grid);

        if (actor.canManagePlans()) {
            add(buildLsiCalculatorPanel());
        }
    }

    private HorizontalLayout buildCreateDraftBar() {
        ComboBox<Persona> patient = new ComboBox<>("Paziente", ServiceLocator.getInstance().getAuthService().listPatients());
        patient.setItemLabelGenerator(Persona::getFullName);
        TextField protocol = new TextField("Protocollo");
        protocol.setValue("Post-Op LCA");
        TextField joint = new TextField("Distretto");
        joint.setValue("Spalla");
        TextField side = new TextField("Lato");
        side.setValue("Destra");
        IntegerField plannedSessions = new IntegerField("Sedute pianificate");
        plannedSessions.setMin(1);
        plannedSessions.setValue(8);
        Button createBtn = new Button("Nuova bozza (Draft)", e -> {
            try {
                if (patient.getValue() == null) throw new IllegalArgumentException("Selezionare un paziente.");
                String doctorId = actor.getRole() == Role.DOCTOR ? actor.getId() : "DOC-1";
                int sessionsCount = plannedSessions.getValue() != null ? plannedSessions.getValue() : 8;
                ServiceLocator.getInstance().getPlanService().createDraftPlan(
                        actor, patient.getValue().getId(), doctorId, protocol.getValue(),
                        "Valutazione specialistica", joint.getValue(), side.getValue(), 80.0, 5, 60.0,
                        sessionsCount);
                refresh();
                Notification.show("Piano creato in stato Draft.");
            } catch (Exception ex) {
                Notification.show(ex.getMessage(), 3500, Notification.Position.MIDDLE)
                        .addThemeVariants(NotificationVariant.LUMO_ERROR);
            }
        });
        createBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        HorizontalLayout bar = new HorizontalLayout(patient, protocol, joint, side, plannedSessions, createBtn);
        bar.setAlignItems(Alignment.END);
        return bar;
    }

    private HorizontalLayout buildRowActions(RehabPlan plan) {
        HorizontalLayout actions = new HorizontalLayout();
        PlanService ps = ServiceLocator.getInstance().getPlanService();

        if (actor.canManagePlans()) {
            if (plan.getStatus() == PlanStatus.DRAFT) {
                actions.add(new Button("Prescrivi", e -> runAndRefresh(() -> ps.prescribePlan(actor, plan.getId()))));
            } else if (plan.getStatus() == PlanStatus.PRESCRIBED) {
                actions.add(new Button("Avvia InProgress", e -> runAndRefresh(() -> ps.startPlanInProgress(actor, plan.getId()))));
            } else if (plan.getStatus() == PlanStatus.IN_PROGRESS) {
                actions.add(new Button("Sospendi", e -> runAndRefresh(() -> ps.suspendPlan(actor, plan.getId(), "Valutazione medica"))));
                actions.add(new Button("Completa & Idoneità", e -> runAndRefresh(() ->
                        ps.completeAndIssueClearance(actor, plan.getId(),
                                Map.of("ROM_FLESSIONE", 135.0, "DOLORE_NRS", 1.0, "LSI_QUADRICIPITE", 94.0)))));
            } else if (plan.getStatus() == PlanStatus.SUSPENDED) {
                actions.add(new Button("Riprendi", e -> runAndRefresh(() -> ps.resumePlan(actor, plan.getId()))));
            } else if (plan.getStatus() == PlanStatus.COMPLETED) {
                actions.add(new Button("Rilascia Idoneità", e -> runAndRefresh(() -> ps.issueClearance(actor, plan.getId()))));
            }
            Button delBtn = new Button("Elimina", e -> runAndRefresh(() -> ps.deletePlanCascade(actor, plan.getId())));
            delBtn.addThemeVariants(ButtonVariant.LUMO_ERROR, ButtonVariant.LUMO_SMALL);
            actions.add(delBtn);
        }

        if (actor.getRole() == Role.PATIENT && plan.getStatus() != PlanStatus.CLEARED) {
            actions.add(new Button("Chiedi cancellazione", e -> runAndRefresh(() ->
            ServiceLocator.getInstance().getMonitoringService().createRequest(actor, ClinicalRequest.Type.DELETE_PLAN, plan.getId(), null, "Richiesta paziente"))));
        }
        if (actor.getRole() == Role.PHYSIO) {
            actions.add(new Button("Proponi modifica", e -> runAndRefresh(() ->
            ServiceLocator.getInstance().getMonitoringService().createRequest(actor, ClinicalRequest.Type.MODIFY_PLAN, plan.getId(), null, "Proposta aggiornamento protocollo"))));
        }

        if (actor.canViewCertificate(plan.getStatus() == PlanStatus.CLEARED)) {
            ps.findCertificateForActor(actor, plan.getId()).ifPresent(cert -> {
                StreamResource res = new StreamResource("idoneita-" + plan.getId() + ".pdf", () -> {
                    Persona pat = ServiceLocator.getInstance().getAuthService().findById(plan.getPatientId()).orElse(null);
                    Persona doc = ServiceLocator.getInstance().getAuthService().findById(plan.getDoctorId()).orElse(null);
                    return new ByteArrayInputStream(ServiceLocator.buildCertificatePdf(cert, plan, pat, doc));
                });
                Anchor download = new Anchor(res, "PDF Idoneità");
                download.getElement().setAttribute("download", true);
                actions.add(download);
            });
        }
        return actions;
    }

    private VerticalLayout buildLsiCalculatorPanel() {
        NumberField operated = new NumberField("Arto operato (kg / cm)");
        operated.setValue(92.0);
        NumberField healthy = new NumberField("Arto sano (kg / cm)");
        healthy.setValue(100.0);
        Button calcBtn = new Button("Calcola LSI %", e -> {
            try {
                double lsi = PlanService.calculateLsi(operated.getValue(), healthy.getValue());
                Notification.show("Indice LSI = " + lsi + "%");
            } catch (Exception ex) {
                Notification.show(ex.getMessage(), 3000, Notification.Position.MIDDLE);
            }
        });
        HorizontalLayout row = new HorizontalLayout(operated, healthy, calcBtn);
        row.setAlignItems(Alignment.END);
        return new VerticalLayout(new H3("Calcolo Indice di Simmetria (LSI)"), row);
    }

    private void runAndRefresh(Runnable action) {
        try {
            action.run();
            refresh();
        } catch (Exception ex) {
            Notification.show(ex.getMessage(), 3500, Notification.Position.MIDDLE)
                    .addThemeVariants(NotificationVariant.LUMO_ERROR);
        }
    }

    private void refresh() {
        grid.setItems(ServiceLocator.getInstance().getPlanService().listPlansForActor(actor));
    }
}
