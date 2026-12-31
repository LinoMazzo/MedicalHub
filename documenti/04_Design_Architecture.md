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
| **1.1.1** | 01/12/2026 | Ghislanzoni Fabio | Aggiunta Class Diagram |
| **1.1.2** | 01/12/2026 | Mazzoleni Lino | Aggiunta State Diagram |
| **1.1.3** | 01/12/2026 | Franchini Mattia | Aggiunta Sequence Diagram |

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

```mermaid
classDiagram
    direction TB

    %% ========================================================
    %% PATTERN 1: PLAYER-ROLE (com.medicalhub.core.model.identity)
    %% ========================================================
    class Persona {
        -String id
        -String username
        -String password
        -String fullName
        -boolean active
        -Map~Role, UserRole~ roles
        +addRole(UserRole role) void
        +removeRole(Role roleType) boolean
        +hasRole(Role roleType) boolean
        +getRole(Class roleClass) Optional~T~
        +getRoles() Collection~UserRole~
        +getRole() Role
        +getSummary() String
        +canCreateStaff() boolean
        +canManagePlans() boolean
        +canBookSessions() boolean
        +canAccessDatabase() boolean
        +canViewCertificate(boolean planCleared) boolean
    }

    class UserRole {
        <<abstract>>
        -Role roleType
        +getRoleType() Role
        +getSummary(Persona player)* String
        +canCreateStaff() boolean
        +canManagePlans() boolean
        +canBookSessions() boolean
        +canAccessDatabase() boolean
        +canViewCertificate(boolean planCleared) boolean
    }

    class Role {
        <<enumeration>>
        PATIENT
        DOCTOR
        PHYSIO
        SECRETARY
        ADMIN
    }

    class PatientRole {
        -String fiscalCode
        -String sport
        -String assignedDoctorId
        -String assignedPhysioId
        +getSummary(Persona player) String
        +canViewCertificate(boolean planCleared) boolean
    }

    class DoctorRole {
        -String specialization
        -String licenseNumber
        +getSummary(Persona player) String
        +canManagePlans() boolean
        +canViewCertificate(boolean planCleared) boolean
    }

    class PhysioRole {
        -String specialization
        -String licenseNumber
        +getSummary(Persona player) String
        +canBookSessions() boolean
        +canDeleteSessions() boolean
        +canAssignExercises() boolean
    }

    class SecretaryRole {
        -String deskDepartment
        +getSummary(Persona player) String
        +canBookSessions() boolean
        +canManagePackages() boolean
        +canAccessDatabase() boolean
    }

    class AdminRole {
        -String adminCodeUsed
        +getSummary(Persona player) String
        +canCreateStaff() boolean
        +canManagePlans() boolean
        +canAccessDatabase() boolean
    }

    UserRole <|-- PatientRole
    UserRole <|-- DoctorRole
    UserRole <|-- PhysioRole
    UserRole <|-- SecretaryRole
    UserRole <|-- AdminRole
    Persona "1" *-- "1..*" UserRole : has roles
    UserRole ..> Role : typed by

    %% ========================================================
    %% MODELLO CLINICO (com.medicalhub.core.model.clinical)
    %% ========================================================
    class RehabPlan {
        -String id
        -String patientId
        -String doctorId
        -String title
        -String diagnosis
        -String joint
        -String side
        -double baselineRom
        -int baselinePain
        -double baselineStrength
        -int painAlertThreshold
        -double romDropThreshold
        -PlanStatus status
        -int currentPhaseIndex
        -List~RehabPhase~ phases
        -List~ExitCriterion~ exitCriteria
        +getCurrentPhase() RehabPhase
        +isLastPhase() boolean
        +getTotalPlannedSessions() int
    }

    class PlanStatus {
        <<enumeration>>
        DRAFT
        PRESCRIBED
        IN_PROGRESS
        SUSPENDED
        COMPLETED
        CLEARED
    }

    class RehabPhase {
        -String id
        -int orderIndex
        -String name
        -int plannedSessions
        -int completedSessions
        -List~String~ therapies
        -double targetRom
        -int targetPain
        -boolean passed
        +isValidForPrescription() boolean
        +hasRemainingSessions() boolean
    }

    class ExitCriterion {
        -String id
        -String parameter
        -Operator operator
        -double threshold
        +isSatisfied(Double actualValue) boolean
        +describe() String
    }

    class Session {
        -String id
        -String planId
        -int phaseIndex
        -String patientId
        -String physioId
        -String resourceId
        -String therapyName
        -LocalDateTime startTime
        -int durationMinutes
        -Status status
        -Double romFlexion
        -Double romExtension
        -Integer painNrs
        -Double lsiPercent
        -boolean complicationReported
        -String notes
        -String packageIdUsed
        +getEndTime() LocalDateTime
        +overlaps(LocalDateTime other, int dur) boolean
    }

    class HomeExercise {
        -String id
        -String patientId
        -String physioId
        -String planId
        -String title
        -String description
        -String imageUrl
        -int difficulty
    }

    class Questionnaire {
        -String id
        -String planId
        -String patientId
        -int painNrs
        -int mobilityScore
        -String notes
        -LocalDateTime submittedAt
    }

    class Certificate {
        <<record>>
        +String id
        +String planId
        +String patientId
        +String doctorId
        +LocalDateTime issuedAt
        +String criteriaSummary
        +String verificationCode
    }

    RehabPlan "1" *-- "1..*" RehabPhase : phases
    RehabPlan "1" *-- "1..*" ExitCriterion : exitCriteria
    RehabPlan "1" *-- "0..*" Session : sessions
    RehabPlan "1" --> "0..*" HomeExercise : prescribes
    RehabPlan "1" --> "0..*" Questionnaire : tracks
    RehabPlan ..> PlanStatus : status
    RehabPlan ..> Certificate : produces

    Persona "1" --> "0..*" RehabPlan : patient / doctor
    Persona "1" --> "0..*" Session : patient / physio

    %% ========================================================
    %% MODELLO OPERATIVO (com.medicalhub.core.model.operations)
    %% ========================================================
    class Resource {
        -String id
        -String name
        -String type
        -int capacity
        -boolean available
    }

    class SessionPackage {
        -String id
        -String patientId
        -String name
        -int totalSessions
        -int remainingSessions
        -LocalDate expiryDate
        +isActiveOn(LocalDate date) boolean
        +consumeOne(LocalDate date) boolean
        +renew(int extra, LocalDate newExpiry) void
    }

    class ClinicalRequest {
        -String id
        -Type type
        -String planId
        -String sessionId
        -String requesterId
        -String targetAssigneeId
        -String motivation
        -Status status
    }

    class ClinicalAlert {
        -String id
        -String planId
        -String patientId
        -String doctorId
        -String source
        -String message
        -Outcome outcome
        +isOpen() boolean
    }

    Session "0..*" --> "1" Resource : allocated room
    Session "0..*" --> "0..1" SessionPackage : consumes
    ClinicalRequest "0..*" --> "1" RehabPlan : targets
    ClinicalAlert "0..*" --> "1" RehabPlan : references

    %% ========================================================
    %% PATTERN 2: STATE PATTERN (com.medicalhub.core.state)
    %% ========================================================
    class RehabPlanState {
        <<interface>>
        +prescribe(RehabPlan plan, boolean conflict) void
        +startInProgress(RehabPlan plan) void
        +approveNextPhase(RehabPlan plan, boolean criteriaMet) void
        +extendPhase(RehabPlan plan, int extra) void
        +suspend(RehabPlan plan) void
        +resume(RehabPlan plan) void
        +complete(RehabPlan plan, boolean allCriteriaMet) void
        +clear(RehabPlan plan) void
        +canBookSession() boolean
        +forStatus(PlanStatus status)$ RehabPlanState
    }

    class DraftState {
        +prescribe(RehabPlan plan, boolean conflict) void
    }
    class PrescribedState {
        +startInProgress(RehabPlan plan) void
        +suspend(RehabPlan plan) void
    }
    class InProgressState {
        +canBookSession() boolean
        +approveNextPhase(RehabPlan plan, boolean criteriaMet) void
        +extendPhase(RehabPlan plan, int extra) void
        +suspend(RehabPlan plan) void
        +complete(RehabPlan plan, boolean allCriteriaMet) void
    }
    class SuspendedState {
        +resume(RehabPlan plan) void
    }
    class CompletedState {
        +clear(RehabPlan plan) void
    }
    class ClearedState

    RehabPlanState <|.. DraftState
    RehabPlanState <|.. PrescribedState
    RehabPlanState <|.. InProgressState
    RehabPlanState <|.. SuspendedState
    RehabPlanState <|.. CompletedState
    RehabPlanState <|.. ClearedState
    RehabPlan "1" o-- "1" RehabPlanState : delegates lifecycle

    %% ========================================================
    %% PATTERN 3: OBSERVER PATTERN (com.medicalhub.core.observer)
    %% ========================================================
    class ClinicalEventListener {
        <<interface>>
        +onNotification(String recipientId, String category, String message)* void
    }

    class DoctorAlertNotifier {
        -List~ClinicalEventListener~ listeners
        +addListener(ClinicalEventListener l) void
        +removeListener(ClinicalEventListener l) void
        +notifyDoctor(String docId, String cat, String msg) void
    }

    class PatientReminderNotifier {
        -List~ClinicalEventListener~ listeners
        +addListener(ClinicalEventListener l) void
        +removeListener(ClinicalEventListener l) void
        +notifyUser(String userId, String cat, String msg) void
    }

    DoctorAlertNotifier "1" o-- "0..*" ClinicalEventListener : listeners
    PatientReminderNotifier "1" o-- "0..*" ClinicalEventListener : listeners
    ClinicalAlert ..> DoctorAlertNotifier : triggered by
```
---

