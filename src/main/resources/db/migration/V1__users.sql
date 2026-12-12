CREATE TABLE users (
    id             UUID PRIMARY KEY,
    email          VARCHAR(255) NOT NULL UNIQUE,
    name           VARCHAR(100) NOT NULL,
    password_hash  VARCHAR(100),                 -- NULL for Google-only users
    google_sub     VARCHAR(64) UNIQUE,           -- NULL for password-only users
    role           VARCHAR(20)  NOT NULL DEFAULT 'VIEWER',
    email_verified BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now()
);
