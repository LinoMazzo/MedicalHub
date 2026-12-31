# DOCUMENTO 6: MAINTENANCE

**Progetto:** MedicalHub  
**Corso:** Ingegneria del Software — A.A. 2026/27, Università degli Studi di Bergamo  
**Docenti:** Prof. Angelo Gargantini, Dott.ssa Silvia Bonfanti  
**Team:** Franchini Mattia (1099581), Ghislanzoni Fabio (1099423), Mazzoleni Lino (1098962), Ivasco Riccardo (1101140)  

### Storico delle Versioni
| Versione | Data | Autori | Descrizione delle modifiche |
| :--- | :--- | :--- | :--- |
| **1.0.0** | 31/12/2026 | Franchini Mattia | Inizializzazione Documento 6, analisi statica StanIDE e refactoring REF-01 (eliminazione ciclo in `MED_gui`) |
| **1.0.1** | 31/12/2026 | Franchini Mattia | Risoluzione metriche PlanService |

---

## 6.1 Introduzione e Attività di Manutenzione

Questo documento raccoglie le attività di **manutenzione software**, **analisi statica (reverse engineering strutturale)** e **refactoring** eseguite su **MedicalHub** al fine di migliorare la qualità interna del codice, rispettare i requisiti non funzionali (`REQ-NF-03`, `REQ-NF-08`, `REQ-NF-10`) e ridurre il debito tecnico prima del rilascio finale.

Le attività svolte ricadono nelle categorie classiche della manutenzione:
* **Manutenzione Perfettiva (Refactoring):** riduzione dell'accoppiamento e rimozione di dipendenze cicliche tra package, riduzione della complessità ciclomatica e miglioramento dell'*information hiding*.
* **Manutenzione Correttiva:** risoluzione di anomalie emerse durante l'integrazione dei moduli e l'esecuzione dei test.
* **Manutenzione Adattativa:** adeguamento della configurazione build multi-modulo Maven/Eclipse e della portabilità locale del database SQLite.

---

## 6.2 Analisi Statica e Reverse Engineering (StanIDE & UCDetector)

Per verificare oggettivamente la qualità strutturale del codice compilato (`.class`), il team ha utilizzato uno strumento di analisi statica integrato in Eclipse IDE:
* **StanIDE (`Structure Analysis`):** utilizzato per estrarre tramite *reverse engineering* il grafo reale delle dipendenze (`Composition`), verificare i pesi di accoppiamento tra moduli e package e individuare eventuali cicli (`Tangled`).

Dall'analisi combinata sui tre moduli (`MED_core`, `MED_database`, `MED_gui`) è emerso che:
* `MED_core` e `MED_database` presentano **0 cicli** tra package (`DAG` aciclico completo).
* Tra i tre moduli Maven (`MED_gui` → `MED_database` → `MED_core`) **non esistono cicli**.
* È stato invece rilevato **un unico ciclo interno al modulo `MED_gui`**, risolto con l'intervento di refactoring descritto di seguito.

---

## 6.3 Attività di Refactoring Documentate

### REF-01 — Eliminazione del ciclo tra package in `MED_gui` (Move Class / Repackaging)

* **Categoria:** Manutenzione Perfettiva — *Architettura & Modularità* (`REQ-NF-03`)
* **Strumento di rilevazione:** **StanIDE** (vista `Composition`)

#### Problema rilevato (Prima del Refactoring)
Analizzando con StanIDE le dipendenze del modulo `MED_gui`, lo strumento ha segnalato una **dipendenza ciclica** (evidenziata dalla freccia rossa con peso `18` / `54` nel grafo `Composition`) tra i due package:
* `com.medicalhub.gui`
* `com.medicalhub.gui.view`