### 2.2 State Machine Diagram (`RehabPlan`)

Il ciclo di vita del `RehabPlan` governa l'operatività clinica dell'intero sistema ed è implementato tramite lo **State Pattern** nel package `com.medicalhub.core.state` (`RehabPlanState` e classi concrete `DraftState`, `PrescribedState`, `InProgressState`, `SuspendedState`, `CompletedState`, `ClearedState`).

Il diagramma seguente modella in modo dettagliato stati, stato composito (`Active`), pseudo-stato di storia superficiale (`H`), guardie booleane (`[...]`), azioni sulle transizioni (`/ ...`), azioni interne (`entry`/`do`) ed eventi temporali (`after`):
```mermaid
stateDiagram-v2
    [*] --> Bozza

    Bozza --> Prescritto : prescriviPiano [ruolo == Medico || ruolo == Admin] /\nregistraDataStato(),\nnotificaPaziente()
    
    Bozza --> Annullato : annullaPiano [ruolo == Medico || ruolo == Admin] /\neliminaSeduteInCascata(),\nnotificaAnnullamento()

    Prescritto --> In_corso : avviaTrattamento [ruolo == Medico || ruolo == Admin] /\nnotificaAvvioTrattamento()
    
    Prescritto --> Annullato : annullaPiano [ruolo == Medico || ruolo == Admin] /\neliminaSeduteInCascata(),\nnotificaAnnullamento()
    
    Prescritto --> Annullato : approvaRichiestaAnnullamento [richiestaPazientePresente &&\nruolo == Medico] /\neliminaSeduteInCascata()

    In_corso --> Sospeso : sospendiPiano [ruolo == Medico || ruolo == Admin] /\nsalvaMotivoSospensione(),\nnotificaPaziente()
    
    In_corso --> Completato : completaPiano [seduteEseguite >= sedutePianificate &&\ncriteriLsiSuperati &&\n(ruolo == Medico || ruolo == Admin)] /\nregistraCompletamento(),\nnotificaPaziente()
    
    In_corso --> Annullato : annullaPiano [ruolo == Medico || ruolo == Admin] /\neliminaSeduteInCascata(),\nnotificaAnnullamento()
    
    In_corso --> Annullato : approvaRichiestaAnnullamento [richiestaPazientePresente &&\nruolo == Medico] /\neliminaSeduteInCascata()

    Sospeso --> In_corso : riprendiTrattamento [ruolo == Medico || ruolo == Admin] /\nnotificaRipresa()
    
    Sospeso --> Annullato : annullaPiano [ruolo == Medico || ruolo == Admin] /\neliminaSeduteInCascata(),\nnotificaAnnullamento()
    
    Sospeso --> Annullato : approvaRichiestaAnnullamento [richiestaPazientePresente &&\nruolo == Medico] /\neliminaSeduteInCascata()

    Completato --> Idoneita_rilasciata : rilascioIdoneita [criteriLsiSuperati &&\n(ruolo == Medico || ruolo == Admin)] /\ngeneraCertificatoIdoneita(),\nnotificaClearance()

    Idoneita_rilasciata --> [*]
    
    Annullato --> [*]

    state "In corso" as In_corso
    state "Idoneità rilasciata" as Idoneita_rilasciata
```

