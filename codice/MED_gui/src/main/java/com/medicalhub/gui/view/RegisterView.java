package com.medicalhub.gui.view;
import com.medicalhub.core.model.identity.Persona;
import com.medicalhub.core.model.identity.Role;
import com.medicalhub.gui.ServiceLocator;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

@Route("register")
@PageTitle("Registrazione | MedicalHub")
public class RegisterView extends VerticalLayout{
	private static final long serialVersionUID = 1L;

    public RegisterView() {
        setSizeFull();
        setAlignItems(Alignment.CENTER);
        setJustifyContentMode(JustifyContentMode.CENTER);

        H2 title = new H2("Registrazione Portale MedicalHub");
        Paragraph info = new Paragraph("I Pazienti possono registrarsi liberamente. Gli Amministratori richiedono il codice speciale.");

        ComboBox<String> mode = new ComboBox<>("Tipo account");
        mode.setItems("Paziente", "Amministratore (codice speciale)");
        mode.setValue("Paziente");
        mode.setWidth("340px");

        TextField fullName = new TextField("Nome e Cognome");
        TextField username = new TextField("Username");
        PasswordField password = new PasswordField("Password");
        TextField fiscalCode = new TextField("Codice Fiscale (16 caratteri)");
        TextField sport = new TextField("Sport praticato");

        ComboBox<Persona> doctorSelect = new ComboBox<>("Medico referente",
                ServiceLocator.getInstance().getAuthService().listByRole(Role.DOCTOR));
        doctorSelect.setItemLabelGenerator(Persona::getFullName);
        ComboBox<Persona> physioSelect = new ComboBox<>("Fisioterapista referente",
                ServiceLocator.getInstance().getAuthService().listByRole(Role.PHYSIO));
        physioSelect.setItemLabelGenerator(Persona::getFullName);

        TextField adminCode = new TextField("Codice speciale Amministratore");
        adminCode.setVisible(false);

        fullName.setWidth("340px");
        username.setWidth("340px");
        password.setWidth("340px");
        fiscalCode.setWidth("340px");
        sport.setWidth("340px");
        doctorSelect.setWidth("340px");
        physioSelect.setWidth("340px");
        adminCode.setWidth("340px");

        mode.addValueChangeListener(e -> {
            boolean isAdmin = e.getValue() != null && e.getValue().startsWith("Amministratore");
            fiscalCode.setVisible(!isAdmin);
            sport.setVisible(!isAdmin);
            doctorSelect.setVisible(!isAdmin);
            physioSelect.setVisible(!isAdmin);
            adminCode.setVisible(isAdmin);
        });

        Button submit = new Button("Completa registrazione", e -> {
            try {
                boolean isAdmin = mode.getValue() != null && mode.getValue().startsWith("Amministratore");
                Persona created;
                if (isAdmin) {
                    created = ServiceLocator.getInstance().getAuthService().registerAdminWithCode(
                            username.getValue(), password.getValue(), fullName.getValue(), adminCode.getValue());
                } else {
                    created = ServiceLocator.getInstance().getAuthService().registerPatientSelf(
                            username.getValue(), password.getValue(), fullName.getValue(),
                            fiscalCode.getValue(), sport.getValue(),
                            doctorSelect.getValue() != null ? doctorSelect.getValue().getId() : null,
                            physioSelect.getValue() != null ? physioSelect.getValue().getId() : null);
                }
                ServiceLocator.setCurrentUser(created);
                UI.getCurrent().navigate(DashboardView.class);
            } catch (Exception ex) {
                Notification.show(ex.getMessage(), 4000, Notification.Position.MIDDLE)
                        .addThemeVariants(NotificationVariant.LUMO_ERROR);
            }
        });
        submit.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        submit.setWidth("340px");

        Button backBtn = new Button("Torna al Login", e -> UI.getCurrent().navigate(LoginView.class));
        backBtn.addThemeVariants(ButtonVariant.LUMO_TERTIARY);

        add(title, info, mode, fullName, username, password, fiscalCode, sport,
                doctorSelect, physioSelect, adminCode, submit, backBtn);
    }
}
