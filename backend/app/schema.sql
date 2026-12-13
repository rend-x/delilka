CREATE TABLE users (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name text NOT NULL CHECK (btrim(name) <> ''),
    phone text UNIQUE NOT NULL,
    password_hash text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE sessions (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL REFERENCES users,
    access_hash bytea UNIQUE NOT NULL,
    refresh_hash bytea UNIQUE NOT NULL,
    access_expires_at timestamptz NOT NULL,
    refresh_expires_at timestamptz NOT NULL
);

CREATE TABLE groups (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name text NOT NULL CHECK (btrim(name) <> ''),
    currency text NOT NULL DEFAULT 'RUB' CHECK (currency = 'RUB'),
    owner_member_id uuid NOT NULL,
    archived boolean NOT NULL DEFAULT false,
    revision bigint NOT NULL DEFAULT 1 CHECK (revision > 0),
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE members (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id uuid NOT NULL REFERENCES groups,
    user_id uuid REFERENCES users,
    name text NOT NULL CHECK (btrim(name) <> ''),
    joined_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (group_id, id),
    UNIQUE (group_id, user_id)
);
CREATE INDEX member_groups ON members (user_id, group_id);

-- The group and its owner are created together, in this order.
ALTER TABLE groups ADD FOREIGN KEY (id, owner_member_id)
    REFERENCES members (group_id, id) DEFERRABLE INITIALLY DEFERRED;

CREATE TABLE invitations (
    id uuid PRIMARY KEY,
    group_id uuid NOT NULL REFERENCES groups,
    code_hash bytea UNIQUE NOT NULL,
    expires_at timestamptz NOT NULL DEFAULT now() + interval '7 days'
);

CREATE DOMAIN minor_units AS bigint CHECK (VALUE BETWEEN 0 AND 9007199254740991);

CREATE TABLE expenses (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id uuid NOT NULL REFERENCES groups,
    created_by uuid NOT NULL REFERENCES users,
    title text NOT NULL CHECK (btrim(title) <> ''),
    amount_minor minor_units NOT NULL CHECK (amount_minor > 0),
    split_mode text NOT NULL CHECK (split_mode IN ('equal', 'amounts', 'weights')),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    deleted_at timestamptz,
    UNIQUE (group_id, id)
);

CREATE TABLE contributions (
    group_id uuid NOT NULL,
    expense_id uuid NOT NULL,
    member_id uuid NOT NULL,
    amount_minor minor_units NOT NULL CHECK (amount_minor > 0),
    position integer NOT NULL,
    PRIMARY KEY (expense_id, member_id),
    FOREIGN KEY (group_id, expense_id) REFERENCES expenses (group_id, id),
    FOREIGN KEY (group_id, member_id) REFERENCES members (group_id, id)
);

CREATE TABLE shares (
    group_id uuid NOT NULL,
    expense_id uuid NOT NULL,
    member_id uuid NOT NULL,
    amount_minor minor_units NOT NULL,
    weight text CHECK (weight ~ '^[0-9]+([.][0-9]+)?$' AND weight ~ '[1-9]'),
    position integer NOT NULL,
    PRIMARY KEY (expense_id, member_id),
    FOREIGN KEY (group_id, expense_id) REFERENCES expenses (group_id, id),
    FOREIGN KEY (group_id, member_id) REFERENCES members (group_id, id)
);

CREATE TABLE repayments (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id uuid NOT NULL REFERENCES groups,
    sender_member_id uuid NOT NULL,
    recipient_member_id uuid NOT NULL,
    amount_minor minor_units NOT NULL CHECK (amount_minor > 0),
    status text NOT NULL DEFAULT 'pending' CHECK (status IN ('pending', 'confirmed', 'rejected')),
    created_by uuid NOT NULL REFERENCES users,
    decided_by uuid REFERENCES users,
    created_at timestamptz NOT NULL DEFAULT now(),
    decided_at timestamptz,
    CHECK (sender_member_id <> recipient_member_id),
    CHECK ((status = 'pending') = (decided_at IS NULL)),
    CHECK ((status = 'pending') = (decided_by IS NULL)),
    FOREIGN KEY (group_id, sender_member_id) REFERENCES members (group_id, id),
    FOREIGN KEY (group_id, recipient_member_id) REFERENCES members (group_id, id)
);
CREATE INDEX repayments_by_group ON repayments (group_id, created_at, id);

-- Only successful mutations are committed here. No plaintext credentials or invite URLs.
CREATE TABLE operations (
    scope text NOT NULL,
    key uuid NOT NULL,
    fingerprint bytea NOT NULL,
    result jsonb NOT NULL,
    revision bigint,
    PRIMARY KEY (scope, key)
);

CREATE TABLE login_attempts (
    bucket bytea PRIMARY KEY,
    failures integer NOT NULL,
    expires_at timestamptz NOT NULL
);