---

### 2.3 Sequence Diagram

Il Sequence Diagram rappresenta lo scenario critico di prenotazione di una seduta da 45 minuti (`UC-07` + `UC-08` + `UC-09`), evidenziando il coordinamento tra interfaccia grafica (`AgendaView`), logica applicativa (`BookingService`), stato del piano (`RehabPlanState`), persistenza (`MedicalHubRepository`), entità seduta (`Session`) e notifiche (`PatientReminderNotifier`).

Il flusso adotta i principali costrutti UML di interazione (barre di attivazione, chiamate interne, creazione oggetto `«create»` e guardie) articolati nei seguenti frammenti combinati:
* **`break`:** interrompe immediatamente l'operazione segnalando un errore se l'utente non è autorizzato oppure se il piano non è nello stato attivo richiesto.
* **`alt` / `else`:** distingue il percorso positivo di fascia oraria libera (creazione della seduta, salvataggio e invio notifica al paziente) dal caso di conflitto su fisioterapista, risorsa o paziente.
* **`opt`:** gestisce la scalatura automatica di una seduta dall'eventuale pacchetto attivo del paziente con scadenza più vicina.
* **`loop`:** esegue, in caso di conflitto, la ricerca iterativa di fino a 3 fasce feriali alternative (08:00–20:00) nei 14 giorni successivi.

