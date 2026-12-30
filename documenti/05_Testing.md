# DOCUMENTO 5: TESTING

**Progetto:** MedicalHub  
**Corso:** Ingegneria del Software — A.A. 2026/27, Università degli Studi di Bergamo  
**Docenti:** Prof. Angelo Gargantini, Dott.ssa Silvia Bonfanti  
**Team:** Franchini Mattia (1099581), Ghislanzoni Fabio (1099423), Mazzoleni Lino (1098962), Ivasco Riccardo (1101140)  

### Storico delle Versioni
| Versione | Data | Autori | Descrizione delle modifiche |
| :--- | :--- | :--- | :--- |
| **1.0.0** | 25/12/2026 | Franchini Mattia | Prima stesura base: alcuni test di unità JUnit 5 sul modulo `MED_core` |

---

## 5.1 Strategia di Test (`MED_core`)

Per verificare la logica di business e i design pattern del modulo `MED_core`, sono stati scritti test di unità con **JUnit 5** nella cartella `MED_core/src/test/java`.

* **Isolamento dal Database:** i test utilizzano la classe di supporto **`InMemoryTestRepo`**, che implementa l'interfaccia `MedicalHubRepository` salvando i dati in `Map` e `List` in memoria. In questo modo i servizi (`AuthService`, `PlanService`, `BookingService`) vengono testati velocemente e senza toccare SQLite.
* **Esecuzione:** i test possono essere lanciati da Eclipse (`Tasto destro su MED_core → Run As → JUnit Test`) oppure da Maven (`mvn test`).

---

## 5.2 Casi di Test Implementati su `MED_core`

| ID | Classe di Test | Cosa verifica | Esito |
| :--- | :--- | :--- | :---: |
| **TC-01** | `AuthPlayerRoleTest` | Autenticazione, permessi per ruolo, creazione staff esclusiva Admin e multi-ruolo Player-Role | ✅ |
| **TC-02** | `RehabPlanStateTest` | Ciclo di vita completo del piano, LSI, alert NRS, promemoria, certificato ed eliminazione in cascata | ✅ |
| **TC-03** | `RehabPlanStateTest` | Blocco prescrizione di un secondo piano aperto sulla stessa articolazione e lato | ✅ |
| **TC-04** | `BookingAndPackagesTest` | Prenotazioni 45 min, pacchetti sedute, alternative feriali, riprogrammazione ed esercizi domiciliari | ✅ |

---

### TC-01 — `AuthPlayerRoleTest`
* **Metodo:** `playerRoleDynamicAssignmentAndAdminExclusiveStaffCreationWork()`
* **Descrizione:** verifica la registrazione dell'Admin con il codice `ADMIN-2026`, la creazione degli account staff (`DOCTOR`, `PHYSIO`, `SECRETARY`), la registrazione autonoma di un `PATIENT` e i controlli sui permessi (`canCreateStaff`, `canManagePackages`, `canViewCertificate`, `canAccessDatabase`).
* **Casi limite / negativi:** verifica che una Segreteria che prova a creare un account staff riceva `IllegalStateException`, e testa l'assegnazione dinamica di un secondo ruolo (un Medico che diventa anche Paziente mantenendo i propri permessi clinici).

### TC-02 — `RehabPlanStateTest` (Ciclo di vita completo)
* **Metodo:** `fullLifecycleLsiCascadeDeleteNrsAlertAndStalledReminderWork()`
* **Descrizione:** segue un piano `Post-Op LCA` dall'inizio alla fine (`DRAFT` → `PRESCRIBED` → `IN_PROGRESS` → `COMPLETED` → `CLEARED`), verificando:
  * il calcolo dell'indice LSI (`calculateLsi(92.0, 100.0) == 92.0`);
  * la generazione automatica di un `ClinicalAlert` quando il paziente invia un questionario con dolore `8/10`;
  * l'invio della notifica `[PIANO_FERMO]` se il piano resta inattivo oltre 14 giorni;
  * il rilascio del `Certificate` (accessibile al Paziente ma bloccato al Fisioterapista);
  * l'eliminazione in cascata (`deletePlanCascade`) che rimuove sia il piano che le sedute collegate.
* **Caso negativo:** il Paziente non può inviare richieste di tipo `MODIFY_PLAN` (`IllegalStateException`).

### TC-03 — `RehabPlanStateTest` (Blocco duplicati)
* **Metodo:** `cannotPrescribeDuplicateJointAndSide()`
* **Descrizione:** verifica che non sia possibile prescrivere due piani aperti contemporaneamente sullo stesso paziente per la medesima articolazione e lato (`"Ginocchio"`, `"Destro"`), sollevando `InvalidPlanStateException`.

### TC-04 — `BookingAndPackagesTest`
* **Metodo:** `bookingPackagesPhysioSelfLockWeekdayAlternativesAndExercisesWork()`
* **Descrizione:** verifica le regole operative dell'agenda e dei pacchetti:
  * il Fisioterapista può prenotare solo per se stesso (`IllegalStateException` se indica un collega);
  * l'emissione di un `SessionPackage` da 5 sedute scala automaticamente a 4 alla prima prenotazione;
  * in caso di sovrapposizione nello slot da 45 minuti scatta `ResourceConflictException` e `proposeAlternativeSlots` propone solo slot nei giorni feriali (saltando sabato e domenica);
  * la Segreteria non può riprogrammare nel passato (`IllegalArgumentException`), mentre l'Admin sì;
  * assegnazione e rimozione di un `HomeExercise`, e annullamento di una seduta (`CANCELLED`) tramite richiesta `DELETE_SESSION` approvata.

---

## 5.3 Code Coverage (`MED_core`)

La copertura dei test di `MED_core` è stata misurata con **EclEmma** in Eclipse (`Coverage As → JUnit Test`, obiettivo da Documento 3: `≥ 75%` su `service` e `model`).

| Scope (`MED_core`) | Coverage (%) | Note |
| :--- | :---: | :--- |
| `MED_core` (totale) | *-- %* | *Inserire valore reale da EclEmma* |
| `com.medicalhub.core.service` | *-- %* | *Inserire valore reale da EclEmma* |
| `com.medicalhub.core.model.*` | *-- %* | *Inserire valore reale da EclEmma* |