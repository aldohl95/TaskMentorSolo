ALTER TABLE tasks
    DROP CONSTRAINT tasks_category_check,
    ADD CONSTRAINT tasks_category_check
        CHECK (category IN ('RESUME_REVIEW', 'MOCK_INTERVIEW', 'CAREER_ADVICE', 'TUTORING', 'OFFICE_HOURS'));
