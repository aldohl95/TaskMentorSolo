package com.taskmentor.taskmentor.api;

import com.taskmentor.taskmentor.IntegrationTest;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class QueryCountTest extends IntegrationTest {

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private Statistics statistics;

    @BeforeEach
    void countQueries() {
        statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
    }

    @AfterEach
    void stopCounting() {
        statistics.setStatisticsEnabled(false);
    }

    private long queriesFor(String url, Session as) throws Exception {
        statistics.clear();
        doGet(url, as).andExpect(status().isOk());
        return statistics.getPrepareStatementCount();
    }

    private Mentor mentorNamed(String lastName, int tasks) throws Exception {
        Mentor mentor = mentorWithProfile();
        doPut("/api/mentors/profile", mentor.session(), Map.of("firstName", "Mia", "lastName", lastName,
                "standing", "PROFESSIONAL", "roleTitle", "Engineer", "company", "Acme")).andExpect(status().isOk());
        for (int i = 0; i < tasks; i++) {
            createTask(mentor.session());
        }
        return mentor;
    }

    @Test
    void searchingMentors_takesOneQuery_howeverManyThereAre() throws Exception {
        for (int tasks = 0; tasks < 5; tasks++) {
            mentorNamed("Querycount", tasks);
        }

        assertEquals(1, queriesFor("/api/mentors/search", null));
        assertEquals(1, queriesFor("/api/mentors/search?keyword=querycount", null));
    }

    @Test
    void searchingMentors_listsEachOnce_withTheirTasks_evenWithoutAny() throws Exception {
        mentorNamed("Listedonce", 0);
        mentorNamed("Listedonce", 3);

        doGet("/api/mentors/search?keyword=listedonce", null)
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[?(@.tasks.length() == 0)]").isNotEmpty())
                .andExpect(jsonPath("$[?(@.tasks.length() == 3)]").isNotEmpty());
    }

    @Test
    void authenticating_loadsOnlyTheUserAndTheirRoles() throws Exception {
        Session student = studentWithProfile();
        int bookingListQuery = 1;

        assertEquals(2 + bookingListQuery, queriesFor("/api/bookings/student", student));
    }
}
