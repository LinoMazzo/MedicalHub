package com.medicalhub.gui.view;
import com.medicalhub.core.exception.ResourceConflictException;
import com.medicalhub.core.model.clinical.PlanStatus;
import com.medicalhub.core.model.clinical.RehabPlan;
import com.medicalhub.core.model.clinical.Session;
import com.medicalhub.core.model.identity.Persona;
import com.medicalhub.core.model.identity.Role;
import com.medicalhub.core.model.operations.ClinicalRequest;
import com.medicalhub.core.model.operations.Resource;
import com.medicalhub.core.service.BookingService;
import com.medicalhub.gui.ServiceLocator;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datetimepicker.DateTimePicker;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.NumberField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;


@Route(value = "agenda", layout = MainLayout.class)
@PageTitle("Agenda e Sedute | MedicalHub")
public class AgendaView extends VerticalLayout{
	private static final long serialVersionUID = 1L;
    private final Grid<Session> grid = new Grid<>(Session.class, false);
    private final Persona actor = ServiceLocator.getCurrentUser().orElse(null);

    public AgendaView() {
        setPadding(true);
        setSpacing(true);
        if (actor == null) return;

        add(new H2("Agenda e Sedute Riabilitative (Slot 45 min)"));

        if (actor.canBookSessions()) {
            add(buildBookingBar());
        }
        if (actor.canRescheduleRestricted() || actor.canRescheduleUnrestricted()) {
            add(buildRescheduleBar());
        }

        grid.addColumn(Session::getId).setHeader("ID").setAutoWidth(true);
        grid.addColumn(Session::getTherapyName).setHeader("Terapia");
        grid.addColumn(s -> s.getStartTime().toString().replace("T", " ")).setHeader("Data e Ora");
        grid.addColumn(s -> s.getStatus().getLabel()).setHeader("Stato");
        grid.addColumn(s -> s.getRomFlexion() != null ? s.getRomFlexion() + "° / NRS " + s.getPainNrs() : "-")
                .setHeader("Esito");
        grid.addComponentColumn(this::buildRowActions).setHeader("Azioni").setAutoWidth(true);
        refresh();
        add(grid);
    }

    private HorizontalLayout buildBookingBar() {
        BookingService bs = ServiceLocator.getInstance().getBookingService();
        List<RehabPlan> inProgress = ServiceLocator.getInstance().getPlanService().listPlansForActor(actor).stream()
                .filter(p -> p.getStatus() == PlanStatus.IN_PROGRESS).toList();
        ComboBox<RehabPlan> planSelect = new ComboBox<>("Piano InProgress (Paziente)", inProgress);
        planSelect.setItemLabelGenerator(p -> {
            String patName = ServiceLocator.getInstance().getAuthService().findById(p.getPatientId())
                    .map(Persona::getFullName)
                    .orElse(p.getPatientId());
            return patName + " — " + p.getTitle() + " (" + p.getId() + ")";
        });
        ComboBox<Persona> physioSelect = new ComboBox<>("Fisioterapista");
        physioSelect.setItemLabelGenerator(Persona::getFullName);
        if (actor.getRole() == Role.PHYSIO) {
            physioSelect.setItems(List.of(actor));
            physioSelect.setValue(actor);
            physioSelect.setReadOnly(true);
        } else {
            List<Persona> physios = ServiceLocator.getInstance().getAuthService().listByRole(Role.PHYSIO);
            physioSelect.setItems(physios);
            if (!physios.isEmpty()) {
                physioSelect.setValue(physios.get(0));
            }
        }
        ComboBox<Resource> resourceSelect = new ComboBox<>("Stanza / Box", bs.listResources());
        resourceSelect.setItemLabelGenerator(Resource::getName);
        TextField therapy = new TextField("Terapia");
        therapy.setValue("Tecar + Rinforzo");
        DateTimePicker start = new DateTimePicker("Data e ora");
        start.setValue(LocalDateTime.now().plusDays(2).withHour(10).withMinute(0).withSecond(0).withNano(0));

        Button bookBtn = new Button("Prenota (45 min)", e -> {
            try {
                if (planSelect.getValue() == null || resourceSelect.getValue() == null) {
                    throw new IllegalArgumentException("Selezionare piano InProgress e stanza.");
                }
                String phyId = actor.getRole() == Role.PHYSIO
                        ? actor.getId()
                        : (physioSelect.getValue() != null ? physioSelect.getValue().getId() : null);
                bs.bookSession(actor, planSelect.getValue().getId(), phyId,
                        resourceSelect.getValue().getId(), therapy.getValue(), start.getValue());
                refresh();
                Notification.show("Seduta prenotata con successo (eventuale pacchetto scalato).");
            } catch (ResourceConflictException ex) {
                String phyId = actor.getRole() == Role.PHYSIO
                        ? actor.getId()
                        : (physioSelect.getValue() != null ? physioSelect.getValue().getId() : "PHY-1");
                String patId = planSelect.getValue() != null ? planSelect.getValue().getPatientId() : "";
                String alt = bs.proposeAlternativeSlots(phyId, resourceSelect.getValue().getId(), patId, start.getValue())
                        .stream().map(LocalDateTime::toString).collect(Collectors.joining(", "));
                Notification.show(ex.getMessage() + (alt.isEmpty() ? "" : " Alternative feriali: " + alt),
                        5000, Notification.Position.MIDDLE).addThemeVariants(NotificationVariant.LUMO_WARNING);
            } catch (Exception ex) {
                Notification.show(ex.getMessage(), 3500, Notification.Position.MIDDLE)
                        .addThemeVariants(NotificationVariant.LUMO_ERROR);
            }
        });
        bookBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        HorizontalLayout bar = new HorizontalLayout(planSelect, physioSelect, resourceSelect, therapy, start, bookBtn);
        bar.setAlignItems(Alignment.END);
        return bar;
    }

