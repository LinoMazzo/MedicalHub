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

    public void deleteExercise(Connection conn, String id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM home_exercises WHERE id = ?")) {
            ps.setString(1, id);
            ps.executeUpdate();
        }
    }

    public Optional<HomeExercise> findExerciseById(Connection conn, String id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM home_exercises WHERE id = ?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapExercise(rs)) : Optional.empty();
            }
        }
    }

    public List<HomeExercise> findExercises(Connection conn, String patientId) throws SQLException {
        List<HomeExercise> list = new ArrayList<>();
        String sql = patientId == null
                ? "SELECT * FROM home_exercises ORDER BY created_at DESC"
                : "SELECT * FROM home_exercises WHERE patient_id = ? ORDER BY created_at DESC";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            if (patientId != null) ps.setString(1, patientId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(mapExercise(rs));
            }
        }
        return list;
    }

    public void savePackage(Connection conn, SessionPackage pkg) throws SQLException {
        String sql = """
            INSERT INTO session_packages (id, patient_id, name, total_sessions, remaining_sessions, expiry_date)
            VALUES (?, ?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET
                total_sessions=excluded.total_sessions,
                remaining_sessions=excluded.remaining_sessions,
                expiry_date=excluded.expiry_date;
            """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, pkg.getId());
            ps.setString(2, pkg.getPatientId());
            ps.setString(3, pkg.getName());
            ps.setInt(4, pkg.getTotalSessions());
            ps.setInt(5, pkg.getRemainingSessions());
            ps.setString(6, pkg.getExpiryDate().toString());
            ps.executeUpdate();
        }
    }

    public Optional<SessionPackage> findPackageById(Connection conn, String id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM session_packages WHERE id = ?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapPackage(rs)) : Optional.empty();
            }
        }
    }

    public List<SessionPackage> findPackages(Connection conn, String patientId) throws SQLException {
        List<SessionPackage> list = new ArrayList<>();
        String sql = patientId == null
                ? "SELECT * FROM session_packages ORDER BY expiry_date"
                : "SELECT * FROM session_packages WHERE patient_id = ? ORDER BY expiry_date";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            if (patientId != null) ps.setString(1, patientId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(mapPackage(rs));
            }
        }
        return list;
    }

    public void saveQuestionnaire(Connection conn, Questionnaire q) throws SQLException {
        String sql = """
            INSERT INTO questionnaires (id, plan_id, patient_id, pain_nrs, mobility_score, notes, submitted_at)
            VALUES (?, ?, ?, ?, ?, ?, ?);
            """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, q.getId());
            ps.setString(2, q.getPlanId());
            ps.setString(3, q.getPatientId());
            ps.setInt(4, q.getPainNrs());
            ps.setInt(5, q.getMobilityScore());
            ps.setString(6, q.getNotes());
            ps.setString(7, q.getSubmittedAt().toString());
            ps.executeUpdate();
        }
    }

    public List<Questionnaire> findQuestionnaires(Connection conn, String patientId) throws SQLException {
        List<Questionnaire> list = new ArrayList<>();
        String sql = patientId == null
                ? "SELECT * FROM questionnaires ORDER BY submitted_at DESC"
                : "SELECT * FROM questionnaires WHERE patient_id = ? ORDER BY submitted_at DESC";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            if (patientId != null) ps.setString(1, patientId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(mapQuestionnaire(rs));
            }
        }
        return list;
    }

    public List<String> listTableNames(Connection conn) throws SQLException {
        List<String> tables = new ArrayList<>();
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' ORDER BY name")) {
            while (rs.next()) {
                tables.add(rs.getString("name"));
            }
        }
        return tables;
    }

    public MedicalHubRepository.TableSnapshot inspectTable(Connection conn, String tableName) throws SQLException {
        if (!ALLOWED_TABLES.contains(tableName)) {
            throw new IllegalArgumentException("Tabella non consentita nell'inspector: " + tableName);
        }
        List<String> columns = new ArrayList<>();
        List<List<String>> rows = new ArrayList<>();
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM " + tableName + " LIMIT 200")) {
            ResultSetMetaData meta = rs.getMetaData();
            int count = meta.getColumnCount();
            for (int i = 1; i <= count; i++) {
                columns.add(meta.getColumnName(i));
            }
            while (rs.next()) {
                List<String> row = new ArrayList<>();
                for (int i = 1; i <= count; i++) {
                    String val = rs.getString(i);
                    row.add(val != null ? val : "NULL");
                }
                rows.add(row);
            }
        }
        return new MedicalHubRepository.TableSnapshot(tableName, columns, rows);
    }

    private HomeExercise mapExercise(ResultSet rs) throws SQLException {
        HomeExercise ex = new HomeExercise(
                rs.getString("id"), rs.getString("patient_id"), rs.getString("physio_id"),
                rs.getString("plan_id"), rs.getString("title"), rs.getString("description"),
                rs.getString("image_url"), rs.getInt("difficulty"));
        ex.setCreatedAt(LocalDateTime.parse(rs.getString("created_at")));
        return ex;
    }

    private SessionPackage mapPackage(ResultSet rs) throws SQLException {
        SessionPackage pkg = new SessionPackage(
                rs.getString("id"), rs.getString("patient_id"), rs.getString("name"),
                rs.getInt("total_sessions"), LocalDate.parse(rs.getString("expiry_date")));
        pkg.setRemainingSessions(rs.getInt("remaining_sessions"));
        return pkg;
    }

    private Questionnaire mapQuestionnaire(ResultSet rs) throws SQLException {
        Questionnaire q = new Questionnaire(
                rs.getString("id"), rs.getString("plan_id"), rs.getString("patient_id"),
                rs.getInt("pain_nrs"), rs.getInt("mobility_score"), rs.getString("notes"));
        q.setSubmittedAt(LocalDateTime.parse(rs.getString("submitted_at")));
        return q;
    }
}