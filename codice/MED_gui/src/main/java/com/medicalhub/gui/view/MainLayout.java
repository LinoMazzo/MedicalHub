package com.medicalhub.gui.view;

import com.medicalhub.core.identity.Persona;
import com.medicalhub.gui.session.ServiceLocator;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.component.applayout.DrawerToggle;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.sidenav.SideNav;
import com.vaadin.flow.component.sidenav.SideNavItem;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;

/**
 * Layout principale Vaadin con navigazione laterale rigorosamente filtrata per Player-Role.
 */
public class MainLayout extends AppLayout implements BeforeEnterObserver {
    private static final long serialVersionUID = 1L;

    public MainLayout() {
        createHeader();
        createDrawer();
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        if (ServiceLocator.getCurrentUser().isEmpty()) {
            event.rerouteTo(LoginView.class);
        }
    }

    private void createHeader() {
        H1 logo = new H1("MedicalHub");
        logo.getStyle().set("font-size", "1.15rem").set("margin", "0");

        String userInfo = ServiceLocator.getCurrentUser()
                .map(u -> u.getFullName() + " (" + u.getRole().getDisplayName() + ")")
                .orElse("Ospite");
        Span userBadge = new Span(userInfo);

        Button logoutBtn = new Button("Esci", VaadinIcon.SIGN_OUT.create(), e -> {
            ServiceLocator.logout();
            UI.getCurrent().navigate(LoginView.class);
        });
        logoutBtn.addThemeVariants(ButtonVariant.LUMO_TERTIARY);

        HorizontalLayout right = new HorizontalLayout(userBadge, logoutBtn);
        right.setAlignItems(FlexComponent.Alignment.CENTER);

        HorizontalLayout header = new HorizontalLayout(new DrawerToggle(), logo, right);
        header.setWidthFull();
        header.setAlignItems(FlexComponent.Alignment.CENTER);
        header.expand(logo);
        header.getStyle().set("padding", "0 1rem");
        addToNavbar(header);
    }

    private void createDrawer() {
        SideNav nav = new SideNav();
        Persona actor = ServiceLocator.getCurrentUser().orElse(null);
        nav.addItem(new SideNavItem("Bacheca", DashboardView.class, VaadinIcon.HOME.create()));
        nav.addItem(new SideNavItem("Piani Riabilitativi", PlansView.class, VaadinIcon.CLIPBOARD_TEXT.create()));
        nav.addItem(new SideNavItem("Agenda e Sedute", AgendaView.class, VaadinIcon.CALENDAR.create()));
        nav.addItem(new SideNavItem("Esercizi e Questionari", ExercisesView.class, VaadinIcon.HEART.create()));
        nav.addItem(new SideNavItem("Richieste e Pacchetti", OperationsView.class, VaadinIcon.CLIPBOARD_CHECK.create()));
        if (actor != null && actor.canCreateStaff()) {
            nav.addItem(new SideNavItem("Gestione Staff (Admin)", StaffAdminView.class, VaadinIcon.USERS.create()));
        }
        if (actor != null && actor.canAccessDatabase()) {
            nav.addItem(new SideNavItem("SQLite Inspector", DatabaseInspectorView.class, VaadinIcon.DATABASE.create()));
        }
        addToDrawer(nav);
    }
}
