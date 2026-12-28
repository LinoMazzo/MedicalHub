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
}
