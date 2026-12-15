CREATE TABLE user_roles(
    user_id BIGINT NOT NULL,
    role VARCHAR(20) NOT NULL ,
    PRIMARY KEY (user_id, role),
    CONSTRAINT user_roles_role_check CHECK(role IN ('ADMIN', 'MENTOR', 'STUDENT')),
    CONSTRAINT fk_users_role_user FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
);

INSERT INTO user_roles(user_id, role)
select user_id, account_type
From users
where account_type IS NOT NULL;

ALTER TABLE users
DROP CONSTRAINT users_account_type_check;

ALTER TABLE users
DROP COLUMN account_type;

