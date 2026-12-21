package com.medicalhub.database.connection;

import com.medicalhub.core.model.clinical.ExitCriterion;
import com.medicalhub.core.model.clinical.HomeExercise;
import com.medicalhub.core.model.clinical.PlanStatus;
import com.medicalhub.core.model.clinical.RehabPhase;
import com.medicalhub.core.model.clinical.RehabPlan;
import com.medicalhub.core.model.identity.AdminRole;
import com.medicalhub.core.model.identity.DoctorRole;
import com.medicalhub.core.model.identity.PatientRole;
import com.medicalhub.core.model.identity.Persona;
import com.medicalhub.core.model.identity.PhysioRole;
import com.medicalhub.core.model.identity.SecretaryRole;
import com.medicalhub.core.model.operations.Resource;
import com.medicalhub.core.model.operations.SessionPackage;
import com.medicalhub.core.repository.MedicalHubRepository;
import com.medicalhub.core.service.AuthService;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;

public class SchemaInitializer {

}
