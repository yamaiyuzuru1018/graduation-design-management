package demo;

import java.util.List;
import java.util.Map;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@SpringBootApplication
@RestController
@RequestMapping("/api/designs")
public class GraduationApplication {
    private final JdbcTemplate db;

    public GraduationApplication(JdbcTemplate db) {
        this.db = db;
    }

    public static void main(String[] args) {
        SpringApplication.run(GraduationApplication.class, args);
    }

    @GetMapping
    public List<Map<String, Object>> list() {
        return db.queryForList("SELECT * FROM designs ORDER BY updated_at DESC, id DESC");
    }

    @GetMapping("/{id}")
    public Map<String, Object> detail(@PathVariable long id) {
        var rows = db.queryForList("SELECT * FROM designs WHERE id=?", id);
        if (rows.isEmpty()) throw error(HttpStatus.NOT_FOUND, "选题不存在");
        return rows.get(0);
    }

    record Topic(String student, String advisor, String title, String description) {}
    record Submission(String content, Boolean passed) {}

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public void create(@RequestBody Topic topic) {
        db.update("INSERT INTO designs (student, advisor, title, description) VALUES (?,?,?,?)",
            required(topic.student(), "学生", 80), required(topic.advisor(), "指导教师", 80),
            required(topic.title(), "题目", 150), required(topic.description(), "选题说明", 2000));
    }

    @PutMapping("/{id}")
    public void edit(@PathVariable long id, @RequestBody Topic topic) {
        int changed = db.update("""
            UPDATE designs SET student=?, advisor=?, title=?, description=?, stage=0, review=NULL,
                               updated_at=CURRENT_TIMESTAMP WHERE id=? AND stage IN (-1,0)
            """, required(topic.student(), "学生", 80), required(topic.advisor(), "指导教师", 80),
            required(topic.title(), "题目", 150), required(topic.description(), "选题说明", 2000), id);
        requireTransition(changed, id);
    }

    @PostMapping("/{id}/{action}")
    public void submit(@PathVariable long id, @PathVariable String action, @RequestBody Submission submission) {
        String content = required(submission.content(), "内容", action.equals("review") ? 2000 : 6000);
        int changed = switch (action) {
            case "review" -> db.update("""
                UPDATE designs SET review=?, stage=?, updated_at=CURRENT_TIMESTAMP WHERE id=? AND stage=0
                """, content, passed(submission) ? 1 : -1, id);
            case "proposal" -> recordStage(id, "proposal", content, 1, 2);
            case "midterm" -> recordDefense(id, "midterm", content, passed(submission), 2);
            case "final" -> recordDefense(id, "final_defense", content, passed(submission), 3);
            case "materials" -> recordStage(id, "materials", content, 4, 5);
            default -> throw error(HttpStatus.NOT_FOUND, "操作不存在");
        };
        requireTransition(changed, id);
    }

    private int recordStage(long id, String column, String content, int current, int next) {
        return db.update("UPDATE designs SET " + column + "=?, stage=?, updated_at=CURRENT_TIMESTAMP WHERE id=? AND stage=?",
            content, next, id, current);
    }

    private int recordDefense(long id, String column, String content, boolean passed, int current) {
        String resultColumn = column.equals("midterm") ? "midterm_passed" : "final_passed";
        return db.update("UPDATE designs SET " + column + "=?, " + resultColumn
                + "=?, stage=?, updated_at=CURRENT_TIMESTAMP WHERE id=? AND stage=?",
            content, passed, passed ? current + 1 : current, id, current);
    }

    private boolean passed(Submission submission) {
        if (submission.passed() == null) throw error(HttpStatus.BAD_REQUEST, "请选择通过或不通过");
        return submission.passed();
    }

    private String required(String text, String label, int limit) {
        if (text == null || text.isBlank() || text.strip().length() > limit) {
            throw error(HttpStatus.BAD_REQUEST, label + "长度应在 1 到 " + limit + " 之间");
        }
        return text.strip();
    }

    private void requireTransition(int changed, long id) {
        if (changed != 0) return;
        detail(id);
        throw error(HttpStatus.CONFLICT, "当前进度不允许此操作，请刷新后确认");
    }

    private ResponseStatusException error(HttpStatus status, String reason) {
        return new ResponseStatusException(status, reason);
    }

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<Map<String, String>> responseError(ResponseStatusException failure) {
        return ResponseEntity.status(failure.getStatusCode()).body(Map.of("error", failure.getReason()));
    }
}
