package com.medicalhub.database.dao;

import com.medicalhub.core.model.identity.AdminRole;
import com.medicalhub.core.model.identity.DoctorRole;
import com.medicalhub.core.model.identity.PatientRole;
import com.medicalhub.core.model.identity.Persona;
import com.medicalhub.core.model.identity.PhysioRole;
import com.medicalhub.core.model.identity.Role;
import com.medicalhub.core.model.identity.SecretaryRole;
import com.medicalhub.core.model.identity.UserRole;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * DAO JDBC per il vero pattern Player-Role (persons + person_roles multi-ruolo).
 */
public class PersonDao {

    public void save(Connection conn, Persona person) throws SQLException {
        String sql = """
            INSERT INTO persons (id, username, password, full_name, active)
            VALUES (?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET
                password=excluded.password, full_name=excluded.full_name, active=excluded.active;
            """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, person.getId());
            ps.setString(2, person.getUsername());
            ps.setString(3, person.getPassword());
            ps.setString(4, person.getFullName());
            ps.setInt(5, person.isActive() ? 1 : 0);
            ps.executeUpdate();
        }
        replaceRoles(conn, person);
    }

    private void replaceRoles(Connection conn, Persona person) throws SQLException {
        try (PreparedStatement del = conn.prepareStatement("DELETE FROM person_roles WHERE person_id = ?")) {
            del.setString(1, person.getId());
            del.executeUpdate();
        }
        String ins = """
            INSERT INTO person_roles (person_id, role, fiscal_code, sport, assigned_doctor_id, assigned_physio_id,
                specialization, license_number, desk_department, admin_code)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?);
            """;
        try (PreparedStatement ps = conn.prepareStatement(ins)) {
            for (UserRole role : person.getRoles()) {
                ps.setString(1, person.getId());
                ps.setString(2, role.getRoleType().name());
                fillNulls(ps);
                if (role instanceof PatientRole pat) {
                    ps.setString(3, pat.getFiscalCode());
                    ps.setString(4, pat.getSport());
                    ps.setString(5, pat.getAssignedDoctorId());
                    ps.setString(6, pat.getAssignedPhysioId());
                } else if (role instanceof DoctorRole doc) {
                    ps.setString(7, doc.getSpecialization());
                    ps.setString(8, doc.getLicenseNumber());
                } else if (role instanceof PhysioRole phy) {
                    ps.setString(7, phy.getSpecialization());
                    ps.setString(8, phy.getLicenseNumber());
                } else if (role instanceof SecretaryRole sec) {
                    ps.setString(9, sec.getDeskDepartment());
                } else if (role instanceof AdminRole adm) {
                    ps.setString(10, adm.getAdminCodeUsed());
                }
                ps.executeUpdate();
            }
        }
    }

    private void fillNulls(PreparedStatement ps) throws SQLException {
        for (int i = 3; i <= 10; i++) {
            ps.setString(i, null);
        }
    }

    public Optional<Persona> findById(Connection conn, String id) throws SQLException {
        return findSingle(conn, "SELECT * FROM persons WHERE id = ?", id);
    }

    public Optional<Persona> findByUsername(Connection conn, String username) throws SQLException {
        return findSingle(conn, "SELECT * FROM persons WHERE username = ?", username);
    }

    public Optional<Persona> findByFiscalCode(Connection conn, String fiscalCode) throws SQLException {
        String sql = "SELECT p.* FROM persons p JOIN person_roles pr ON p.id = pr.person_id WHERE pr.fiscal_code = ?";
        return findSingle(conn, sql, fiscalCode);
    }

    public List<Persona> findAll(Connection conn) throws SQLException {
        List<Persona> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM persons ORDER BY full_name");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapPersona(conn, rs));
            }
        }
        return list;
    }

    public List<Persona> findAllPatients(Connection conn) throws SQLException {
        return findByRole(conn, Role.PATIENT);
    }

    public List<Persona> findByRole(Connection conn, Role role) throws SQLException {
        List<Persona> list = new ArrayList<>();
        String sql = "SELECT p.* FROM persons p JOIN person_roles pr ON p.id = pr.person_id WHERE pr.role = ? ORDER BY p.full_name";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, role.name());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapPersona(conn, rs));
                }
            }
        }
        return list;
    }

    private Optional<Persona> findSingle(Connection conn, String sql, String param) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapPersona(conn, rs)) : Optional.empty();
            }
        }
    }

    private Persona mapPersona(Connection conn, ResultSet rs) throws SQLException {
        String id = rs.getString("id");
        Persona person = new Persona(id, rs.getString("username"), rs.getString("password"), rs.getString("full_name"), null);
        person.setActive(rs.getInt("active") == 1);
        for (UserRole role : loadRoles(conn, id)) {
            person.addRole(role);
        }
        return person;
    }

    private List<UserRole> loadRoles(Connection conn, String personId) throws SQLException {
        List<UserRole> roles = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM person_roles WHERE person_id = ?")) {
            ps.setString(1, personId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Role roleType = Role.valueOf(rs.getString("role"));
                    UserRole role = switch (roleType) {
                        case PATIENT -> {
                            PatientRole pat = new PatientRole(rs.getString("fiscal_code"), rs.getString("sport"));
                            pat.setAssignedDoctorId(rs.getString("assigned_doctor_id"));
                            pat.setAssignedPhysioId(rs.getString("assigned_physio_id"));
                            yield pat;
                        }
                        case DOCTOR -> new DoctorRole(rs.getString("specialization"), rs.getString("license_number"));
                        case PHYSIO -> new PhysioRole(rs.getString("specialization"), rs.getString("license_number"));
                        case SECRETARY -> new SecretaryRole(rs.getString("desk_department"));
                        case ADMIN -> new AdminRole(rs.getString("admin_code"));
                    };
                    roles.add(role);
                }
            }
        }
        return roles;
    }
}