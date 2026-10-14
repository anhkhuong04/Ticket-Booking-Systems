-- Staff without login credentials are separate from identity users and roles.
CREATE TABLE cinema_staff (
    id UUID PRIMARY KEY,
    cinema_id UUID NOT NULL REFERENCES cinemas(id) ON DELETE RESTRICT,
    employee_code VARCHAR(80) NOT NULL UNIQUE,
    full_name VARCHAR(150) NOT NULL CHECK (btrim(full_name) <> ''),
    position VARCHAR(32) NOT NULL CHECK (position IN ('BOX_OFFICE','TICKET_ATTENDANT','PROJECTIONIST','CUSTOMER_SERVICE')),
    status VARCHAR(16) NOT NULL CHECK (status IN ('ACTIVE','INACTIVE')),
    joined_on DATE NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX idx_cinema_staff_branch ON cinema_staff(cinema_id,status,id);

-- Exactly one designated account per branch; an account cannot manage a second branch.
-- The existing scope assignment remains the authorization source, linked by the composite FK.
CREATE TABLE cinema_managers (
    cinema_id UUID PRIMARY KEY REFERENCES cinemas(id) ON DELETE RESTRICT,
    user_id UUID NOT NULL UNIQUE REFERENCES users(id) ON DELETE RESTRICT,
    assigned_at TIMESTAMPTZ NOT NULL,
    FOREIGN KEY (user_id,cinema_id) REFERENCES staff_cinema_assignments(user_id,cinema_id) ON DELETE RESTRICT
);

-- Lock the identity row in both paths so concurrent scope/registry writes cannot bypass the rule.
CREATE FUNCTION enforce_designated_manager_scope() RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    PERFORM 1 FROM users WHERE id=NEW.user_id FOR UPDATE;
    PERFORM 1 FROM cinemas WHERE id=NEW.cinema_id FOR UPDATE;
    IF TG_TABLE_NAME = 'cinema_managers' THEN
        IF NOT EXISTS (SELECT 1 FROM user_roles ur JOIN roles r ON r.id=ur.role_id
                       WHERE ur.user_id=NEW.user_id AND r.code='CINEMA_MANAGER')
           OR EXISTS (SELECT 1 FROM user_roles ur JOIN roles r ON r.id=ur.role_id
                      WHERE ur.user_id=NEW.user_id AND r.code<>'CINEMA_MANAGER') THEN
            RAISE EXCEPTION 'Designated account must have only the cinema manager role' USING ERRCODE='23514';
        END IF;
        IF EXISTS (SELECT 1 FROM staff_cinema_assignments
                   WHERE user_id=NEW.user_id AND cinema_id<>NEW.cinema_id) THEN
            RAISE EXCEPTION 'Designated manager must have exactly one branch scope' USING ERRCODE='23514';
        END IF;
        IF EXISTS (SELECT 1 FROM staff_cinema_assignments a
                   JOIN user_roles ur ON ur.user_id=a.user_id JOIN roles r ON r.id=ur.role_id
                   WHERE a.cinema_id=NEW.cinema_id AND a.user_id<>NEW.user_id AND r.code='CINEMA_MANAGER') THEN
            RAISE EXCEPTION 'Branch already has another manager account' USING ERRCODE='23514';
        END IF;
    ELSE
        IF EXISTS (SELECT 1 FROM cinema_managers
                   WHERE user_id=NEW.user_id AND cinema_id<>NEW.cinema_id) THEN
            RAISE EXCEPTION 'Designated manager cannot be assigned another branch' USING ERRCODE='23514';
        END IF;
        IF EXISTS (SELECT 1 FROM cinema_managers m WHERE m.cinema_id=NEW.cinema_id AND m.user_id<>NEW.user_id)
           AND EXISTS (SELECT 1 FROM user_roles ur JOIN roles r ON r.id=ur.role_id
                       WHERE ur.user_id=NEW.user_id AND r.code='CINEMA_MANAGER') THEN
            RAISE EXCEPTION 'Branch already has a designated manager' USING ERRCODE='23514';
        END IF;
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_cinema_managers_scope BEFORE INSERT OR UPDATE ON cinema_managers
    FOR EACH ROW EXECUTE FUNCTION enforce_designated_manager_scope();
CREATE TRIGGER trg_staff_assignments_manager_scope BEFORE INSERT OR UPDATE ON staff_cinema_assignments
    FOR EACH ROW EXECUTE FUNCTION enforce_designated_manager_scope();

-- Also close the reverse path: assigning a scope first, then granting a manager role.
CREATE FUNCTION enforce_manager_role_scope() RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    PERFORM 1 FROM users WHERE id=NEW.user_id FOR UPDATE;
    IF EXISTS (SELECT 1 FROM cinema_managers WHERE user_id=NEW.user_id)
       AND EXISTS (SELECT 1 FROM roles WHERE id=NEW.role_id AND code<>'CINEMA_MANAGER') THEN
        RAISE EXCEPTION 'Designated account must have only the cinema manager role' USING ERRCODE='23514';
    END IF;
    IF EXISTS (SELECT 1 FROM roles WHERE id=NEW.role_id AND code='CINEMA_MANAGER') THEN
        PERFORM c.id FROM cinemas c JOIN staff_cinema_assignments a ON a.cinema_id=c.id
            WHERE a.user_id=NEW.user_id ORDER BY c.id FOR UPDATE OF c;
        IF EXISTS (SELECT 1 FROM staff_cinema_assignments a JOIN cinema_managers m ON m.cinema_id=a.cinema_id
                   WHERE a.user_id=NEW.user_id AND m.user_id<>NEW.user_id) THEN
            RAISE EXCEPTION 'Branch already has a designated manager' USING ERRCODE='23514';
        END IF;
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_user_roles_manager_scope BEFORE INSERT OR UPDATE ON user_roles
    FOR EACH ROW EXECUTE FUNCTION enforce_manager_role_scope();