    private HorizontalLayout buildRescheduleBar() {
        ComboBox<Session> sessionSelect = new ComboBox<>("Seduta da riprogrammare",
                ServiceLocator.getInstance().getBookingService().listSessionsForActor(actor).stream()
                        .filter(s -> s.getStatus() == Session.Status.BOOKED).toList());
        sessionSelect.setItemLabelGenerator(s -> s.getId() + " (" + s.getStartTime() + ")");
        DateTimePicker newStart = new DateTimePicker("Nuova data e ora");
        newStart.setValue(LocalDateTime.now().plusDays(3).withHour(11).withMinute(0).withSecond(0).withNano(0));
        Button reschedBtn = new Button("Riprogramma", e -> {
            try {
                if (sessionSelect.getValue() == null) throw new IllegalArgumentException("Selezionare una seduta.");
                ServiceLocator.getInstance().getBookingService().rescheduleSession(
                        actor, sessionSelect.getValue().getId(), newStart.getValue(), LocalDate.now());
                refresh();
                Notification.show("Seduta riprogrammata.");
            } catch (Exception ex) {
                Notification.show(ex.getMessage(), 4000, Notification.Position.MIDDLE)
                        .addThemeVariants(NotificationVariant.LUMO_ERROR);
            }
        });
        HorizontalLayout bar = new HorizontalLayout(sessionSelect, newStart, reschedBtn);
        bar.setAlignItems(Alignment.END);
        return bar;
    }

    private HorizontalLayout buildRowActions(Session s) {
        HorizontalLayout actions = new HorizontalLayout();
        BookingService bs = ServiceLocator.getInstance().getBookingService();

        if (s.getStatus() == Session.Status.BOOKED) {
            if (actor.getRole() == Role.PHYSIO || actor.getRole() == Role.ADMIN) {
                NumberField rom = new NumberField();
                rom.setPlaceholder("ROM");
                rom.setValue(125.0);
                rom.setWidth("80px");
                NumberField pain = new NumberField();
                pain.setPlaceholder("VAS");
                pain.setValue(2.0);
                pain.setWidth("70px");
                actions.add(rom, pain, new Button("Registra esito", e -> {
                    try {
                        bs.recordSessionOutcome(actor, s.getId(), rom.getValue(), 0.0,
                                pain.getValue().intValue(), null, false, "Seduta completata");
                        refresh();
                    } catch (Exception ex) {
                        Notification.show(ex.getMessage(), 3000, Notification.Position.MIDDLE);
                    }
                }));
            }
            if (actor.getRole() == Role.PATIENT) {
                actions.add(new Button("Chiedi annullamento", e -> {
                    try {
                        ServiceLocator.getInstance().getPlanService().createRequest(
                                actor, ClinicalRequest.Type.DELETE_SESSION, s.getPlanId(), s.getId(),
                                "Richiesta annullamento paziente");
                        Notification.show("Richiesta inviata al fisioterapista.");
                    } catch (Exception ex) {
                        Notification.show(ex.getMessage(), 3000, Notification.Position.MIDDLE);
                    }
                }));
            }
        }
        if (actor.canDeleteSessions()) {
            Button del = new Button("Elimina", e -> {
                bs.deleteSession(actor, s.getId());
                refresh();
            });
            del.addThemeVariants(ButtonVariant.LUMO_ERROR, ButtonVariant.LUMO_SMALL);
            actions.add(del);
        }
        return actions;
    }

    private void refresh() {
        grid.setItems(ServiceLocator.getInstance().getBookingService().listSessionsForActor(actor));
    }
}