```mermaid
sequenceDiagram
    autonumber
    actor Attore as "Attore (Fisioterapista / Segreteria)"
    participant UI as "AgendaView"
    participant BS as "BookingService"
    participant State as "RehabPlanState"
    participant Repo as "MedicalHubRepository"
    participant Ses as "Session"
    participant Notif as "PatientReminderNotifier"

    Attore->>+UI: Compila modulo prenotazione e conferma (45 min)
    UI->>+BS: Invia richiesta di prenotazione seduta

    BS->>+Repo: Recupera i dati del piano riabilitativo
    Repo-->>-BS: Restituisce il piano

    BS->>+State: Verifica se lo stato del piano consente prenotazioni
    State-->>-BS: Esito verifica stato

    break [Utente non autorizzato oppure piano non in corso]
        BS-->>UI: Segnala operazione non consentita
        UI-->>Attore: Mostra messaggio di errore
    end

    BS->>+BS: Avvia verifica disponibilità congiunta
    BS->>+Repo: Richiede risorsa e lista delle sedute esistenti
    Repo-->>-BS: Restituisce risorsa e sedute attive
    Note over BS: Controlla fascia 08:00-20:00, capienza risorsa e sovrapposizioni 45 min
    BS-->>-BS: Esito disponibilità congiunta

    alt [Slot disponibile]
        BS->>Ses: <<create>> Crea nuova seduta prenotata (45 min)
        BS->>+Repo: Cerca i pacchetti sedute del paziente
        Repo-->>-BS: Elenco pacchetti trovati

        opt [Esiste un pacchetto attivo]
            BS->>BS: Scala una seduta dal pacchetto e la associa alla seduta
            BS->>Repo: Aggiorna il pacchetto nell'archivio
        end

        BS->>+Repo: Salva la nuova seduta
        Repo-->>-BS: Conferma salvataggio

        BS->>+Notif: Invia notifica di conferma al paziente
        Notif->>Repo: Registra la notifica in bacheca interna
        Notif-->>-BS: Conferma invio notifica

        BS-->>UI: Restituisce la seduta prenotata
        UI-->>Attore: Aggiorna agenda e mostra conferma

    else [Conflitto su fisioterapista, risorsa o paziente]
        BS-->>-UI: Segnala conflitto di prenotazione
        UI->>+BS: Richiede fino a 3 fasce alternative

        loop [Entro i 14 giorni successivi e meno di 3 alternative]
            BS->>BS: Verifica disponibilità slot (solo feriali 08:00-20:00)
        end

        BS-->>-UI: Restituisce le fasce feriali disponibili
        UI-->>Attore: Mostra avviso con le alternative proposte
    end
```

---
### 2.4 Package Diagram

