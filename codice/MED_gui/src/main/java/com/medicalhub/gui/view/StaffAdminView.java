package com.medicalhub.gui.view;

import com.medicalhub.core.model.identity.Persona;
import com.medicalhub.core.model.identity.Role;
import com.medicalhub.gui.ServiceLocator;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

@Route(value = "admin/staff", layout = MainLayout.class)
@PageTitle("Gestione Staff | MedicalHub")
public class StaffAdminView extends VerticalLayout implements BeforeEnterObserver{
	private static final long serialVersionUID = 1L;
    private final Grid<Persona> grid = new Grid<>(Persona.class, false);
    private final Persona actor = ServiceLocator.getCurrentUser().orElse(null);

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        if (actor == null || !actor.canCreateStaff()) {
            event.rerouteTo(DashboardView.class);
        }
    }

    public StaffAdminView() {
        setPadding(true);
        setSpacing(true);
        if (actor == null || !actor.canCreateStaff()) return;

        add(new H2("Gestione Esclusiva Staff & Utenti (Admin)"));

        ComboBox<Role> roleBox = new ComboBox<>("Ruolo staff", Role.DOCTOR, Role.PHYSIO, Role.SECRETARY);
        roleBox.setItemLabelGenerator(Role::getDisplayName);
        roleBox.setValue(Role.DOCTOR);
        TextField fullName = new TextField("Nome e Cognome");
        TextField username = new TextField("Username");
        PasswordField password = new PasswordField("Password");
        TextField spec = new TextField("Specializzazione / Reparto");
        TextField license = new TextField("Albo / Matricola");

        Button createBtn = new Button("Crea credenziali staff", e -> {
            try {
                ServiceLocator.getInstance().getAuthService().createStaffAccount(
                        actor, username.getValue(), password.getValue(), fullName.getValue(),
                        roleBox.getValue(), spec.getValue(), license.getValue());
                refresh();
                Notification.show("Account staff creato con successo.");
            } catch (Exception ex) {
                Notification.show(ex.getMessage(), 3500, Notification.Position.MIDDLE)
                        .addThemeVariants(NotificationVariant.LUMO_ERROR);
            }
        });
        createBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        HorizontalLayout form = new HorizontalLayout(roleBox, fullName, username, password, spec, license, createBtn);
        form.setAlignItems(Alignment.END);
        add(form);

        grid.addColumn(Persona::getId).setHeader("ID");
        grid.addColumn(Persona::getUsername).setHeader("Username");
        grid.addColumn(Persona::getFullName).setHeader("Nome");
        grid.addColumn(p -> p.getRole().getDisplayName()).setHeader("Ruolo");
        grid.addColumn(Persona::getSummary).setHeader("Dettaglio");
        grid.addColumn(p -> p.isActive() ? "Attivo" : "Disattivo").setHeader("Stato");
        refresh();
        add(grid);
    }

    private void refresh() {
        grid.setItems(ServiceLocator.getInstance().getAuthService().listAllUsers());
    }
}
