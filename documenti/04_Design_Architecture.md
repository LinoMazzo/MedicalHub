# DOCUMENTO 4: DESIGN

**Progetto:** MedicalHub  
**Corso:** Ingegneria del Software — A.A. 2026/27, Università degli Studi di Bergamo  
**Docenti:** Prof. Angelo Gargantini, Dott.ssa Silvia Bonfanti  
**Team:** Franchini Mattia (1099581), Ghislanzoni Fabio (1099423), Mazzoleni Lino (1098962), Ivasco Riccardo (1101140)  

### Storico delle Versioni
| Versione | Data | Autori | Descrizione delle modifiche |
| :--- | :--- | :--- | :--- |
| **1.0.0** | 30/11/2026 | Franchini Mattia | Prima stesura del Documento di Design (Modelling, Architecture, Design & Pattern) |
| **1.1.0** | 30/11/2026 | Mazzoleni Lino | Aggiunta software architecture |

---


## 1. Introduzione e Organizzazione dei Modelli
Il presente documento descrive l'architettura software e il design dettagliato di **MedicalHub**, facendo riferimento ai principi teorici di progettazione architetturale e di dettaglio trattati in *H. van Vliet, Software Engineering (Capitoli 11 e 12)* e alla notazione UML 2.x standardizzata in *UML @ Classroom*.

### 1.1 Posizionamento dei Diagrammi e Sorgenti UML
In conformità alla struttura del repository definita nel *Project Plan* (Documento 1, §14) e nel *Project Management* (Documento 2, §2.2):
* **Sorgente StarUML v5:** tutti i diagrammi sono modellati e mantenuti sincronizzati in un unico file di progetto StarUML salvato nella cartella **`documenti/models/MedicalHub.mdj`**.
* **Immagini esportate:** tutte le viste esportate in formato grafico (`.png`) inserite nella presente relazione sono raccolte nella cartella dedicata **`documenti/immagini/`**.

### 1.2 Tracciabilità ed Evoluzioni rispetto alla Specifica Iniziale (Doc 3)
Rispetto alla prima bozza del Documento 3 (*Requisiti*), durante gli Sprint 3 e 4 il team ha formalizzato tre scelte evolutive motivate:
1. **Adozione di Vaadin Flow + Embedded Jetty 12 al posto di Spring Boot / REST:** per evitare l'overhead configurativo e il peso a runtime di Spring Boot, il layer `MED_gui` è stato sviluppato interamente in Java con **Vaadin Flow 24.4.12** servito da **Eclipse Jetty 12** embedded. Tutto il frontend web viene compilato ed eseguito come codice Java puro senza dover scrivere controller REST o codice JavaScript separato, mantenendo l'esecuzione locale su `localhost:8080` con un singolo `main()`.
2. **Semplificazione del perimetro clinico (rimozione fatturazione):** su indicazione progettuale di raffinamento, i requisiti accessori legati a tariffe, paganti e fatturazione (`REQ-F-28`, `REQ-F-29`) sono stati esclusi dalla release corrente per concentrare il dominio sulla gestione clinica (piani, agende, esercizi domiciliari, pacchetti sedute, questionari NRS, alert e certificazione PDF).
3. **Semplificazione della gestione accessi e raffinamento Player-Role:** rimosso il modulo `security` dedicato all'hashing crittografico in favore di una chiara gerarchia orientata agli oggetti **Player-Role** (`Persona` astratta + ruoli `Patient`, `Doctor`, `Physio`, `Secretary`, `Admin`) con controlli di autorizzazione granulari nei servizi di dominio.

### 1.3 Riferimento al Use Case Diagram
La modellazione dei casi d'uso (**Use Case Diagram**, *UML @ Classroom*) è già stata presentata e dettagliata nel **Documento 3 (`03_Requirements.md`, §4.3, Figure 1a–1d)**, unitamente alle specifiche testuali degli scenari principali (`UC-01` – `UC-23`) e alla matrice di tracciabilità verso i requisiti funzionali (`REQ-F-*`). I diagrammi architetturali e comportamentali riportati nelle sezioni seguenti raffinano operativamente tali casi d'uso.

---


### 2.1 Class Diagram e Generazione del Codice (MDA / Javazzar)

Seguendo un approccio *Model-Driven Architecture* (MDA) parziale, dal Class Diagram di dominio definito in StarUML v5 è stata generata tramite l'estensione **Javazzar** la prima versione dello scheletro Java (dichiarazioni di package, classi, interfacce, attributi privati, associazioni e firme dei metodi).

