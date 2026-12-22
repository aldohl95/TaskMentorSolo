package com.taskmentor.taskmentor.api;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OfficeHoursMigrationTest extends MigrationTest {

    @Test
    void existingTasksStay_andAnUnknownCategoryIsStillRefused() {
        migrateTo("9");
        jdbc.execute("SET search_path TO " + schema + """
                ;
                INSERT INTO users (user_id, email, password) OVERRIDING SYSTEM VALUE VALUES (1, 'm@x.com', 'h');
                INSERT INTO mentors (mentor_id, user_id, standing, approval_status, submitted_at)
                    OVERRIDING SYSTEM VALUE VALUES (1, 1, 'PROFESSIONAL', 'APPROVED', now());
                INSERT INTO tasks (task_id, mentor_id, title, description, duration, category) OVERRIDING SYSTEM VALUE
                    VALUES (1, 1, 'Resume', 'd', 30, 'RESUME_REVIEW'), (2, 1, 'Career', 'd', 30, 'CAREER_ADVICE')""");
        List<Map<String, Object>> tasks = jdbc.queryForList("SELECT * FROM " + schema + ".tasks ORDER BY task_id");

        migrateToLatest();

        assertEquals(tasks, jdbc.queryForList("SELECT * FROM " + schema + ".tasks ORDER BY task_id"));
        String recategorise = "UPDATE " + schema + ".tasks SET category = ? WHERE task_id = 1";
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(recategorise, "COOKING"));
        assertEquals(1, jdbc.update(recategorise, "OFFICE_HOURS"));
    }
}
