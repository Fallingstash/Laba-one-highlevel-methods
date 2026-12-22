-- V2: уникальность, внешние ключи, проверки и индексы.

ALTER TABLE users ADD CONSTRAINT uq_users_login UNIQUE (login);

ALTER TABLE resources ADD CONSTRAINT uq_resources_path UNIQUE (path);
ALTER TABLE resources ADD CONSTRAINT fk_resources_parent FOREIGN KEY (parent_id) REFERENCES resources (id);
ALTER TABLE resources ADD CONSTRAINT chk_resources_name CHECK (REGEXP_LIKE(name, '^[A-Za-z0-9_]{1,20}$'));
ALTER TABLE resources ADD CONSTRAINT chk_resources_volume CHECK (max_volume >= 0);

ALTER TABLE permissions ADD CONSTRAINT fk_permissions_user
    FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE;
ALTER TABLE permissions ADD CONSTRAINT fk_permissions_resource
    FOREIGN KEY (resource_id) REFERENCES resources (id) ON DELETE CASCADE;
ALTER TABLE permissions ADD CONSTRAINT uq_permissions_user_resource_action UNIQUE (user_id, resource_id, action);
ALTER TABLE permissions ADD CONSTRAINT chk_permissions_action CHECK (action IN ('READ', 'WRITE', 'EXECUTE'));

CREATE INDEX idx_resources_parent ON resources (parent_id);
CREATE INDEX idx_permissions_user ON permissions (user_id);
CREATE INDEX idx_permissions_resource ON permissions (resource_id);
