CREATE TABLE gmail_authorizations (
    user_id uuid PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    refresh_token_ciphertext text NOT NULL
);

CREATE TABLE gmail_oauth_attempts (
    user_id uuid PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    state uuid NOT NULL UNIQUE,
    verifier text NOT NULL,
    expires_at timestamptz NOT NULL
);