Il **Package Diagram** mostra l'organizzazione dei package nei tre moduli Maven (`MED_gui`, `MED_database`, `MED_core`) e le relative dipendenze (`«import»` tra moduli diversi, `«use»` tra package interni allo stesso modulo).

Come verificato tramite analisi statica con **StanIDE**, l'architettura **non presenta dipendenze cicliche** né tra i tre moduli Maven (`MED_gui` → `MED_database` → `MED_core`) né all'interno di `MED_core` e `MED_database` (`0` cicli), mantenendo il nucleo applicativo completamente disaccoppiato dalla persistenza e dalla presentazione. L'unica dipendenza bidirezionale presente è interna a `MED_gui` tra `com.medicalhub.gui` e `com.medicalhub.gui.view` (legata al bootstrap delle rotte e all'accesso a `ServiceLocator`), segnalata come candidato di refactoring nel Documento 6.

```mermaid
flowchart TB
    subgraph MED_gui
        GUI["com.medicalhub.gui"]
        GUI_VIEW["com.medicalhub.gui.view"]
    end

    subgraph MED_database
        DB_DAO["com.medicalhub.database.dao"]
        DB_CONN["com.medicalhub.database.connection"]
    end

    subgraph MED_core
        CORE_SRV["com.medicalhub.core.service"]
        CORE_REPO["com.medicalhub.core.repository"]
        CORE_STATE["com.medicalhub.core.state"]
        CORE_OBS["com.medicalhub.core.observer"]
        CORE_EXC["com.medicalhub.core.exception"]
        CORE_ID["com.medicalhub.core.identity"]
        CORE_CL["com.medicalhub.core.clinical"]
        CORE_OP["com.medicalhub.core.operations"]
    end

    %% Dipendenze interne MED_gui («use»)
    GUI -. "«use»" .-> GUI_VIEW
    GUI_VIEW -. "«use»" .-> GUI

    %% Dipendenze MED_gui -> MED_database e MED_core («import»)
    GUI -. "«import»" .-> DB_DAO
    GUI -. "«import»" .-> DB_CONN
    GUI -. "«import»" .-> CORE_SRV
    GUI -. "«import»" .-> CORE_REPO
    GUI -. "«import»" .-> CORE_OBS
    GUI -. "«import»" .-> CORE_CL
    GUI -. "«import»" .-> CORE_ID
    GUI_VIEW -. "«import»" .-> CORE_SRV
    GUI_VIEW -. "«import»" .-> CORE_REPO
    GUI_VIEW -. "«import»" .-> CORE_EXC
    GUI_VIEW -. "«import»" .-> CORE_ID
    GUI_VIEW -. "«import»" .-> CORE_CL
    GUI_VIEW -. "«import»" .-> CORE_OP

    %% Dipendenze interne MED_database («use») e verso MED_core («import»)
    DB_DAO -. "«use»" .-> DB_CONN
    DB_DAO -. "«import»" .-> CORE_REPO
    DB_DAO -. "«import»" .-> CORE_ID
    DB_DAO -. "«import»" .-> CORE_CL
    DB_DAO -. "«import»" .-> CORE_OP
    DB_CONN -. "«import»" .-> CORE_REPO
    DB_CONN -. "«import»" .-> CORE_SRV
    DB_CONN -. "«import»" .-> CORE_ID
    DB_CONN -. "«import»" .-> CORE_CL
    DB_CONN -. "«import»" .-> CORE_OP

    %% Dipendenze interne MED_core («use» — tutte le frecce viste in StanIDE!)
    CORE_SRV -. "«use»" .-> CORE_REPO
    CORE_SRV -. "«use»" .-> CORE_STATE
    CORE_SRV -. "«use»" .-> CORE_OBS
    CORE_SRV -. "«use»" .-> CORE_EXC
    CORE_SRV -. "«use»" .-> CORE_ID
    CORE_SRV -. "«use»" .-> CORE_CL
    CORE_SRV -. "«use»" .-> CORE_OP
    CORE_REPO -. "«use»" .-> CORE_ID
    CORE_REPO -. "«use»" .-> CORE_CL
    CORE_REPO -. "«use»" .-> CORE_OP
    CORE_STATE -. "«use»" .-> CORE_CL
    CORE_STATE -. "«use»" .-> CORE_EXC
```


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