**Causa:** nel package `com.medicalhub.gui` coesistevano due responsabilità distinte:
1. **`MedicalHubApp`**, classe di bootstrap/avvio di Jetty 12 che importa e registra tutte le rotte delle viste contenute in `com.medicalhub.gui.view` (generando la dipendenza `com.medicalhub.gui` → `com.medicalhub.gui.view`, peso `18`).
2. **`ServiceLocator`**, *Composition Root* e gestore della sessione applicativa (`VaadinSession`), importato da tutte le viste di `com.medicalhub.gui.view` per accedere ai servizi e all'utente autenticato (generando la dipendenza inversa `com.medicalhub.gui.view` → `com.medicalhub.gui`, peso `54`).

> **Screenshot StanIDE — Prima del Refactoring:**  
> ![StanIDE MED_gui Prima del Refactoring](./images/maintenance/GuiCycle.png)

#### Intervento di Refactoring Applicato
È stato applicato il refactoring di **Move Class / Repackaging**, separando le responsabilità di gestione sessione/servizi dal punto di avvio del server:
* **`ServiceLocator`** è stato spostato nel nuovo package dedicato **`com.medicalhub.gui.session`** (mantenendo **`MedicalHubApp`** in `com.medicalhub.gui` per il bootstrap di Jetty e il routing).
* Tutti gli `import` nelle viste (`com.medicalhub.gui.view`) e nei test (`ServiceLocatorAndPdfTest`) sono stati aggiornati a `com.medicalhub.gui.session.ServiceLocator`.

#### Risultato ottenuto (Dopo il Refactoring)
La struttura delle dipendenze interne a `MED_gui` è diventata un **grafo orientato aciclico (DAG)**:
* `com.medicalhub.gui` (`MedicalHubApp`) → `com.medicalhub.gui.view` + `com.medicalhub.gui.session`
* `com.medicalhub.gui.view` → `com.medicalhub.gui.session`
* `com.medicalhub.gui.session` (`ServiceLocator`) → dipende esclusivamente da `MED_core` e `MED_database` (nessuna dipendenza verso `gui` o `gui.view`).

Rieseguendo l'analisi con **StanIDE**, tutte le frecce rosse di ciclo sono scomparse, portando a **0 il numero di cicli** sull'intero workspace (`MED_core`, `MED_database`, `MED_gui`).

> **Screenshot StanIDE — Dopo il Refactoring:**  
> ![StanIDE MED_gui Dopo il Refactoring](images/maintenance/GuiCycleResolved.png)

### REF-02 — Scomposizione di `PlanService` e riduzione della complessità ciclomatica (`Extract Class` & `Extract Method`)

* **Categoria:** Manutenzione Perfettiva — *Complessità, Coesione & Manutenibilità* (`REQ-NF-08`)
* **Strumento di rilevazione:** **StanIDE** (vista `Violations`)

#### Problema rilevato (Prima del Refactoring)
Durante l'analisi statica con **StanIDE** sul modulo `MED_core`, la classe `PlanService` risultava l'unico artefatto del progetto a generare violazioni critiche e di attenzione nella vista `Violations`:

| Artefatto | Metrica | Valore (Prima) | Stato StanIDE |
| :--- | :--- | :---: | :---: |
| `PlanService` | **ELOC** (*Estimated Lines of Code*) | `475` | ❌ Critico (rosso) |
| `PlanService` | **Fat** (*complessità strutturale interna*) | `73` | ⚠️ Warning (giallo) |
| `PlanService` | **WMC** (*Weighted Methods per Class*) | `113` | ⚠️ Warning (giallo) |
| `PlanService` | **RFC** (*Response For a Class*) | `119` | ⚠️ Warning (giallo) |
| `PlanService.decideRequest(...)` | **CC** (*Complessità Ciclomatica di McCabe*) | `15` | ⚠️ Warning (giallo, > 10 `REQ-NF-08`) |

**Causa:** `PlanService` accentrava due responsabilità differenti — la gestione del ciclo di vita del piano riabilitativo (fasi, criteri di uscita, LSI, certificato) e il monitoraggio clinico/operativo (questionari NRS, richieste tra ruoli, gestione alert e scheduler promemoria) — violando parzialmente il *Single Responsibility Principle* (SRP). Inoltre il metodo `decideRequest(...)` concentrava validazione dei permessi per ruolo ed esecuzione degli effetti approvati in un unico blocco decisionale con $V(G) = 15$.

