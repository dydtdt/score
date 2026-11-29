package com.grade.model;

import java.io.Serializable;
import java.sql.Timestamp;

/**
 * 成绩变更审计记录，对应 t_score_audit。
 * <p>业务规则：成绩的新增 / 修改 / 清空都必须留下操作人与修改前后的值，做到可追溯。
 */
public class ScoreAudit implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_DELETE = "DELETE";

    private Long id;
    private Long studentId;
    private Long courseId;
    private String action;
    private Double oldScore;
    private Double newScore;
    private Long operatorId;
    private String operatorName;
    private Timestamp operateTime;

    /** 以下为关联查询出来的展示字段，不属于 t_score_audit 本身 */
    private String sno;
    private String sname;
    private String className;
    private String cname;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getStudentId() {
        return studentId;
    }

    public void setStudentId(Long studentId) {
        this.studentId = studentId;
    }

    public Long getCourseId() {
        return courseId;
    }

    public void setCourseId(Long courseId) {
        this.courseId = courseId;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public Double getOldScore() {
        return oldScore;
    }

    public void setOldScore(Double oldScore) {
        this.oldScore = oldScore;
    }

    public Double getNewScore() {
        return newScore;
    }

    public void setNewScore(Double newScore) {
        this.newScore = newScore;
    }

    public Long getOperatorId() {
        return operatorId;
    }

    public void setOperatorId(Long operatorId) {
        this.operatorId = operatorId;
    }

    public String getOperatorName() {
        return operatorName;
    }

    public void setOperatorName(String operatorName) {
        this.operatorName = operatorName;
    }

    public Timestamp getOperateTime() {
        return operateTime;
    }

    public void setOperateTime(Timestamp operateTime) {
        this.operateTime = operateTime;
    }

    public String getSno() {
        return sno;
    }

    public void setSno(String sno) {
        this.sno = sno;
    }

    public String getSname() {
        return sname;
    }

    public void setSname(String sname) {
        this.sname = sname;
    }

    public String getClassName() {
        return className;
    }

    public void setClassName(String className) {
        this.className = className;
    }

    public String getCname() {
        return cname;
    }

    public void setCname(String cname) {
        this.cname = cname;
    }

    /** 中文动作名，页面显示用 */
    public String getActionText() {
        if (ACTION_CREATE.equals(action)) {
            return "新增";
        }
        if (ACTION_UPDATE.equals(action)) {
            return "修改";
        }
        if (ACTION_DELETE.equals(action)) {
            return "清空";
        }
        return action;
    }

    public String getOldScoreText() {
        return oldScore == null ? "—" : com.grade.util.NumFmt.trim(oldScore.doubleValue());
    }

    public String getNewScoreText() {
        return newScore == null ? "—" : com.grade.util.NumFmt.trim(newScore.doubleValue());
    }
}
