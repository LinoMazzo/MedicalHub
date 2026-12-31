package com.medicalhub.gui.view;

import com.medicalhub.core.identity.Persona;
import com.medicalhub.core.identity.Role;
import com.medicalhub.core.operations.ClinicalAlert;
import com.medicalhub.core.operations.ClinicalRequest;
import com.medicalhub.core.operations.SessionPackage;
import com.medicalhub.core.service.BookingService;
import com.medicalhub.core.service.PlanService;
import com.medicalhub.gui.session.ServiceLocator;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Route(value = "operations", layout = MainLayout.class)
@PageTitle("Richieste e Pacchetti | MedicalHub")
	public class OperationsView extends VerticalLayout {
	private static final long serialVersionUID = 1L;
    private final Grid<ClinicalRequest> requestGrid = new Grid<>(ClinicalRequest.class, false);
    private final Grid<ClinicalAlert> alertGrid = new Grid<>(ClinicalAlert.class, false);
    private final Grid<SessionPackage> pkgGrid = new Grid<>(SessionPackage.class, false);
    private final Persona actor = ServiceLocator.getCurrentUser().orElse(null);

    public OperationsView() {
        setPadding(true);
        setSpacing(true);
        if (actor == null) return;

        add(new H2("Richieste Operative, Alert Clinici e Pacchetti Sedute"));

        requestGrid.addColumn(r -> r.getType().getLabel()).setHeader("Tipo");
        requestGrid.addColumn(ClinicalRequest::getPlanId).setHeader("Piano");
        requestGrid.addColumn(ClinicalRequest::getMotivation).setHeader("Motivazione");
        requestGrid.addColumn(r -> r.getStatus().getLabel()).setHeader("Stato");
        requestGrid.addComponentColumn(this::buildRequestActions).setHeader("Decisione");
        add(new H3("Richieste Operative"), requestGrid);

        if (actor.getRole() != Role.PATIENT) {
            alertGrid.addColumn(ClinicalAlert::getSource).setHeader("Origine");
            alertGrid.addColumn(ClinicalAlert::getMessage).setHeader("Messaggio");
            alertGrid.addColumn(a -> a.getOutcome().getLabel()).setHeader("Esito");
            if (actor.canManagePlans()) {
                alertGrid.addComponentColumn(a -> {
                    if (!a.isOpen()) return new Paragraph("-");
                    return new HorizontalLayout(
                            new Button("Chiudi OK", e -> resolveAlert(a, ClinicalAlert.Outcome.NESSUNA_AZIONE)),
                            new Button("Sospendi Piano", e -> resolveAlert(a, ClinicalAlert.Outcome.SOSPENSIONE_PIANO)));
                }).setHeader("Gestione");
            }
            add(new H3("Alert Clinici"), alertGrid);
        }

        if (actor.getRole() != Role.DOCTOR) {
            if (actor.canManagePackages()) {
                add(buildPackageBar());
            }
            pkgGrid.addColumn(SessionPackage::getName).setHeader("Pacchetto");
            pkgGrid.addColumn(p -> p.getRemainingSessions() + " / " + p.getTotalSessions()).setHeader("Residue / Totali");
            pkgGrid.addColumn(p -> p.getExpiryDate().toString()).setHeader("Scadenza");
            if (actor.canManagePackages()) {
                pkgGrid.addComponentColumn(p -> new Button("+5 sedute / +3 mesi", e -> {
                    ServiceLocator.getInstance().getBookingService().renewPackage(
                            actor, p.getId(), 5, p.getExpiryDate().plusMonths(3));
                    refresh();
                })).setHeader("Rinnovo");
            }
            add(new H3("Pacchetti Sedute"), pkgGrid);
        }

        refresh();
    }

    private HorizontalLayout buildRequestActions(ClinicalRequest req) {
        HorizontalLayout box = new HorizontalLayout();
        if (req.getStatus() != ClinicalRequest.Status.PENDING) return box;
        boolean canDecide = switch (req.getType()) {
            case DELETE_PLAN, MODIFY_PLAN -> actor.getRole() == Role.DOCTOR || actor.getRole() == Role.ADMIN;
            case DELETE_SESSION -> actor.getRole() == Role.PHYSIO || actor.getRole() == Role.SECRETARY || actor.getRole() == Role.ADMIN;
        };
        if (canDecide) {
            PlanService ps = ServiceLocator.getInstance().getPlanService();
            box.add(new Button("Approva", e -> {
            	ServiceLocator.getInstance().getMonitoringService().decideRequest(actor, req.getId(), true, LocalDateTime.now());
                refresh();
            }), new Button("Rifiuta", e -> {
            	ServiceLocator.getInstance().getMonitoringService().decideRequest(actor, req.getId(), false, LocalDateTime.now());
                refresh();
            }));
        }
        return box;
    }

    private void resolveAlert(ClinicalAlert alert, ClinicalAlert.Outcome outcome) {
        ServiceLocator.getInstance().getMonitoringService().resolveAlert(actor, alert.getId(), outcome);
        refresh();
    }

    private HorizontalLayout buildPackageBar() {
        ComboBox<Persona> pat = new ComboBox<>("Paziente", ServiceLocator.getInstance().getAuthService().listPatients());
        pat.setItemLabelGenerator(Persona::getFullName);
        TextField name = new TextField("Nome pacchetto");
        name.setValue("Pacchetto 10 Sedute");
        IntegerField qty = new IntegerField("Sedute");
        qty.setValue(10);
        DatePicker exp = new DatePicker("Scadenza");
        exp.setValue(LocalDate.now().plusMonths(6));
        Button btn = new Button("Emetti pacchetto", e -> {
            if (pat.getValue() == null) return;
            ServiceLocator.getInstance().getBookingService().issuePackage(
                    actor, pat.getValue().getId(), name.getValue(), qty.getValue(), exp.getValue());
            refresh();
        });
        btn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        HorizontalLayout bar = new HorizontalLayout(pat, name, qty, exp, btn);
        bar.setAlignItems(Alignment.END);
        return bar;
    }

    private void refresh() {
        PlanService ps = ServiceLocator.getInstance().getPlanService();
        BookingService bs = ServiceLocator.getInstance().getBookingService();
        requestGrid.setItems(ServiceLocator.getInstance().getMonitoringService().listRequestsForActor(actor));
        alertGrid.setItems(ServiceLocator.getInstance().getMonitoringService().listAlertsForActor(actor));
        pkgGrid.setItems(bs.listPackagesForActor(actor));
    }
}
