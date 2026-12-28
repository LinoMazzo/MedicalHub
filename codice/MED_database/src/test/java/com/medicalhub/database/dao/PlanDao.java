package com.medicalhub.database.dao;

import com.medicalhub.core.model.clinical.Certificate;
import com.medicalhub.core.model.clinical.ExitCriterion;
import com.medicalhub.core.model.clinical.PlanStatus;
import com.medicalhub.core.model.clinical.RehabPhase;
import com.medicalhub.core.model.clinical.RehabPlan;
import com.medicalhub.core.model.operations.ClinicalRequest;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * DAO JDBC per piani riabilitativi, fasi, criteri di uscita, certificati e richieste cliniche.
 */
public class PlanDao {

    public void savePlan(Connection conn, RehabPlan plan) throws SQLException {
        String sql = """
            INSERT INTO plans (id, patient_id, doctor_id, title, diagnosis, joint, side,
                baseline_rom, baseline_pain, baseline_strength, pain_alert_threshold, rom_drop_threshold,
                status, previous_active_status, current_phase_index, created_at, state_updated_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET
                title=excluded.title, diagnosis=excluded.diagnosis, status=excluded.status,
                previous_active_status=excluded.previous_active_status,
                current_phase_index=excluded.current_phase_index,
                state_updated_at=excluded.state_updated_at;
            """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, plan.getId());
            ps.setString(2, plan.getPatientId());
            ps.setString(3, plan.getDoctorId());
            ps.setString(4, plan.getTitle());
            ps.setString(5, plan.getDiagnosis());
            ps.setString(6, plan.getJoint());
            ps.setString(7, plan.getSide());
            ps.setDouble(8, plan.getBaselineRom());
            ps.setInt(9, plan.getBaselinePain());
            ps.setDouble(10, plan.getBaselineStrength());
            ps.setInt(11, plan.getPainAlertThreshold());
            ps.setDouble(12, plan.getRomDropThreshold());
            ps.setString(13, plan.getStatus().name());
            ps.setString(14, plan.getPreviousActiveStatus() != null ? plan.getPreviousActiveStatus().name() : null);
            ps.setInt(15, plan.getCurrentPhaseIndex());
            ps.setString(16, plan.getCreatedAt().toString());
            ps.setString(17, plan.getStateUpdatedAt().toString());
            ps.executeUpdate();
        }
        replacePhases(conn, plan);
        replaceCriteria(conn, plan);
    }

    public void deletePlan(Connection conn, String planId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM plans WHERE id = ?")) {
            ps.setString(1, planId);
            ps.executeUpdate();
        }
    }

    public Optional<RehabPlan> findPlanById(Connection conn, String id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM plans WHERE id = ?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapPlan(conn, rs)) : Optional.empty();
            }
        }
    }

    public List<RehabPlan> findPlansByPatient(Connection conn, String patientId) throws SQLException {
        List<RehabPlan> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM plans WHERE patient_id = ? ORDER BY created_at DESC")) {
            ps.setString(1, patientId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapPlan(conn, rs));
                }
            }
        }
        return list;
    }

    public List<RehabPlan> findAllPlans(Connection conn) throws SQLException {
        List<RehabPlan> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM plans ORDER BY created_at DESC");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapPlan(conn, rs));
            }
        }
        return list;
    }

    public void saveCertificate(Connection conn, Certificate cert) throws SQLException {
        String sql = """
            INSERT OR REPLACE INTO certificates (id, plan_id, patient_id, doctor_id, issued_at, criteria_summary, verification_code)
            VALUES (?, ?, ?, ?, ?, ?, ?);
            """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, cert.id());
            ps.setString(2, cert.planId());
            ps.setString(3, cert.patientId());
            ps.setString(4, cert.doctorId());
            ps.setString(5, cert.issuedAt().toString());
            ps.setString(6, cert.criteriaSummary());
            ps.setString(7, cert.verificationCode());
            ps.executeUpdate();
        }
    }

    public Optional<Certificate> findCertificateByPlan(Connection conn, String planId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM certificates WHERE plan_id = ?")) {
            ps.setString(1, planId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                return Optional.of(new Certificate(
                        rs.getString("id"), rs.getString("plan_id"), rs.getString("patient_id"),
                        rs.getString("doctor_id"), LocalDateTime.parse(rs.getString("issued_at")),
                        rs.getString("criteria_summary"), rs.getString("verification_code")));
            }
        }
    }

    public void saveRequest(Connection conn, ClinicalRequest req) throws SQLException {
        String sql = """
            INSERT INTO clinical_requests (id, type, plan_id, session_id, requester_id, target_assignee_id, motivation, status, created_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET status=excluded.status;
            """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, req.getId());
            ps.setString(2, req.getType().name());
            ps.setString(3, req.getPlanId());
            ps.setString(4, req.getSessionId());
            ps.setString(5, req.getRequesterId());
            ps.setString(6, req.getTargetAssigneeId());
            ps.setString(7, req.getMotivation());
            ps.setString(8, req.getStatus().name());
            ps.setString(9, req.getCreatedAt().toString());
            ps.executeUpdate();
        }
    }

    public Optional<ClinicalRequest> findRequestById(Connection conn, String id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM clinical_requests WHERE id = ?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRequest(rs)) : Optional.empty();
            }
        }
    }

    public List<ClinicalRequest> findAllRequests(Connection conn) throws SQLException {
        List<ClinicalRequest> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM clinical_requests ORDER BY created_at DESC");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRequest(rs));
            }
        }
        return list;
    }

    private void replacePhases(Connection conn, RehabPlan plan) throws SQLException {
        try (PreparedStatement del = conn.prepareStatement("DELETE FROM phases WHERE plan_id = ?")) {
            del.setString(1, plan.getId());
            del.executeUpdate();
        }
        String ins = "INSERT INTO phases (id, plan_id, order_index, name, planned_sessions, completed_sessions, therapies, target_rom, target_pain, passed) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(ins)) {
            for (RehabPhase phase : plan.getPhases()) {
                ps.setString(1, phase.getId());
                ps.setString(2, plan.getId());
                ps.setInt(3, phase.getOrderIndex());
                ps.setString(4, phase.getName());
                ps.setInt(5, phase.getPlannedSessions());
                ps.setInt(6, phase.getCompletedSessions());
                ps.setString(7, String.join(",", phase.getTherapies()));
                ps.setDouble(8, phase.getTargetRom());
                ps.setInt(9, phase.getTargetPain());
                ps.setInt(10, phase.isPassed() ? 1 : 0);
                ps.executeUpdate();
            }
        }
    }

    private void replaceCriteria(Connection conn, RehabPlan plan) throws SQLException {
        try (PreparedStatement del = conn.prepareStatement("DELETE FROM exit_criteria WHERE plan_id = ?")) {
            del.setString(1, plan.getId());
            del.executeUpdate();
        }
        String ins = "INSERT INTO exit_criteria (id, plan_id, parameter, operator, threshold) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(ins)) {
            for (ExitCriterion c : plan.getExitCriteria()) {
                ps.setString(1, c.getId());
                ps.setString(2, plan.getId());
                ps.setString(3, c.getParameter());
                ps.setString(4, c.getOperator().name());
                ps.setDouble(5, c.getThreshold());
                ps.executeUpdate();
            }
        }
    }

    private RehabPlan mapPlan(Connection conn, ResultSet rs) throws SQLException {
        RehabPlan plan = new RehabPlan();
        plan.setId(rs.getString("id"));
        plan.setPatientId(rs.getString("patient_id"));
        plan.setDoctorId(rs.getString("doctor_id"));
        plan.setTitle(rs.getString("title"));
        plan.setDiagnosis(rs.getString("diagnosis"));
        plan.setJoint(rs.getString("joint"));
        plan.setSide(rs.getString("side"));
        plan.setBaselineRom(rs.getDouble("baseline_rom"));
        plan.setBaselinePain(rs.getInt("baseline_pain"));
        plan.setBaselineStrength(rs.getDouble("baseline_strength"));
        plan.setPainAlertThreshold(rs.getInt("pain_alert_threshold"));
        plan.setRomDropThreshold(rs.getDouble("rom_drop_threshold"));
        plan.setStatus(PlanStatus.valueOf(rs.getString("status")));
        String prev = rs.getString("previous_active_status");
        plan.setPreviousActiveStatus(prev != null ? PlanStatus.valueOf(prev) : null);
        plan.setCurrentPhaseIndex(rs.getInt("current_phase_index"));
        plan.setCreatedAt(LocalDateTime.parse(rs.getString("created_at")));
        plan.setStateUpdatedAt(LocalDateTime.parse(rs.getString("state_updated_at")));
        plan.setPhases(loadPhases(conn, plan.getId()));
        plan.setExitCriteria(loadCriteria(conn, plan.getId()));
        return plan;
    }

    private List<RehabPhase> loadPhases(Connection conn, String planId) throws SQLException {
        List<RehabPhase> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM phases WHERE plan_id = ? ORDER BY order_index")) {
            ps.setString(1, planId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String therapiesRaw = rs.getString("therapies");
                    List<String> therapies = therapiesRaw.isBlank() ? List.of() : Arrays.asList(therapiesRaw.split(","));
                    RehabPhase phase = new RehabPhase(
                            rs.getString("id"), rs.getInt("order_index"), rs.getString("name"),
                            rs.getInt("planned_sessions"), therapies,
                            rs.getDouble("target_rom"), rs.getInt("target_pain"));
                    phase.setCompletedSessions(rs.getInt("completed_sessions"));
                    phase.setPassed(rs.getInt("passed") == 1);
                    list.add(phase);
                }
            }
        }
        return list;
    }

    private List<ExitCriterion> loadCriteria(Connection conn, String planId) throws SQLException {
        List<ExitCriterion> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM exit_criteria WHERE plan_id = ?")) {
            ps.setString(1, planId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new ExitCriterion(
                            rs.getString("id"), rs.getString("parameter"),
                            ExitCriterion.Operator.valueOf(rs.getString("operator")),
                            rs.getDouble("threshold")));
                }
            }
        }
        return list;
    }

    private ClinicalRequest mapRequest(ResultSet rs) throws SQLException {
        ClinicalRequest req = new ClinicalRequest(
                rs.getString("id"),
                ClinicalRequest.Type.valueOf(rs.getString("type")),
                rs.getString("plan_id"),
                rs.getString("session_id"),
                rs.getString("requester_id"),
                rs.getString("target_assignee_id"),
                rs.getString("motivation"));
        req.setStatus(ClinicalRequest.Status.valueOf(rs.getString("status")));
        req.setCreatedAt(LocalDateTime.parse(rs.getString("created_at")));
        return req;
    }
}