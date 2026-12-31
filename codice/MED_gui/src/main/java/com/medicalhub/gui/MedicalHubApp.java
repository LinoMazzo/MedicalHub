package com.medicalhub.gui;
import com.medicalhub.gui.session.ServiceLocator;
import com.medicalhub.gui.view.AgendaView;
import com.medicalhub.gui.view.DashboardView;
import com.medicalhub.gui.view.DatabaseInspectorView;
import com.medicalhub.gui.view.ExercisesView;
import com.medicalhub.gui.view.LoginView;
import com.medicalhub.gui.view.PlansView;
import com.medicalhub.gui.view.RegisterView;
import com.medicalhub.gui.view.OperationsView;
import com.medicalhub.gui.view.StaffAdminView;
import com.vaadin.base.devserver.BrowserLiveReloadAccessorImpl;
import com.vaadin.base.devserver.DevModeHandlerManagerImpl;
import com.vaadin.base.devserver.startup.DevModeStartupListener;
import com.vaadin.flow.di.LookupInitializer;
import com.vaadin.flow.router.RouteConfiguration;
import com.vaadin.flow.server.VaadinServlet;
import com.vaadin.flow.server.startup.ErrorNavigationTargetInitializer;
import com.vaadin.flow.server.startup.LookupServletContainerInitializer;
import com.vaadin.flow.server.startup.RouteRegistryInitializer;
import com.vaadin.flow.server.startup.VaadinAppShellInitializer;
import jakarta.servlet.ServletException;
import java.util.HashSet;
import java.util.Set;
import org.eclipse.jetty.ee10.servlet.ServletContextHandler;
import org.eclipse.jetty.ee10.servlet.ServletHolder;
import org.eclipse.jetty.ee10.websocket.jakarta.server.config.JakartaWebSocketServletContainerInitializer;
import org.eclipse.jetty.server.Server;

public class MedicalHubApp {
	public static class MedicalHubVaadinServlet extends VaadinServlet {
        private static final long serialVersionUID = 1L;

        @Override
        protected void servletInitialized() throws ServletException {
            super.servletInitialized();
            RouteConfiguration config = RouteConfiguration.forApplicationScope();
            registerIfAbsent(config, LoginView.class);
            registerIfAbsent(config, RegisterView.class);
            registerIfAbsent(config, DashboardView.class);
            registerIfAbsent(config, PlansView.class);
            registerIfAbsent(config, AgendaView.class);
            registerIfAbsent(config, ExercisesView.class);
            registerIfAbsent(config, OperationsView.class);
            registerIfAbsent(config, StaffAdminView.class);
            registerIfAbsent(config, DatabaseInspectorView.class);
        }

        private void registerIfAbsent(RouteConfiguration config, Class<? extends com.vaadin.flow.component.Component> viewClass) {
            if (!config.isRouteRegistered(viewClass)) {
                config.setAnnotatedRoute(viewClass);
            }
        }
    }

    public static Server createServer(int port) {
        ServiceLocator.getInstance();
        Server server = new Server(port);

        ServletContextHandler context = new ServletContextHandler(ServletContextHandler.SESSIONS);
        context.setContextPath("/");
        context.setClassLoader(MedicalHubApp.class.getClassLoader());
        JakartaWebSocketServletContainerInitializer.configure(context, null);

        Set<Class<?>> lookupClasses = new HashSet<>(LookupInitializer.getDefaultImplementations());
        lookupClasses.add(LookupInitializer.class);
        lookupClasses.add(DevModeHandlerManagerImpl.class);
        lookupClasses.add(BrowserLiveReloadAccessorImpl.class);
        context.addServletContainerInitializer(
                new LookupServletContainerInitializer(), lookupClasses.toArray(Class<?>[]::new));

        context.addServletContainerInitializer(
                new RouteRegistryInitializer(),
                LoginView.class,
                RegisterView.class,
                DashboardView.class,
                PlansView.class,
                AgendaView.class,
                ExercisesView.class,
                OperationsView.class,
                StaffAdminView.class,
                DatabaseInspectorView.class);
        context.addServletContainerInitializer(new ErrorNavigationTargetInitializer());
        context.addServletContainerInitializer(new VaadinAppShellInitializer());
        context.addServletContainerInitializer(new DevModeStartupListener());

        ServletHolder servletHolder = new ServletHolder(new MedicalHubVaadinServlet());
        servletHolder.setInitOrder(1);
        servletHolder.setInitParameter("vaadin.productionMode", "false");
        context.addServlet(servletHolder, "/*");

        server.setHandler(context);
        return server;
    }

    public static void main(String[] args) throws Exception {
        int port = 8080;
        Server server = createServer(port);
        server.start();
        System.out.println("MedicalHub Vaadin GUI avviata su http://localhost:" + port);
        server.join();
    }
}
