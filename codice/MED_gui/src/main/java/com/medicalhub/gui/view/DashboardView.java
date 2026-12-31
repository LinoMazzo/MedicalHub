package com.medicalhub.gui.view;
import com.medicalhub.core.identity.Persona;
import com.medicalhub.core.identity.Role;
import com.medicalhub.gui.session.ServiceLocator;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import java.time.LocalDateTime;
import java.util.List;

@Route(value = "", layout = MainLayout.class)
@PageTitle("Bacheca | MedicalHub")
public class DashboardView extends VerticalLayout{
	private static final long serialVersionUID = 1L;

    public DashboardView() {
        setPadding(true);
        setSpacing(true);

        Persona actor = ServiceLocator.getCurrentUser().orElse(null);
        if (actor == null) return;

        add(new H2("Benvenuto, " + actor.getFullName()));
        add(new Paragraph("Profilo attivo: " + actor.getSummary()));

        int plansCount = ServiceLocator.getInstance().getPlanService().listPlansForActor(actor).size();
        int sessionsCount = ServiceLocator.getInstance().getBookingService().listSessionsForActor(actor).size();
        int exercisesCount = ServiceLocator.getInstance().getBookingService().listExercisesForActor(actor).size();

        HorizontalLayout stats = new HorizontalLayout(
                new Paragraph("Piani visibili: " + plansCount),
                new Paragraph("Sedute visibili: " + sessionsCount),
                new Paragraph("Esercizi domiciliari: " + exercisesCount));
        stats.setSpacing(true);
        add(stats);

        Grid<String> notifGrid = new Grid<>();
        notifGrid.addColumn(s -> s).setHeader("Notifiche e promemoria recenti");
        List<String> notifications = ServiceLocator.getInstance().getRepository()
                .findNotificationsByRecipient(actor.getId());
        notifGrid.setItems(notifications);
        notifGrid.setHeight("240px");

        if (actor.getRole() == Role.SECRETARY || actor.getRole() == Role.ADMIN) {
            Button triggerBtn = new Button("Invia promemoria visite 24h, NRS e piani fermi", e -> {
                int sent = ServiceLocator.getInstance().getMonitoringService().triggerReminders(LocalDateTime.now());
                notifGrid.setItems(ServiceLocator.getInstance().getRepository().findNotificationsByRecipient(actor.getId()));
                Notification.show("Inviate " + sent + " notifiche automatiche.");
            });
            triggerBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
            add(triggerBtn);
        }

        add(new H3("Centro Notifiche"), notifGrid);
    }
}
