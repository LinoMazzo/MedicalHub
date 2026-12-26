package com.medicalhub.gui.view;
import com.medicalhub.core.model.clinical.HomeExercise;
import com.medicalhub.core.model.clinical.Questionnaire;
import com.medicalhub.core.model.clinical.RehabPlan;
import com.medicalhub.core.model.identity.Persona;
import com.medicalhub.core.model.identity.Role;
import com.medicalhub.gui.ServiceLocator;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

@Route(value = "exercises", layout = MainLayout.class)
@PageTitle("Esercizi e Questionari | MedicalHub")

public class ExerciseView extends VerticalLayout{
	private static final long serialVersionUID = 1L;
    private final Grid<HomeExercise> exerciseGrid = new Grid<>(HomeExercise.class, false);
    private final Grid<Questionnaire> questionnaireGrid = new Grid<>(Questionnaire.class, false);
    private final Persona actor = ServiceLocator.getCurrentUser().orElse(null);

    public ExercisesView() {
        setPadding(true);
        setSpacing(true);
        if (actor == null) return;

        add(new H2("Esercizi Domiciliari & Autovalutazione NRS"));

        if (actor.canAssignExercises()) {
            add(buildAssignExerciseBar());
        }

        exerciseGrid.addColumn(HomeExercise::getTitle).setHeader("Esercizio");
        exerciseGrid.addColumn(HomeExercise::getDescription).setHeader("Descrizione");
        exerciseGrid.addColumn(e -> "Livello " + e.getDifficulty() + "/3").setHeader("Difficoltà");
        exerciseGrid.addColumn(HomeExercise::getImageUrl).setHeader("Immagine");
        if (actor.canAssignExercises()) {
            exerciseGrid.addComponentColumn(ex -> {
                Button del = new Button("Rimuovi", e -> {
                    try {
                        ServiceLocator.getInstance().getBookingService().deleteExercise(actor, ex.getId());
                        refresh();
                    } catch (Exception err) {
                        Notification.show(err.getMessage(), 3000, Notification.Position.MIDDLE);
                    }
                });
                del.addThemeVariants(ButtonVariant.LUMO_ERROR, ButtonVariant.LUMO_SMALL);
                return del;
            }).setHeader("Azioni");
        }
        add(new H3("Scheda Esercizi Domiciliari"), exerciseGrid);

        if (actor.getRole() == Role.PATIENT) {
            add(buildQuestionnaireBar());
        }
        questionnaireGrid.addColumn(Questionnaire::getPlanId).setHeader("Piano");
        questionnaireGrid.addColumn(q -> q.getPainNrs() + "/10").setHeader("Dolore NRS");
        questionnaireGrid.addColumn(q -> q.getMobilityScore() + "/10").setHeader("Mobilità");
        questionnaireGrid.addColumn(Questionnaire::getNotes).setHeader("Note");
        add(new H3("Questionari Periodici NRS"), questionnaireGrid);

        refresh();
    }

    private HorizontalLayout buildAssignExerciseBar() {
        ComboBox<Persona> patient = new ComboBox<>("Paziente", ServiceLocator.getInstance().getAuthService().listPatients());
        patient.setItemLabelGenerator(Persona::getFullName);
        TextField title = new TextField("Titolo esercizio");
        TextField desc = new TextField("Descrizione");
        TextField img = new TextField("URL / percorso immagine");
        IntegerField difficulty = new IntegerField("Difficoltà (1-3)");
        difficulty.setMin(1);
        difficulty.setMax(3);
        difficulty.setValue(2);

        Button addBtn = new Button("Assegna esercizio", e -> {
            try {
                if (patient.getValue() == null) throw new IllegalArgumentException("Selezionare un paziente.");
                ServiceLocator.getInstance().getBookingService().assignExercise(
                        actor, patient.getValue().getId(), null,
                        title.getValue(), desc.getValue(), img.getValue(), difficulty.getValue());
                refresh();
                Notification.show("Esercizio domiciliare assegnato.");
            } catch (Exception ex) {
                Notification.show(ex.getMessage(), 3500, Notification.Position.MIDDLE)
                        .addThemeVariants(NotificationVariant.LUMO_ERROR);
            }
        });
        addBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        HorizontalLayout bar = new HorizontalLayout(patient, title, desc, img, difficulty, addBtn);
        bar.setAlignItems(Alignment.END);
        return bar;
    }

    private HorizontalLayout buildQuestionnaireBar() {
        ComboBox<RehabPlan> planSelect = new ComboBox<>("Piano",
                ServiceLocator.getInstance().getPlanService().listPlansForActor(actor));
        planSelect.setItemLabelGenerator(RehabPlan::getTitle);
        IntegerField pain = new IntegerField("Dolore NRS (0-10)");
        pain.setMin(0);
        pain.setMax(10);
        pain.setValue(3);
        IntegerField mobility = new IntegerField("Mobilità (0-10)");
        mobility.setMin(0);
        mobility.setMax(10);
        mobility.setValue(7);
        TextField notes = new TextField("Note paziente");

        Button sendBtn = new Button("Invia questionario", e -> {
            try {
                if (planSelect.getValue() == null) throw new IllegalArgumentException("Selezionare un piano.");
                ServiceLocator.getInstance().getPlanService().submitQuestionnaire(
                        actor, planSelect.getValue().getId(), pain.getValue(), mobility.getValue(), notes.getValue());
                refresh();
                Notification.show(pain.getValue() >= 7
                        ? "Questionario inviato: dolore >= 7, alert inviato al Medico!"
                        : "Questionario NRS registrato.");
            } catch (Exception ex) {
                Notification.show(ex.getMessage(), 3500, Notification.Position.MIDDLE)
                        .addThemeVariants(NotificationVariant.LUMO_ERROR);
            }
        });
        sendBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        HorizontalLayout bar = new HorizontalLayout(planSelect, pain, mobility, notes, sendBtn);
        bar.setAlignItems(Alignment.END);
        return bar;
    }

    private void refresh() {
        exerciseGrid.setItems(ServiceLocator.getInstance().getBookingService().listExercisesForActor(actor));
        questionnaireGrid.setItems(ServiceLocator.getInstance().getPlanService().listQuestionnairesForActor(actor));
    }
}
