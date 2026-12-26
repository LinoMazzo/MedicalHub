package com.medicalhub.database.dao;

import com.medicalhub.core.model.clinical.HomeExercise;
import com.medicalhub.core.model.clinical.Questionnaire;
import com.medicalhub.core.model.operations.SessionPackage;
import com.medicalhub.core.repository.MedicalHubRepository;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * DAO JDBC per esercizi domiciliari, pacchetti sedute, questionari NRS
 * e ispezione diagnostica delle tabelle SQLite (compresa la tabella person_roles del Player-Role).
 */
public class OperationsDao {
    private static final Set<String> ALLOWED_TABLES = Set.of(
            "persons", "person_roles", "resources", "plans", "phases", "exit_criteria", "sessions",
            "home_exercises", "session_packages", "questionnaires",
            "clinical_requests", "alerts", "certificates", "notifications");

    public void saveExercise(Connection conn, HomeExercise ex) throws SQLException {
        String sql = """
            INSERT INTO home_exercises (id, patient_id, physio_id, plan_id, title, description, image_url, difficulty, created_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET title=excluded.title, description=excluded.description,
                image_url=excluded.image_url, difficulty=excluded.difficulty;
            """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, ex.getId());
            ps.setString(2, ex.getPatientId());
            ps.setString(3, ex.getPhysioId());
            ps.setString(4, ex.getPlanId());
            ps.setString(5, ex.getTitle());
            ps.setString(6, ex.getDescription());
            ps.setString(7, ex.getImageUrl());
            ps.setInt(8, ex.getDifficulty());
            ps.setString(9, ex.getCreatedAt().toString());
            ps.executeUpdate();
        }
    }
}