* **Classi generate da StarUML e raffinate manualmente:** `Persona`, `UserRole`, `Role`, `PatientRole`, `DoctorRole`, `PhysioRole`, `SecretaryRole`, `AdminRole`, `RehabPlan`, `RehabPhase`, `ExitCriterion`, `PlanStatus`, `Session`, `HomeExercise`, `Questionnaire`, `Resource`, `SessionPackage`, `ClinicalRequest`, `ClinicalAlert`, `RehabPlanState` (con i 6 stati concreti), `ClinicalEventListener`, `DoctorAlertNotifier`, `PatientReminderNotifier`, `MedicalHubRepository`.
* **Classi e corpi implementati manualmente:** logica di business dei servizi (`AuthService`, `PlanService`, `BookingService`), `record` immutabili (`Certificate`, `TableSnapshot`), eccezioni (`InvalidPlanStateException`, `ResourceConflictException`), intero modulo `MED_database` (`DatabaseConnection`, `SchemaInitializer`, DAO JDBC) e viste Vaadin in `MED_gui`.

Per garantire la massima leggibilità, il Class Diagram è articolato in due viste complementari (sorgente completo: `/documenti/models/MedicalHub.mdj`).


---

### 2.2 State Machine Diagram (`RehabPlan`)

Il ciclo di vita del `RehabPlan` governa l'operatività clinica dell'intero sistema ed è implementato tramite lo **State Pattern** nel package `com.medicalhub.core.state` (`RehabPlanState` e classi concrete `DraftState`, `PrescribedState`, `InProgressState`, `SuspendedState`, `CompletedState`, `ClearedState`).

Il diagramma seguente modella in modo dettagliato stati, stato composito (`Active`), pseudo-stato di storia superficiale (`H`), guardie booleane (`[...]`), azioni sulle transizioni (`/ ...`), azioni interne (`entry`/`do`) ed eventi temporali (`after`):

<!-- INSERIRE QUI IL DIAGRAMMA MERMAID / IMMAGINE: State Machine Diagram di RehabPlan -->

---

### 2.3 Sequence Diagram (Prenotazione Seduta con Controllo Conflitti e Pacchetto)

Il Sequence Diagram rappresenta lo scenario critico di prenotazione di una seduta da 45 minuti (`UC-07` + `UC-08` + `UC-09`), evidenziando il coordinamento tra interfaccia grafica (`AgendaView`), logica applicativa (`BookingService`), stato del piano (`RehabPlanState`), persistenza (`MedicalHubRepository`) e notifiche (`PatientReminderNotifier`).

Il flusso include i frammenti combinati **`alt`** (slot libero vs conflitto su fisioterapista, risorsa o paziente), **`opt`** (scalatura automatica di un `SessionPackage` attivo a scadenza più vicina) e **`loop`** (ricerca di fino a 3 fasce feriali alternative nei 14 giorni successivi tramite `proposeAlternativeSlots`):

<!-- INSERIRE QUI IL DIAGRAMMA MERMAID / IMMAGINE: Sequence Diagram di BookingService.bookSession -->

---

## 3 Software Architecture

### 3.1 Stile Architetturale e Architectural Views

In riferimento al Capitolo 11 del testo di riferimento (Van Vliet), l'architettura di MedicalHub combina tre stili architetturali complementari:
1. **Layered Architecture (Architettura a Strati) con Dependency Inversion:** Il sistema è decomposto fisicamente in tre progetti Maven disaccoppiati (`MED_gui` $\rightarrow$ `MED_core` $\leftarrow$ `MED_database`). Il modulo centrale `MED_core` non ha alcuna dipendenza né verso il layer di presentazione né verso il driver SQLite, grazie all'interfaccia `MedicalHubRepository` implementata da `SqliteMedicalHubRepository`.
2. **Event-Driven / Publish-Subscribe:** Le notifiche cliniche (alert su dolore/ROM, promemoria 24h, esiti delle richieste) sono disaccoppiate tramite `DoctorAlertNotifier` e `PatientReminderNotifier` verso listener registrati a runtime (`ClinicalEventListener`).
3. **Client-Server Locale (Web Application):** `MED_gui` integra un server HTTP/WebSocket embedded (**Eclipse Jetty 12**) con framework **Vaadin Flow**, consentendo la fruizione da browser web locale senza installazioni lato client né application server esterni.

Per documentare l'architettura da più punti di vista, si presentano tre **Architectural Views**:

#### A. Logical / Module View
* **Presentation Layer (`MED_gui`):** Gestisce autenticazione di sessione (`ServiceLocator` su `VaadinSession`), routing delle viste (`MainLayout`, `LoginView`, `RegisterView`, `DashboardView`, `PlansView`, `AgendaView`, `ExercisesView`, `OperationsView`, `StaffAdminView`, `DatabaseInspectorView`), validazione UI e generazione dei PDF (`ServiceLocator.buildCertificatePdf`).
* **Business & Domain Layer (`MED_core`):** Contiene tutte le entità di dominio, la logica delle transizioni di stato, il controllo conflitti su slot da 45 minuti, il calcolo LSI e le regole autorizzative basate sui ruoli.
* **Data Access Layer (`MED_database`):** Incapsula la connessione SQLite (`DatabaseConnection`), l'inizializzazione/seed dello schema (`SchemaInitializer`) e i DAO JDBC transazionali (`PersonDao`, `PlanDao`, `SessionDao`, `OperationsDao`).

