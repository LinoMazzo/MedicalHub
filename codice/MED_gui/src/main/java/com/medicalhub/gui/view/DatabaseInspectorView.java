package com.medicalhub.gui.view;
import com.medicalhub.core.identity.Persona;
import com.medicalhub.core.repository.MedicalHubRepository;
import com.medicalhub.gui.session.ServiceLocator;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import java.util.List;

@Route(value = "database", layout = MainLayout.class)
@PageTitle("SQLite Inspector | MedicalHub")
public class DatabaseInspectorView extends VerticalLayout implements BeforeEnterObserver{
	private static final long serialVersionUID = 1L;
    private final Grid<List<String>> grid = new Grid<>();
    private final Persona actor = ServiceLocator.getCurrentUser().orElse(null);

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        if (actor == null || !actor.canAccessDatabase()) {
            event.rerouteTo(DashboardView.class);
        }
    }

    public DatabaseInspectorView() {
        setPadding(true);
        setSpacing(true);
        if (actor == null || !actor.canAccessDatabase()) return;

        add(new H2("SQLite Database Inspector"));

        List<String> tables = ServiceLocator.getInstance().getRepository().listTableNames();
        ComboBox<String> tableSelector = new ComboBox<>("Seleziona tabella SQLite", tables);
        tableSelector.setWidth("320px");
        tableSelector.addValueChangeListener(e -> {
            if (e.getValue() != null) {
                loadTable(e.getValue());
            }
        });
        add(tableSelector, grid);

        if (!tables.isEmpty()) {
            tableSelector.setValue(tables.get(0));
            loadTable(tables.get(0));
        }
    }

    private void loadTable(String tableName) {
        MedicalHubRepository.TableSnapshot snapshot =
                ServiceLocator.getInstance().getRepository().inspectTable(tableName);
        grid.removeAllColumns();
        for (int i = 0; i < snapshot.columns().size(); i++) {
            final int colIdx = i;
            grid.addColumn(row -> colIdx < row.size() ? row.get(colIdx) : "")
                    .setHeader(snapshot.columns().get(colIdx))
                    .setAutoWidth(true);
        }
        grid.setItems(snapshot.rows());
    }
}
