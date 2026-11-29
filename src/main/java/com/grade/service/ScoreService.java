package com.grade.service;

import com.grade.dao.CourseDao;
import com.grade.dao.ScoreAuditDao;
import com.grade.dao.ScoreDao;
import com.grade.dao.StudentDao;
import com.grade.model.Course;
import com.grade.model.ScoreAudit;
import com.grade.model.ScoreRow;
import com.grade.model.Student;
import com.grade.model.User;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 成绩业务逻辑：批量录入、查询。
 * <p>落实业务规则：成绩的新增 / 修改 / 清空都要写入审计表，记录操作人与修改前后的值。
 */
public class ScoreService {

    private final ScoreDao scoreDao = new ScoreDao();
    private final ScoreAuditDao auditDao = new ScoreAuditDao();
    private final CourseDao courseDao = new CourseDao();
    private final StudentDao studentDao = new StudentDao();

    /** 成绩录入页的数据：某门课程下所有学生的当前分数 */
    public List<ScoreRow> rowsForCourse(long courseId, String className) {
        Course course = courseDao.findById(courseId);
        List<ScoreRow> rows = scoreDao.findRowsByCourse(courseId, className);
        for (ScoreRow row : rows) {
            row.setCourseId(courseId);
            if (course != null) {
                row.setCname(course.getCname());
                row.setCredit(course.getCredit());
            }
        }
        return rows;
    }

    /** 学生查询页的数据：某学生所有课程的成绩 */
    public List<ScoreRow> rowsForStudent(long studentId) {
        Student student = studentDao.findById(studentId);
        List<ScoreRow> rows = scoreDao.findRowsByStudent(studentId);
        for (ScoreRow row : rows) {
            if (student != null) {
                row.setSno(student.getSno());
                row.setSname(student.getSname());
                row.setClassName(student.getClassName());
            }
        }
        return rows;
    }

    /**
     * 批量保存成绩。
     * <p>规则：
     * <ul>
     *   <li>留空的输入框表示「清空该条成绩」；</li>
     *   <li>非数字或超出 0~100 的输入会被跳过并计入提示；</li>
     *   <li>分数没有变化时不写库、不产生审计记录；</li>
     *   <li>任何实际发生的新增 / 修改 / 清空都会写入审计表，记录操作人。</li>
     * </ul>
     *
     * @param courseId 课程 id
     * @param inputs   key = 学生 id，value = 页面原始输入
     * @param operator 当前登录的教师，用于审计留痕
     * @return 面向用户的结果说明
     */
    public String saveBatch(long courseId, Map<Long, String> inputs, User operator) {
        if (courseDao.findById(courseId) == null) {
            return "课程不存在，保存失败";
        }
        String operatorName = operator == null || operator.getDisplayName() == null
                ? "unknown" : operator.getDisplayName();
        Long operatorId = operator == null ? null : operator.getId();

        int saved = 0;
        int cleared = 0;
        int invalid = 0;
        int unchanged = 0;
        List<String> problems = new ArrayList<String>();

        for (Map.Entry<Long, String> entry : inputs.entrySet()) {
            long studentId = entry.getKey().longValue();
            String raw = entry.getValue() == null ? "" : entry.getValue().trim();
            Double oldScore = scoreDao.findScore(studentId, courseId);

            if (raw.isEmpty()) {
                if (oldScore != null) {
                    scoreDao.deleteScore(studentId, courseId);
                    writeAudit(studentId, courseId, ScoreAudit.ACTION_DELETE,
                            oldScore, null, operatorId, operatorName);
                    cleared++;
                }
                continue;
            }

            Double value = parseScore(raw);
            if (value == null) {
                invalid++;
                problems.add(raw);
                continue;
            }
            if (oldScore != null && Math.abs(oldScore.doubleValue() - value.doubleValue()) < 0.005) {
                unchanged++;
                continue;
            }

            scoreDao.saveOrUpdate(studentId, courseId, value.doubleValue());
            writeAudit(studentId, courseId,
                    oldScore == null ? ScoreAudit.ACTION_CREATE : ScoreAudit.ACTION_UPDATE,
                    oldScore, value, operatorId, operatorName);
            saved++;
        }

        StringBuilder sb = new StringBuilder();
        sb.append("保存成功：更新 ").append(saved).append(" 条，操作人 ").append(operatorName);
        if (cleared > 0) {
            sb.append("，清空 ").append(cleared).append(" 条");
        }
        if (unchanged > 0) {
            sb.append("，未变化 ").append(unchanged).append(" 条");
        }
        if (invalid > 0) {
            sb.append("，跳过 ").append(invalid).append(" 条无效输入（").append(join(problems)).append("）");
        }
        sb.append("。变更已记入审计日志");
        return sb.toString();
    }

    /** 写一条成绩变更审计记录 */
    private void writeAudit(long studentId, long courseId, String action,
                            Double oldScore, Double newScore, Long operatorId, String operatorName) {
        ScoreAudit audit = new ScoreAudit();
        audit.setStudentId(Long.valueOf(studentId));
        audit.setCourseId(Long.valueOf(courseId));
        audit.setAction(action);
        audit.setOldScore(oldScore);
        audit.setNewScore(newScore);
        audit.setOperatorId(operatorId);
        audit.setOperatorName(operatorName);
        auditDao.insert(audit);
    }

    private Double parseScore(String raw) {
        try {
            double v = Double.parseDouble(raw);
            if (Double.isNaN(v) || v < 0 || v > 100) {
                return null;
            }
            // 保留两位小数，避免出现 88.12345 这种分数
            return Math.round(v * 100.0) / 100.0;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String join(List<String> values) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < values.size() && i < 5; i++) {
            if (i > 0) {
                sb.append("、");
            }
            sb.append(values.get(i));
        }
        if (values.size() > 5) {
            sb.append(" 等");
        }
        return sb.toString();
    }
}