### 3.2 Librerie Esterne Gestite via Maven

Le dipendenze esterne integrate e utilizzate nei file `pom.xml` dei moduli sono:
* **Vaadin Flow** (`com.vaadin`): framework UI web component-based lato server (`AppLayout`, `Grid`, `ComboBox`, `DateTimePicker`, `StreamResource`).
* **Eclipse Jetty 12 EE10** (`org.eclipse.jetty.ee10`): servlet container e WebSocket server embedded (`MedicalHubApp`).
* **SQLite JDBC Driver (`org.xerial:sqlite-jdbc`)**: driver per l'accesso al DBMS embedded `medicalhub.db`.
* **OpenPDF (`com.github.librepdf:openpdf`, package `com.lowagie.text`)**: generazione programmatica dei certificati di idoneità sportiva in formato `.pdf` (`ServiceLocator.buildCertificatePdf`).
* **JUnit 5 (`org.junit.jupiter`)**: framework per i test di unità e integrazione in `src/test/java` su tutti e tre i moduli.

---

## 4 Software Design

### 4.1 Principi Object-Oriented e Costrutti Java Moderni

Il design dettagliato applica sistematicamente i principi di progettazione orientata agli oggetti (Cap. 12 Van Vliet):
* **Information Hiding & Incapsulamento:** Tutti gli attributi delle entità di dominio e dei servizi sono dichiarati `private`; le collezioni esposte verso l'esterno sono protette contro modifiche non autorizzate (es. `Collections.unmodifiableCollection(roles.values())` in `Persona.getRoles()`).
* **Astrazione e Polimorfismo (`@Override`):** Le capacità autorizzative e i comportamenti specifici di stato sono delegati polimorficamente alle sottoclassi di `UserRole` e alle implementazioni di `RehabPlanState`, evitando strutture condizionali rigide.
* **Immutabilità e Costrutti Java Moderni (Java 17/21):**
  * **`record`:** Utilizzati per rappresentare oggetti valore immutabili come `Certificate` e `MedicalHubRepository.TableSnapshot`.
  * **Stream API, Lambda e `Optional<T>`:** Utilizzati nei filtri clinici, nella ricerca del pacchetto attivo a scadenza più prossima (`min(Comparator.comparing(...))`) e nei contratti di persistenza per prevenire `NullPointerException`.
  * **`@FunctionalInterface`:** Applicata a `ClinicalEventListener` per registrare i listener tramite *method reference* (`repository::saveNotification`).

### 4.2 Design Pattern Applicati

In fase di progettazione sono stati applicati quattro design pattern principali per isolare le dimensioni variabili del sistema:

| Pattern | Classi Coinvolte | Problema Risolto & Beneficio |
| :--- | :--- | :--- |
| **Player-Role** | `Persona` (*Player*), `UserRole` (*AbstractRole*), `PatientRole`, `DoctorRole`, `PhysioRole`, `SecretaryRole`, `AdminRole` (*ConcreteRole*) | Consente a una stessa persona fisica di ricoprire uno o più ruoli dinamicamente (es. un Medico che diventa anche Paziente) senza ricorrere a gerarchie rigide o duplicazione di anagrafiche; centralizza i permessi aggregati in `Persona` e li persiste su `persons` + `person_roles`. |
| **State** | `RehabPlan` (*Context*), `RehabPlanState` (*State*), `DraftState`, `PrescribedState`, `InProgressState`, `SuspendedState`, `CompletedState`, `ClearedState` | Incapsula le regole di transizione consentite per ciascuno stato del piano riabilitativo. Operazioni non ammesse sollevano `InvalidPlanStateException`. `SuspendedState` conserva `previousActiveStatus` per ripristinare correttamente lo stato precedente alla ripresa. |
| **Observer** | `DoctorAlertNotifier`, `PatientReminderNotifier` (*Subject*), `ClinicalEventListener` (*Observer*) | Disaccoppia l'emissione di alert clinici (dolore NRS $\ge 7$, calo ROM, complicanze, piani fermi) e promemoria (24h prima, solleciti NRS) dal meccanismo di consegna e persistenza su tabella `notifications`. |
| **Singleton** | `DatabaseConnection` | Garantisce un'unica istanza controllata e *thread-safe* (`synchronized`) della connessione JDBC verso `jdbc:sqlite:medicalhub.db`, abilitando `PRAGMA foreign_keys = ON` e offrendo `configureForTests(...)` per isolare la suite JUnit. |
