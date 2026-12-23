DO $$
DECLARE
    clashing TEXT;
BEGIN
    SELECT lower(btrim(email, E' \t\n\r\f\x0B\x1C\x1D\x1E\x1F')) INTO clashing
    FROM users
    GROUP BY lower(btrim(email, E' \t\n\r\f\x0B\x1C\x1D\x1E\x1F'))
    HAVING count(*) > 1
    ORDER BY 1
    LIMIT 1;

    IF clashing IS NOT NULL THEN
        RAISE EXCEPTION 'Accounts clash once emails are lowercased: %. Reset this database.', clashing;
    END IF;
END $$;

UPDATE users SET email = lower(btrim(email, E' \t\n\r\f\x0B\x1C\x1D\x1E\x1F'))
WHERE email <> lower(btrim(email, E' \t\n\r\f\x0B\x1C\x1D\x1E\x1F'));

ALTER TABLE users ADD CONSTRAINT users_email_lowercase_check
    CHECK (email = lower(btrim(email, E' \t\n\r\f\x0B\x1C\x1D\x1E\x1F')));
