package ypfunding.server.persistence.dao;

import ypfunding.common.dto.RejectDTO;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

public class RejectDAO extends DAO{

    public enum Columns implements ColumnsEnum{
        REJECTREASON_ID("rejectreason_id"),
        PROJECT_ID("project_id"),
        REASON("reason"),
        CREATED_AT("created_at");

        private final String name;
        Columns(String name){
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    // =================================================================
    // 1. CREATE SECTION
    // =================================================================

    public void insert(Connection conn, RejectDTO rejectDTO) throws SQLException {
        final String INSERT_SQL =
                "INSERT INTO reject (project_id, reason, created_at) VALUES (?, ?, ?)";

        try(PreparedStatement psmt = conn.prepareStatement(INSERT_SQL)){

            psmt.setLong(1, rejectDTO.getProjectId());
            psmt.setString(2, rejectDTO.getReason());
            psmt.setObject(3, rejectDTO.getCreatedAt());

            psmt.executeUpdate();
        }
    }

    // =================================================================
    // 2. READ SECTION
    // =================================================================

    // =================================================================
    // 3. UPDATE SECTION
    // =================================================================

    // =================================================================
    // 4. DELETE SECTION
    // =================================================================

    //Delete 펀딩이 종료 되었을 때 자원관리를 위해 밀어주는 용도로 필요할 듯
    public void delete(Connection conn, long projectId) throws SQLException {
        final String DELETE_SQL = "DELETE FROM reject WHERE project_id = ?";

        try(PreparedStatement psmt = conn.prepareStatement(DELETE_SQL)){
            psmt.setLong(1, projectId);
            psmt.executeUpdate();
        }
    }
}
