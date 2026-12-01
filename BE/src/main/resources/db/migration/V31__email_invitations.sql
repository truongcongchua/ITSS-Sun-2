ALTER TABLE project_invitations ADD COLUMN email varchar(254),
    ADD COLUMN decision varchar(10) CHECK (decision IN ('ACCEPTED','DECLINED'));
UPDATE project_invitations SET revoked_at = CURRENT_TIMESTAMP WHERE revoked_at IS NULL;
CREATE UNIQUE INDEX uq_pending_email_invite ON project_invitations(project_id,email)
    WHERE decision IS NULL AND revoked_at IS NULL;
