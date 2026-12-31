package com.medicalhub.gui.view;

import com.medicalhub.core.identity.Persona;
import com.medicalhub.gui.session.ServiceLocator;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/**
 * Schermata di accesso con collegamento alla registrazione autonoma (/register).
 */
@Route("login")
@PageTitle("Accesso | MedicalHub")
public class LoginView extends VerticalLayout {
    private static final long serialVersionUID = 1L;

    public LoginView() {
        setSizeFull();
        setAlignItems(Alignment.CENTER);
        setJustifyContentMode(JustifyContentMode.CENTER);

        H2 title = new H2("MedicalHub — Accesso");
        Paragraph subtitle = new Paragraph("Demo: admin, dr.rossi, fisio.bianchi, segreteria, luca.verdi (password: MedicalHub2026!)");

        TextField username = new TextField("Username");
        username.setWidth("320px");
        username.setRequiredIndicatorVisible(true);

        PasswordField password = new PasswordField("Password");
        password.setWidth("320px");
        password.setRequiredIndicatorVisible(true);

        Button loginBtn = new Button("Accedi", e -> {
            if (username.isEmpty() || password.isEmpty()) {
                Notification.show("Inserire username e password.", 3000, Notification.Position.MIDDLE)
                        .addThemeVariants(NotificationVariant.LUMO_ERROR);
                return;
            }
            try {
                Persona user = ServiceLocator.getInstance().getAuthService()
                        .authenticate(username.getValue().trim(), password.getValue());
                ServiceLocator.setCurrentUser(user);
                UI.getCurrent().navigate(DashboardView.class);
            } catch (Exception ex) {
                Notification.show(ex.getMessage(), 4000, Notification.Position.MIDDLE)
                        .addThemeVariants(NotificationVariant.LUMO_ERROR);
            }
        });
        loginBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        loginBtn.setWidth("320px");

        Button registerLink = new Button("Nuovo paziente o Admin? Registrati (/register)",
                e -> UI.getCurrent().navigate(RegisterView.class));
        registerLink.addThemeVariants(ButtonVariant.LUMO_TERTIARY);

        add(title, subtitle, username, password, loginBtn, registerLink);
    }
}
