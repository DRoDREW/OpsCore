CREATE SCHEMA IF NOT EXISTS eomp;

CREATE TABLE eomp.users (
    id uuid PRIMARY KEY,
    email varchar(320) NOT NULL UNIQUE,
    password_hash varchar(100) NOT NULL,
    full_name varchar(160) NOT NULL,
    active boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE eomp.organizations (
    id uuid PRIMARY KEY,
    name varchar(160) NOT NULL,
    slug varchar(180) NOT NULL UNIQUE,
    active boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (id)
);

CREATE TABLE eomp.roles (
    role_code varchar(40) PRIMARY KEY,
    scope varchar(20) NOT NULL CHECK (scope IN ('PLATFORM', 'ORGANIZATION')),
    display_name varchar(80) NOT NULL,
    UNIQUE (role_code, scope)
);

CREATE TABLE eomp.permissions (
    permission_code varchar(80) PRIMARY KEY,
    description varchar(200) NOT NULL
);

CREATE TABLE eomp.role_permissions (
    role_code varchar(40) NOT NULL REFERENCES eomp.roles(role_code),
    permission_code varchar(80) NOT NULL REFERENCES eomp.permissions(permission_code),
    PRIMARY KEY (role_code, permission_code)
);

CREATE TABLE eomp.organization_members (
    id uuid PRIMARY KEY,
    organization_id uuid NOT NULL REFERENCES eomp.organizations(id),
    user_id uuid NOT NULL REFERENCES eomp.users(id),
    role_code varchar(40) NOT NULL REFERENCES eomp.roles(role_code),
    active boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (organization_id, user_id),
    UNIQUE (organization_id, id),
    CHECK (role_code <> 'SUPER_ADMIN')
);

CREATE TABLE eomp.platform_role_assignments (
    user_id uuid NOT NULL REFERENCES eomp.users(id),
    role_code varchar(40) NOT NULL REFERENCES eomp.roles(role_code),
    created_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, role_code),
    CHECK (role_code = 'SUPER_ADMIN')
);

CREATE TABLE eomp.invitations (
    id uuid PRIMARY KEY,
    organization_id uuid NOT NULL REFERENCES eomp.organizations(id),
    email varchar(320) NOT NULL,
    role_code varchar(40) NOT NULL REFERENCES eomp.roles(role_code),
    token_hash varchar(64) NOT NULL UNIQUE,
    expires_at timestamptz NOT NULL,
    accepted_at timestamptz,
    revoked_at timestamptz,
    created_by uuid NOT NULL REFERENCES eomp.users(id),
    created_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (organization_id, id)
);

CREATE TABLE eomp.assets (
    id uuid PRIMARY KEY,
    organization_id uuid NOT NULL REFERENCES eomp.organizations(id),
    asset_tag varchar(80) NOT NULL,
    name varchar(180) NOT NULL,
    category varchar(100),
    location varchar(180),
    status varchar(32) NOT NULL CHECK (status IN ('ACTIVE', 'UNDER_MAINTENANCE', 'INACTIVE', 'RETIRED')),
    condition varchar(32) NOT NULL CHECK (condition IN ('EXCELLENT', 'GOOD', 'FAIR', 'POOR', 'CRITICAL')),
    purchase_date date,
    warranty_expiration date,
    archived_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (organization_id, asset_tag),
    UNIQUE (organization_id, id),
    CHECK (warranty_expiration IS NULL OR purchase_date IS NULL OR warranty_expiration >= purchase_date)
);

CREATE TABLE eomp.maintenance_requests (
    id uuid PRIMARY KEY,
    organization_id uuid NOT NULL REFERENCES eomp.organizations(id),
    reporter_user_id uuid NOT NULL,
    asset_id uuid,
    title varchar(180) NOT NULL,
    description text NOT NULL,
    category varchar(100) NOT NULL,
    priority varchar(20) NOT NULL CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    status varchar(32) NOT NULL CHECK (status IN ('SUBMITTED', 'UNDER_REVIEW', 'APPROVED', 'REJECTED', 'IN_PROGRESS', 'RESOLVED', 'CLOSED')),
    rejection_reason text,
    resolution_notes text,
    version bigint NOT NULL DEFAULT 0,
    submitted_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (organization_id, id),
    FOREIGN KEY (organization_id, reporter_user_id)
        REFERENCES eomp.organization_members(organization_id, user_id),
    FOREIGN KEY (organization_id, asset_id)
        REFERENCES eomp.assets(organization_id, id)
);