> **Screenshot StanIDE — Prima del Refactoring:**  
>
> ![StanIDE PlanService Violations Prima](./images/maintenance/PlanServiceViolationsPrima.png)

#### Interventi di Refactoring Applicati

1. **Extract Class (`PlanService` → `PlanService` + `ClinicalMonitoringService`):**
   * Creata la nuova classe di servizio **`ClinicalMonitoringService`** nel package `com.medicalhub.core.service`, mantenendo una dipendenza unidirezionale verso `PlanService` (per l'eventuale sospensione piano da alert, senza introdurre cicli).
   * Spostati in `ClinicalMonitoringService` gli 8 metodi dedicati al monitoraggio e alle comunicazioni cliniche: `submitQuestionnaire`, `createRequest`, `decideRequest`, `resolveAlert`, `triggerReminders`, `listQuestionnairesForActor`, `listRequestsForActor`, `listAlertsForActor`.
   * Aggiornati `ServiceLocator` (`com.medicalhub.gui.session`), le viste coinvolte di `MED_gui` (`DashboardView`, `PlansView`, `AgendaView`, `ExercisesView`, `OperationsView`) e i test JUnit.

2. **Extract Method (`decideRequest` e `triggerReminders`):**
   * Scomposto `decideRequest(...)` estraendo i metodi ausiliari privati `validateDecisionPermissions(...)` e `applyApprovedRequestEffect(...)` (sfruttando `hasRole(...)` per coerenza con il multi-ruolo *Player-Role*).
   * Scomposto `triggerReminders(...)` estraendo `notifyUpcomingSessions(...)` e `isPlanStalled(...)`.

#### Risultato ottenuto (Dopo il Refactoring)
* La complessità ciclomatica di McCabe (`CC`) risulta ampiamente sotto la soglia `REQ-NF-08` ($\le 10$) su tutti i metodi estratti:
  * `ClinicalMonitoringService.decideRequest(...)`: **$V(G) = 4$** (da `15` a `4`)
  * `validateDecisionPermissions(...)`: **$V(G) = 7$**
  * `applyApprovedRequestEffect(...)`: **$V(G) = 4$**
* Le metriche di dimensione, complessità e coesione su `PlanService` risultano drasticamente ridotte (**ELOC -41%**, **Fat -23%**, **WMC -50%**, **RFC -34%**) e la nuova classe `ClinicalMonitoringService` presenta valori equilibrati, con **coesione massima (`LCOM = 0`)** su entrambi i servizi:

| Artefatto | ELOC (Dopo) | Fat (Dopo) | WMC (Dopo) | RFC (Dopo) | LCOM | Max CC | Stato StanIDE |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| `PlanService` *(prima: 475 / 73 / 113 / 119)* | `281` | `56` | `56` | `78` | `0` | `≤ 10` | ✅ Sotto soglia |
| `ClinicalMonitoringService` *(nuova classe)* | `228` | `30` | `65` | `66` | `0` | `7` | ✅ Sotto soglia |

> **Screenshot StanIDE — Dopo il Refactoring:**  
>
> ![StanIDE PlanService Violations Dopo](./images/maintenance/PlanServiceViolationsDopo.png)
---

## 6.4 Ulteriori Interventi di Manutenzione *(Sezione in aggiornamento)*

*(Sezione predisposta per documentare i successivi interventi di refactoring e bugfix svolti prima del freeze finale)*:
* **REF-02:** Riduzione della complessità ciclomatica di McCabe su `PlanService.decideRequest(...)` (`Extract Method` per rispettare la soglia `REQ-NF-08` ≤ 10).
* **REF-03:** Pulizia codice e *Information Hiding* guidata da UCDetector (completamento stub `InMemoryTestRepo.findAllPersons()`, rimozione variabili inutilizzate nei test).
* **REF-04:** Portabilità del percorso relativo SQLite in `DatabaseConnection` verso `MED_database/medicalhub.db`.