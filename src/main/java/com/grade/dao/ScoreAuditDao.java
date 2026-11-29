package com.grade.dao;

import com.grade.model.ScoreAudit;
import com.grade.util.DataAccessException;
import com.grade.util.DbUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * 成绩变更审计 DAO。只做「写入」和「查询」，审计记录不允许修改和删除。
 */
public class ScoreAuditDao {

    private static final String SELECT_BASE =
            "SELECT a.id, a.student_id, a.course_id, a.action, a.old_score, a.new_score, "
                    + "a.operator_id, a.operator_name, a.operate_time, "
                    + "st.sno, st.sname, st.class_name, c.cname "
                    + "FROM t_score_audit a "
                    + "LEFT JOIN t_student st ON st.id = a.student_id "
                    + "LEFT JOIN t_course c ON c.id = a.course_id ";

    public void insert(ScoreAudit audit) {
        String sql = "INSERT INTO t_score_audit "
                + "(student_id, course_id, action, old_score, new_score, operator_id, operator_name) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, audit.getStudentId().longValue());
            ps.setLong(2, audit.getCourseId().longValue());
            ps.setString(3, audit.getAction());
            if (audit.getOldScore() == null) {
                ps.setNull(4, java.sql.Types.DECIMAL);
            } else {
                ps.setDouble(4, audit.getOldScore().doubleValue());
            }
            if (audit.getNewScore() == null) {
                ps.setNull(5, java.sql.Types.DECIMAL);
            } else {
                ps.setDouble(5, audit.getNewScore().doubleValue());
            }
            if (audit.getOperatorId() == null) {
                ps.setNull(6, java.sql.Types.BIGINT);
            } else {
                ps.setLong(6, audit.getOperatorId().longValue());
            }
            ps.setString(7, audit.getOperatorName());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("写入成绩变更审计记录失败", e);
        }
    }

    public long count(String keyword) {
        StringBuilder sql = new StringBuilder(
                "SELECT COUNT(*) FROM t_score_audit a "
                        + "LEFT JOIN t_student st ON st.id = a.student_id "
                        + "LEFT JOIN t_course c ON c.id = a.course_id WHERE 1 = 1");
        List<Object> params = new ArrayList<Object>();
        appendKeyword(sql, params, keyword);
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0L;
            }
        } catch (SQLException e) {
            throw new DataAccessException("统计审计记录失败", e);
        }
    }

    public List<ScoreAudit> findPage(String keyword, int offset, int limit) {
        StringBuilder sql = new StringBuilder(SELECT_BASE + "WHERE 1 = 1");
        List<Object> params = new ArrayList<Object>();
        appendKeyword(sql, params, keyword);
        sql.append(" ORDER BY a.id DESC LIMIT ? OFFSET ?");
        List<ScoreAudit> list = new ArrayList<ScoreAudit>();
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            bind(ps, params);
            ps.setInt(params.size() + 1, limit);
            ps.setInt(params.size() + 2, offset);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("分页查询审计记录失败", e);
        }
    }

    /** 某个学生最近若干条变更，学生端"我的成绩"页面展示 */
    public List<ScoreAudit> findRecentByStudent(long studentId, int limit) {
        String sql = SELECT_BASE + "WHERE a.student_id = ? ORDER BY a.id DESC LIMIT ?";
        List<ScoreAudit> list = new ArrayList<ScoreAudit>();
        try (Connection conn = DbUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            ps.setInt(2, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("查询学生成绩变更记录失败", e);
        }
    }

    private void appendKeyword(StringBuilder sql, List<Object> params, String keyword) {
        if (keyword != null && !keyword.trim().isEmpty()) {
            String kw = "%" + keyword.trim() + "%";
            sql.append(" AND (st.sno LIKE ? OR st.sname LIKE ? OR a.operator_name LIKE ? OR c.cname LIKE ?)");
            params.add(kw);
            params.add(kw);
            params.add(kw);
            params.add(kw);
        }
    }

    private void bind(PreparedStatement ps, List<Object> params) throws SQLException {
        for (int i = 0; i < params.size(); i++) {
            ps.setObject(i + 1, params.get(i));
        }
    }

    private ScoreAudit map(ResultSet rs) throws SQLException {
        ScoreAudit a = new ScoreAudit();
        a.setId(rs.getLong("id"));
        a.setStudentId(rs.getLong("student_id"));
        a.setCourseId(rs.getLong("course_id"));
        a.setAction(rs.getString("action"));

        double oldScore = rs.getDouble("old_score");
        a.setOldScore(rs.wasNull() ? null : Double.valueOf(oldScore));
        double newScore = rs.getDouble("new_score");
        a.setNewScore(rs.wasNull() ? null : Double.valueOf(newScore));

        long operatorId = rs.getLong("operator_id");
        a.setOperatorId(rs.wasNull() ? null : Long.valueOf(operatorId));
        a.setOperatorName(rs.getString("operator_name"));
        a.setOperateTime(rs.getTimestamp("operate_time"));
        a.setSno(rs.getString("sno"));
        a.setSname(rs.getString("sname"));
        a.setClassName(rs.getString("class_name"));
        a.setCname(rs.getString("cname"));
        return a;
    }
}