CREATE TABLE eomp.maintenance_request_history (
    id uuid PRIMARY KEY,
    organization_id uuid NOT NULL,
    request_id uuid NOT NULL,
    actor_user_id uuid NOT NULL REFERENCES eomp.users(id),
    from_status varchar(32),
    to_status varchar(32) NOT NULL,
    reason text,
    created_at timestamptz NOT NULL DEFAULT now(),
    FOREIGN KEY (organization_id, request_id)
        REFERENCES eomp.maintenance_requests(organization_id, id)
);

CREATE TABLE eomp.maintenance_comments (
    id uuid PRIMARY KEY,
    organization_id uuid NOT NULL,
    request_id uuid NOT NULL,
    author_user_id uuid NOT NULL REFERENCES eomp.users(id),
    body text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    FOREIGN KEY (organization_id, request_id)
        REFERENCES eomp.maintenance_requests(organization_id, id)
);

CREATE TABLE eomp.work_orders (
    id uuid PRIMARY KEY,
    organization_id uuid NOT NULL REFERENCES eomp.organizations(id),
    request_id uuid NOT NULL,
    description text NOT NULL,
    priority varchar(20) NOT NULL CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    status varchar(32) NOT NULL CHECK (status IN ('OPEN', 'ASSIGNED', 'IN_PROGRESS', 'PENDING_VERIFICATION', 'COMPLETED', 'CANCELLED')),
    due_at timestamptz,
    completion_notes text,
    version bigint NOT NULL DEFAULT 0,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (organization_id, request_id),
    UNIQUE (organization_id, id),
    FOREIGN KEY (organization_id, request_id)
        REFERENCES eomp.maintenance_requests(organization_id, id)
);

CREATE TABLE eomp.work_order_assignments (
    id uuid PRIMARY KEY,
    organization_id uuid NOT NULL,
    work_order_id uuid NOT NULL,
    member_id uuid NOT NULL,
    assigned_by_user_id uuid NOT NULL REFERENCES eomp.users(id),
    active boolean NOT NULL DEFAULT true,
    assigned_at timestamptz NOT NULL DEFAULT now(),
    unassigned_at timestamptz,
    FOREIGN KEY (organization_id, work_order_id)
        REFERENCES eomp.work_orders(organization_id, id),
    FOREIGN KEY (organization_id, member_id)
        REFERENCES eomp.organization_members(organization_id, id)
);

CREATE UNIQUE INDEX uq_work_order_active_assignment
    ON eomp.work_order_assignments (organization_id, work_order_id, member_id)
    WHERE active;

CREATE TABLE eomp.work_order_history (
    id uuid PRIMARY KEY,
    organization_id uuid NOT NULL,
    work_order_id uuid NOT NULL,
    actor_user_id uuid NOT NULL REFERENCES eomp.users(id),
    from_status varchar(32),
    to_status varchar(32) NOT NULL,
    reason text,
    created_at timestamptz NOT NULL DEFAULT now(),
    FOREIGN KEY (organization_id, work_order_id)
        REFERENCES eomp.work_orders(organization_id, id)
);

