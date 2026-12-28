package com.medicalhub.database.dao;

import com.medicalhub.core.model.clinical.Session;
import com.medicalhub.core.model.operations.ClinicalAlert;
import com.medicalhub.core.model.operations.Resource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class SessionDao {

    public void saveResource(Connection conn, Resource res) throws SQLException {
        String sql = """
            INSERT INTO resources (id, name, type, capacity, available)
            VALUES (?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET name=excluded.name, type=excluded.type,
                capacity=excluded.capacity, available=excluded.available;
            """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, res.getId());
            ps.setString(2, res.getName());
            ps.setString(3, res.getType());
            ps.setInt(4, res.getCapacity());
            ps.setInt(5, res.isAvailable() ? 1 : 0);
            ps.executeUpdate();
        }
    }
    public Optional<Resource> findResourceById(Connection conn, String id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM resources WHERE id = ?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapResource(rs)) : Optional.empty();
            }
        }
    }

    public List<Resource> findAllResources(Connection conn) throws SQLException {
        List<Resource> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM resources ORDER BY name");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapResource(rs));
            }
        }
        return list;
    }

    public void saveSession(Connection conn, Session s) throws SQLException {
        String sql = """
            INSERT INTO sessions (id, plan_id, phase_index, patient_id, physio_id, resource_id, therapy_name,
                start_time, duration_minutes, status, rom_flexion, rom_extension, pain_nrs, lsi_percent,
                complication_reported, notes, package_id_used)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET
                start_time=excluded.start_time, status=excluded.status,
                rom_flexion=excluded.rom_flexion, rom_extension=excluded.rom_extension,
                pain_nrs=excluded.pain_nrs, lsi_percent=excluded.lsi_percent,
                complication_reported=excluded.complication_reported, notes=excluded.notes,
                package_id_used=excluded.package_id_used;
            """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, s.getId());
            ps.setString(2, s.getPlanId());
            ps.setInt(3, s.getPhaseIndex());
            ps.setString(4, s.getPatientId());
            ps.setString(5, s.getPhysioId());
            ps.setString(6, s.getResourceId());
            ps.setString(7, s.getTherapyName());
            ps.setString(8, s.getStartTime().toString());
            ps.setInt(9, s.getDurationMinutes());
            ps.setString(10, s.getStatus().name());
            setNullableDouble(ps, 11, s.getRomFlexion());
            setNullableDouble(ps, 12, s.getRomExtension());
            setNullableInt(ps, 13, s.getPainNrs());
            setNullableDouble(ps, 14, s.getLsiPercent());
            ps.setInt(15, s.isComplicationReported() ? 1 : 0);
            ps.setString(16, s.getNotes());
            ps.setString(17, s.getPackageIdUsed());
            ps.executeUpdate();
        }
    }

    public void deleteSession(Connection conn, String sessionId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM sessions WHERE id = ?")) {
            ps.setString(1, sessionId);
            ps.executeUpdate();
        }
    }

    public void deleteSessionsByPlan(Connection conn, String planId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM sessions WHERE plan_id = ?")) {
            ps.setString(1, planId);
            ps.executeUpdate();
        }
    }

    public Optional<Session> findSessionById(Connection conn, String id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM sessions WHERE id = ?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapSession(rs)) : Optional.empty();
            }
        }
    }

    public List<Session> findSessionsWhere(Connection conn, String column, String value) throws SQLException {
        List<Session> list = new ArrayList<>();
        String sql = column == null
                ? "SELECT * FROM sessions ORDER BY start_time"
                : "SELECT * FROM sessions WHERE " + column + " = ? ORDER BY start_time";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            if (column != null) {
                ps.setString(1, value);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapSession(rs));
                }
            }
        }
        return list;
    }

    public void saveAlert(Connection conn, ClinicalAlert alert) throws SQLException {
        String sql = """
            INSERT INTO alerts (id, plan_id, patient_id, doctor_id, source, message, outcome, created_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET outcome=excluded.outcome;
            """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, alert.getId());
            ps.setString(2, alert.getPlanId());
            ps.setString(3, alert.getPatientId());
            ps.setString(4, alert.getDoctorId());
            ps.setString(5, alert.getSource());
            ps.setString(6, alert.getMessage());
            ps.setString(7, alert.getOutcome().name());
            ps.setString(8, alert.getCreatedAt().toString());
            ps.executeUpdate();
        }
    }

    public Optional<ClinicalAlert> findAlertById(Connection conn, String id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM alerts WHERE id = ?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapAlert(rs)) : Optional.empty();
            }
        }
    }

    public List<ClinicalAlert> findAlertsByDoctor(Connection conn, String doctorId) throws SQLException {
        List<ClinicalAlert> list = new ArrayList<>();
        String sql = doctorId == null
                ? "SELECT * FROM alerts ORDER BY created_at DESC"
                : "SELECT * FROM alerts WHERE doctor_id = ? ORDER BY created_at DESC";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            if (doctorId != null) {
                ps.setString(1, doctorId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapAlert(rs));
                }
            }
        }
        return list;
    }

    public void saveNotification(Connection conn, String recipientId, String category, String message) throws SQLException {
        String sql = "INSERT INTO notifications (id, recipient_id, category, message, created_at) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, "NTF-" + UUID.randomUUID().toString().substring(0, 8));
            ps.setString(2, recipientId);
            ps.setString(3, category);
            ps.setString(4, message);
            ps.setString(5, LocalDateTime.now().toString());
            ps.executeUpdate();
        }
    }

    public List<String> findNotifications(Connection conn, String recipientId) throws SQLException {
        List<String> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT category, message FROM notifications WHERE recipient_id = ? ORDER BY created_at DESC LIMIT 30")) {
            ps.setString(1, recipientId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add("[" + rs.getString("category") + "] " + rs.getString("message"));
                }
            }
        }
        return list;
    }

    private Resource mapResource(ResultSet rs) throws SQLException {
        return new Resource(rs.getString("id"), rs.getString("name"), rs.getString("type"),
                rs.getInt("capacity"), rs.getInt("available") == 1);
    }

    private Session mapSession(ResultSet rs) throws SQLException {
        Session s = new Session();
        s.setId(rs.getString("id"));
        s.setPlanId(rs.getString("plan_id"));
        s.setPhaseIndex(rs.getInt("phase_index"));
        s.setPatientId(rs.getString("patient_id"));
        s.setPhysioId(rs.getString("physio_id"));
        s.setResourceId(rs.getString("resource_id"));
        s.setTherapyName(rs.getString("therapy_name"));
        s.setStartTime(LocalDateTime.parse(rs.getString("start_time")));
        s.setDurationMinutes(rs.getInt("duration_minutes"));
        s.setStatus(Session.Status.valueOf(rs.getString("status")));
        s.setRomFlexion(getNullableDouble(rs, "rom_flexion"));
        s.setRomExtension(getNullableDouble(rs, "rom_extension"));
        s.setPainNrs(getNullableInt(rs, "pain_nrs"));
        s.setLsiPercent(getNullableDouble(rs, "lsi_percent"));
        s.setComplicationReported(rs.getInt("complication_reported") == 1);
        s.setNotes(rs.getString("notes"));
        s.setPackageIdUsed(rs.getString("package_id_used"));
        return s;
    }

    private ClinicalAlert mapAlert(ResultSet rs) throws SQLException {
        ClinicalAlert a = new ClinicalAlert(
                rs.getString("id"), rs.getString("plan_id"), rs.getString("patient_id"),
                rs.getString("doctor_id"), rs.getString("source"), rs.getString("message"));
        a.setOutcome(ClinicalAlert.Outcome.valueOf(rs.getString("outcome")));
        a.setCreatedAt(LocalDateTime.parse(rs.getString("created_at")));
        return a;
    }

    private void setNullableDouble(PreparedStatement ps, int idx, Double v) throws SQLException {
        if (v == null) ps.setNull(idx, Types.REAL); else ps.setDouble(idx, v);
    }

    private void setNullableInt(PreparedStatement ps, int idx, Integer v) throws SQLException {
        if (v == null) ps.setNull(idx, Types.INTEGER); else ps.setInt(idx, v);
    }

    private Double getNullableDouble(ResultSet rs, String col) throws SQLException {
        double v = rs.getDouble(col);
        return rs.wasNull() ? null : v;
    }

    private Integer getNullableInt(ResultSet rs, String col) throws SQLException {
        int v = rs.getInt(col);
        return rs.wasNull() ? null : v;
    }
}
