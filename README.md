<div align="center">

# 🏥 MedicalHub

**Piattaforma per la Gestione di Percorsi Riabilitativi, Fisioterapia e Medicina dello Sport**

![Java](https://img.shields.io/badge/Java-17%2B-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Maven](https://img.shields.io/badge/Maven-Multi--Module-C71A36?style=for-the-badge&logo=apachemaven&logoColor=white)
![Vaadin](https://img.shields.io/badge/Vaadin%20Flow-Pure%20Java-00B4F0?style=for-the-badge&logo=vaadin&logoColor=white)
![Jetty](https://img.shields.io/badge/Embedded%20Jetty-12%20(EE10)-FC390E?style=for-the-badge)
![SQLite](https://img.shields.io/badge/SQLite-Embedded-003B57?style=for-the-badge&logo=sqlite&logoColor=white)
![JUnit5](https://img.shields.io/badge/JUnit-5-25A162?style=for-the-badge&logo=junit5&logoColor=white)

Progetto per il corso di **Ingegneria del Software** — **Anno Accademico 2026/2027**  
**Docenti:** Prof. Angelo Gargantini · Dott.ssa Silvia Bonfanti  
**Università degli Studi di Bergamo**

</div>

---

## 📑 Indice

* [Panoramica del Progetto](#-panoramica-del-progetto)
* [Funzionalità Principali](#-funzionalità-principali)
* [Architettura e Design Pattern](#-architettura-e-design-pattern)
* [Struttura del Repository](#-struttura-del-repository)
* [Indice della Documentazione](#-indice-della-documentazione)
* [Tecnologie e Strumenti Utilizzati](#-tecnologie-e-strumenti-utilizzati)
* [Guida alla Compilazione ed Esecuzione](#-guida-alla-compilazione-ed-esecuzione)
* [Credenziali Demo](#-credenziali-demo)
* [Il Team di Sviluppo](#-il-team-di-sviluppo)

---

## 🎯 Panoramica del Progetto

**MedicalHub** è un'applicazione web locale sviluppata in **Java** per digitalizzare l'intero ciclo di vita del percorso riabilitativo all'interno di centri di fisioterapia e medicina dello sport: dalla visita specialistica iniziale e prescrizione del piano a fasi, alla prenotazione delle sedute con verifica dei conflitti sulle risorse ad alta richiesta (Tecar, Laser, Vasca, Palestra), fino al monitoraggio oggettivo dei progressi clinici (**ROM**, dolore **NRS**, indice di simmetria **LSI**) e al rilascio del **certificato di idoneità sportiva in PDF**.

Il sistema è interamente **stand-alone e portabile**: non richiede server web o DBMS esterni da installare e utilizza esclusivamente percorsi relativi.

---

## ✨ Funzionalità Principali

* **Gestione Multi-Ruolo (`Player-Role`):** supporto per **Paziente**, **Medico**, **Fisioterapista**, **Segreteria** e **Amministratore**, con possibilità di associare più ruoli alla stessa persona fisica e interfacce/menu filtrati dinamicamente.
* **Ciclo di Vita del Piano Riabilitativo (`State`):** gestione rigorosa delle transizioni `Draft` → `Prescribed` → `InProgress` ↔ `Suspended` → `Completed` → `Cleared`, con blocco di piani concorrenti sulla stessa articolazione e lato, calcolo **LSI** e verifica oggettiva dei criteri di uscita.
* **Agenda e Blocco Conflitti (Slot da 45 min):** controllo congiunto su fisioterapista, paziente e capacità della risorsa nella fascia `08:00–20:00`, con proposta automatica fino a **3 slot alternativi nei giorni feriali** entro i 14 giorni successivi.
* **Pacchetti Sedute ed Esercizi Domiciliari:** emissione/rinnovo pacchetti con scalatura automatica alla prenotazione; assegnazione di schede esercizi domiciliari (difficoltà 1–3).
* **Monitoraggio Clinico, Alert e Notifiche (`Observer`):** generazione automatica di alert al medico curante per dolore NRS ≥ soglia, calo del ROM, complicanze o piani fermi da oltre 14 giorni; questionari periodici NRS e bacheca notifiche interna.
* **Esportazione PDF & SQLite Inspector:** generazione del certificato finale di idoneità sportiva in formato PDF (OpenPDF) e ispettore delle tabelle SQLite (`/database`) accessibile a Segreteria e Amministratore.

---

## 🏛 Architettura e Design Pattern

Il sistema è strutturato in **3 moduli Maven disaccoppiati** secondo un'architettura **Layered** con applicazione del **Dependency Inversion Principle (DIP)**:

```mermaid
flowchart LR
    GUI["MED_gui<br/>(Vaadin Flow + Embedded Jetty 12 + OpenPDF)"]
    CORE["MED_core<br/>(Dominio, Servizi, State, Observer, MedicalHubRepository)"]
    DB["MED_database<br/>(SQLite JDBC, DAO, SchemaInitializer)"]
    SQLITE[("medicalhub.db")]

    GUI --> CORE
    GUI -. "Composition Root (ServiceLocator)" .-> DB
    DB --> CORE
    DB --> SQLITE
```

* **Design Pattern applicati:**
  * **Player-Role:** `Persona` + `UserRole` (`PatientRole`, `DoctorRole`, `PhysioRole`, `SecretaryRole`, `AdminRole`)
  * **State:** `RehabPlanState` (`DraftState`, `PrescribedState`, `InProgressState`, `SuspendedState`, `CompletedState`, `ClearedState`)
  * **Observer:** `DoctorAlertNotifier`, `PatientReminderNotifier`, `ClinicalEventListener`
  * **Singleton:** `DatabaseConnection`
  * **Repository / DAO + Composition Root:** `MedicalHubRepository` / `SqliteMedicalHubRepository` + `ServiceLocator`

---

## 📂 Struttura del Repository

La struttura del repository mantiene una separazione netta tra documentazione e codice sorgente:

* **`README.md`**: Presentazione del progetto, guida all'avvio e indice generale
* **`.gitignore`**: Esclusione dei file binari/generati (`target/`, `*.class`, `*.db`) preservando i metadati Eclipse (`.project`, `.classpath`)
* **`documenti/`**: Documentazione tecnica e modelli UML
  * `01_Project_Plan.md`
  * `02_Project_Management.md`
  * `03_requirements.md`
  * `04_Design_Architecture.md`
  * `05_Testing.md`
  * `06_Maintenance.md`
  * `models/`: File di progetto StarUML (`.mdj`)
  * `images/`: Esportazioni grafiche dei diagrammi UML
* **`codice/`**: Progetti Eclipse / Maven multi-modulo
  * `MED_core/`: Modulo core puro Java (modello di dominio, servizi applicativi, design pattern e interfacce repository)
  * `MED_database/`: Modulo di persistenza JDBC su SQLite embedded (connessione Singleton, schema, seed iniziale e DAO)
  * `MED_gui/`: Modulo web frontend in Vaadin Flow (viste UI, Jetty 12 embedded, `ServiceLocator` ed esportazione PDF)

---

## 📚 Indice della Documentazione

La relazione tecnica è suddivisa nei **6 documenti** ufficiali previsti dalle linee guida del corso, consultabili nella cartella `documenti/`:

* [**Documento 1: Project Plan**](./documenti/01_Project_Plan.md)  
  *Contenuto:* Software Engineering Management (i 14 punti del modello di gestione, pianificazione temporale, analisi dei rischi, staffing, WBS).

* [**Documento 2: Gestione del Progetto**](./documenti/02_Project_Management.md)  
  *Contenuto:* Software Life Cycle (Scrum & approccio MDA), Configuration Management (Git workflow, branch, Pull Request, Kanban), People Management e Team Organization.

* [**Documento 3: Requisiti del Sistema**](./documenti/03_requirements.md)  
  *Contenuto:* Requirements Engineering (standard IEEE 830, elicitazione, casi d'uso, requisiti funzionali e non funzionali) e Software Quality.

* [**Documento 4: Architettura e Design**](./documenti/04_Design_Architecture.md)  
  *Contenuto:* Modellazione UML completa (StarUML + Javazzar), viste architetturali, Package/Component Diagram, Design Pattern applicati (*Player-Role, State, Observer, Singleton, Repository/DAO*) e metriche (McCabe, accoppiamento).

* [**Documento 5: Testing e Validazione**](./documenti/05_Testing.md)  
  *Contenuto:* Strategia di collaudo, casi di test di unità e integrazione con JUnit 5, misure e report di code coverage.

* [**Documento 6: Manutenzione e Qualità del Codice**](./documenti/06_Maintenance.md)  
  *Contenuto:* Analisi statica del codice (UCDetector, SonarLint/PMD, JDepend), attività di refactoring e gestione del debito tecnico.

---

## 🛠 Tecnologie e Strumenti Utilizzati

* **Linguaggio di Programmazione:** Java 17 (LTS)
* **Build Automation e Dipendenze:** Apache Maven (progetto multi-modulo)
* **Interfaccia Web:** Vaadin Flow (puro Java, senza Spring Boot)
* **Web Server & Servlet Container:** Eclipse Jetty 12 Embedded (Jakarta EE 10)
* **Database Embedded:** SQLite tramite driver JDBC (`sqlite-jdbc`)
* **Generazione Documenti PDF:** OpenPDF (`com.lowagie.text`)
* **Unit & Integration Testing:** JUnit 5 (Jupiter)
* **IDE & Analisi Statica:** Eclipse IDE, UCDetector, SonarLint / PMD / JDepend
* **Modellazione UML & MDA:** StarUML v5 con generatore Javazzar
* **Version Control & Collaboration:** Git, GitHub (Feature-Branch Workflow, Issues, Pull Requests, Project Board Kanban)

---

## 🚀 Guida alla Compilazione ed Esecuzione

### Prerequisiti
* **Java Development Kit (JDK):** Versione 17 o superiore
* **Apache Maven:** Versione 3.8+ (oppure M2E integrato in Eclipse)
* **Eclipse IDE:** Con supporto Maven (opzionale per l'esecuzione da CLI)

### 1. Compilazione e Suite di Test (Maven)
Posizionarsi nella cartella contenente il progetto Maven (es. `codice/`) ed eseguire:

```bash
mvn clean test
```

*(In Eclipse: selezionare i progetti → tasto destro → **Run As → Maven test**).*

### 2. Avvio dell'Applicazione Web
1. **Da Eclipse IDE:** aprire `MedicalHubApp.java` (in `MED_gui`, package `com.medicalhub.gui`) → tasto destro → **Run As → Java Application**.
2. **Dal Browser:** aprire **[http://localhost:8080](http://localhost:8080)**.

> Al primo avvio il sistema crea automaticamente lo schema SQLite locale (con percorso relativo) e popola i dati dimostrativi se il database è vuoto.

---

## 🔑 Credenziali Demo

Tutti gli account precaricati utilizzano come password predefinita **`MedicalHub2026!`**:

| Ruolo | Username | Password |
| :--- | :--- | :--- |
| **Amministratore** | `admin` | `MedicalHub2026!` |
| **Medico** | `dr.rossi` | `MedicalHub2026!` |
| **Fisioterapista** | `fisio.bianchi` | `MedicalHub2026!` |
| **Segreteria** | `segreteria` | `MedicalHub2026!` |
| **Paziente** | `luca.verdi` | `MedicalHub2026!` |
| **Paziente** | `sara.conti` | `MedicalHub2026!` |

> Per registrare autonomamente un nuovo **Paziente** o un nuovo **Amministratore** dalla pagina `/register`, il codice speciale Admin è **`ADMIN-2026`**.

---

## 👥 Il Team di Sviluppo

| Ruolo | Nome e Cognome | Matricola | Account GitHub |
| :--- | :--- | :---: | :--- |
| **Project Coordinator & Core Developer** | Franchini Mattia | `1099581` | [@Franchini-Mattia](https://github.com/Franchini-Mattia) |
| **Business Logic Developer & Requirements Analyst** | Mazzoleni Lino | `1098962` | [@LinoMazzo](https://github.com/LinoMazzo) |
| **Configuration Manager & UI Developer** | Ghislanzoni Fabio | `1099423` | [@FabioGhislanzoni05](https://github.com/FabioGhislanzoni05) |
| **Requirements Engineer & Database Specialist** | Ivasco Riccardo | `1101140` | [@riccardoivasco](https://github.com/riccardoivasco) |