CREATE TABLE eomp.refresh_tokens (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL REFERENCES eomp.users(id),
    token_hash varchar(64) NOT NULL UNIQUE,
    family_id uuid NOT NULL,
    expires_at timestamptz NOT NULL,
    rotated_at timestamptz,
    revoked_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX ix_refresh_tokens_family_id ON eomp.refresh_tokens (family_id);
CREATE INDEX ix_organization_members_user ON eomp.organization_members (user_id, active);
CREATE INDEX ix_assets_tenant_status ON eomp.assets (organization_id, status, updated_at DESC) WHERE archived_at IS NULL;
CREATE INDEX ix_maintenance_tenant_status ON eomp.maintenance_requests (organization_id, status, updated_at DESC);
CREATE INDEX ix_maintenance_reporter ON eomp.maintenance_requests (organization_id, reporter_user_id, updated_at DESC);
CREATE INDEX ix_work_orders_tenant_status ON eomp.work_orders (organization_id, status, updated_at DESC);
CREATE INDEX ix_work_order_assignment_member ON eomp.work_order_assignments (organization_id, member_id, active);

CREATE TABLE eomp.audit_logs (
    id uuid PRIMARY KEY,
    organization_id uuid REFERENCES eomp.organizations(id),
    actor_user_id uuid REFERENCES eomp.users(id),
    action varchar(100) NOT NULL,
    entity_type varchar(80) NOT NULL,
    entity_id uuid,
    metadata jsonb NOT NULL DEFAULT '{}'::jsonb,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX ix_audit_tenant_created ON eomp.audit_logs (organization_id, created_at DESC);

INSERT INTO eomp.roles (role_code, scope, display_name) VALUES
    ('SUPER_ADMIN', 'PLATFORM', 'Super Administrator'),
    ('ORG_ADMIN', 'ORGANIZATION', 'Organization Administrator'),
    ('OPERATIONS_MANAGER', 'ORGANIZATION', 'Operations Manager'),
    ('SUPERVISOR', 'ORGANIZATION', 'Supervisor'),
    ('TECHNICIAN', 'ORGANIZATION', 'Technician'),
    ('AUDITOR', 'ORGANIZATION', 'Auditor');

INSERT INTO eomp.permissions (permission_code, description) VALUES
    ('ORG_READ', 'Read organization profile and members'),
    ('ORG_MANAGE', 'Update organization profile'),
    ('MEMBER_MANAGE', 'Invite, change role, and deactivate members'),
    ('ASSET_READ', 'Read organization assets'),
    ('ASSET_WRITE', 'Create and update organization assets'),
    ('ASSET_ARCHIVE', 'Archive organization assets'),
    ('REQUEST_CREATE', 'Submit maintenance requests'),
    ('REQUEST_READ_ALL', 'Read all maintenance requests'),
    ('REQUEST_READ_OWN', 'Read own maintenance requests'),
    ('REQUEST_COMMENT', 'Comment on accessible maintenance requests'),
    ('REQUEST_REVIEW', 'Review and decide maintenance requests'),
    ('WORK_ORDER_READ_ALL', 'Read all work orders'),
    ('WORK_ORDER_READ_ASSIGNED', 'Read assigned work orders'),
    ('WORK_ORDER_MANAGE', 'Create, assign, and verify work orders'),
    ('WORK_ORDER_EXECUTE', 'Update assigned work orders'),
    ('REPORT_READ', 'Read operational reports'),
    ('AUDIT_READ', 'Read audit events'),
    ('PLATFORM_ORG_MANAGE', 'Manage organizations on the platform');

INSERT INTO eomp.role_permissions (role_code, permission_code)
SELECT 'ORG_ADMIN', permission_code FROM eomp.permissions
WHERE permission_code <> 'PLATFORM_ORG_MANAGE';

INSERT INTO eomp.role_permissions (role_code, permission_code) VALUES
    ('OPERATIONS_MANAGER', 'ORG_READ'),
    ('OPERATIONS_MANAGER', 'ASSET_READ'),
    ('OPERATIONS_MANAGER', 'ASSET_WRITE'),
    ('OPERATIONS_MANAGER', 'ASSET_ARCHIVE'),
    ('OPERATIONS_MANAGER', 'REQUEST_CREATE'),
    ('OPERATIONS_MANAGER', 'REQUEST_READ_ALL'),
    ('OPERATIONS_MANAGER', 'REQUEST_COMMENT'),
    ('OPERATIONS_MANAGER', 'REQUEST_REVIEW'),
    ('OPERATIONS_MANAGER', 'WORK_ORDER_READ_ALL'),
    ('OPERATIONS_MANAGER', 'WORK_ORDER_MANAGE'),
    ('OPERATIONS_MANAGER', 'WORK_ORDER_EXECUTE'),
    ('OPERATIONS_MANAGER', 'REPORT_READ'),
    ('OPERATIONS_MANAGER', 'AUDIT_READ'),
    ('SUPERVISOR', 'ORG_READ'),
    ('SUPERVISOR', 'ASSET_READ'),
    ('SUPERVISOR', 'REQUEST_CREATE'),
    ('SUPERVISOR', 'REQUEST_READ_ALL'),
    ('SUPERVISOR', 'REQUEST_COMMENT'),
    ('SUPERVISOR', 'REQUEST_REVIEW'),
    ('SUPERVISOR', 'WORK_ORDER_READ_ALL'),
    ('SUPERVISOR', 'WORK_ORDER_MANAGE'),
    ('SUPERVISOR', 'WORK_ORDER_EXECUTE'),
    ('TECHNICIAN', 'ORG_READ'),
    ('TECHNICIAN', 'ASSET_READ'),
    ('TECHNICIAN', 'REQUEST_CREATE'),
    ('TECHNICIAN', 'REQUEST_READ_OWN'),
    ('TECHNICIAN', 'REQUEST_COMMENT'),
    ('TECHNICIAN', 'WORK_ORDER_READ_ASSIGNED'),
    ('TECHNICIAN', 'WORK_ORDER_EXECUTE'),
    ('AUDITOR', 'ORG_READ'),
    ('AUDITOR', 'ASSET_READ'),
    ('AUDITOR', 'REQUEST_READ_ALL'),
    ('AUDITOR', 'WORK_ORDER_READ_ALL'),
    ('AUDITOR', 'REPORT_READ'),
    ('AUDITOR', 'AUDIT_READ'),
    ('SUPER_ADMIN', 'PLATFORM_ORG_MANAGE');
