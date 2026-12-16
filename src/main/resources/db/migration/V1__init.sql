-- Source: docs/architecture.md section 4. Do not edit after release; add V2 instead.
CREATE TABLE organization (
  id varchar(32) PRIMARY KEY,
  name varchar(120) NOT NULL UNIQUE
);
CREATE TABLE staff (
  id varchar(32) PRIMARY KEY,
  organization_id varchar(32) NOT NULL REFERENCES organization,
  name varchar(120) NOT NULL,
  role varchar(20) NOT NULL CHECK (role IN ('CASE_WORKER','PROGRAM_MANAGER','FINANCE_STAFF')),
  UNIQUE (organization_id, id)
);
CREATE TABLE participant (
  id varchar(32) PRIMARY KEY,
  organization_id varchar(32) NOT NULL REFERENCES organization,
  name varchar(120) NOT NULL,
  UNIQUE (organization_id, id)
);
CREATE TABLE fund (
  id varchar(32) PRIMARY KEY,
  organization_id varchar(32) NOT NULL REFERENCES organization,
  name varchar(120) NOT NULL,
  allocated_amount numeric NOT NULL,
  committed_amount numeric NOT NULL DEFAULT 0,
  paid_amount numeric NOT NULL DEFAULT 0,
  UNIQUE (organization_id, id),
  UNIQUE (organization_id, name),
  CHECK (allocated_amount > 0 AND allocated_amount <= 999999999999.99),
  CHECK (committed_amount >= 0 AND paid_amount >= 0),
  CHECK (committed_amount + paid_amount <= allocated_amount),
  CHECK (allocated_amount = round(allocated_amount, 2)
     AND committed_amount = round(committed_amount, 2)
     AND paid_amount = round(paid_amount, 2))
);
CREATE TABLE assistance_request (
  id uuid PRIMARY KEY,
  organization_id varchar(32) NOT NULL,
  participant_id varchar(32) NOT NULL,
  fund_id varchar(32) NOT NULL,
  purpose varchar(500) NOT NULL CHECK (length(btrim(purpose)) > 0),
  amount numeric NOT NULL CHECK (amount > 0 AND amount <= 999999999999.99 AND amount = round(amount, 2)),
  status varchar(10) NOT NULL CHECK (status IN ('PENDING','APPROVED','REJECTED','PAID')),
  idempotency_key varchar(64) NOT NULL,
  created_by varchar(32) NOT NULL,
  created_at timestamptz NOT NULL,
  decided_by varchar(32),
  decided_at timestamptz,
  paid_by varchar(32),
  paid_at timestamptz,
  UNIQUE (organization_id, created_by, idempotency_key),
  UNIQUE (organization_id, id, fund_id),
  FOREIGN KEY (organization_id, participant_id) REFERENCES participant (organization_id, id),
  FOREIGN KEY (organization_id, fund_id) REFERENCES fund (organization_id, id),
  FOREIGN KEY (organization_id, created_by) REFERENCES staff (organization_id, id),
  FOREIGN KEY (organization_id, decided_by) REFERENCES staff (organization_id, id),
  FOREIGN KEY (organization_id, paid_by) REFERENCES staff (organization_id, id),
  CHECK ((status = 'PENDING') = (decided_by IS NULL)),
  CHECK ((decided_by IS NULL) = (decided_at IS NULL)),
  CHECK ((status = 'PAID') = (paid_by IS NOT NULL)),
  CHECK ((paid_by IS NULL) = (paid_at IS NULL))
);
CREATE INDEX assistance_request_list ON assistance_request (organization_id, status, created_at DESC);
CREATE TABLE fund_ledger (
  id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  organization_id varchar(32) NOT NULL,
  fund_id varchar(32) NOT NULL,
  request_id uuid,
  entry_type varchar(12) NOT NULL CHECK (entry_type IN ('OPENING_PAID','RESERVATION','PAYMENT')),
  amount numeric NOT NULL CHECK (amount > 0 AND amount = round(amount, 2)),
  actor_staff_id varchar(32),
  created_at timestamptz NOT NULL,
  UNIQUE (request_id, entry_type),
  CHECK ((entry_type = 'OPENING_PAID') = (request_id IS NULL)),
  CHECK ((entry_type = 'OPENING_PAID') = (actor_staff_id IS NULL)),
  FOREIGN KEY (organization_id, fund_id) REFERENCES fund (organization_id, id),
  FOREIGN KEY (organization_id, request_id, fund_id) REFERENCES assistance_request (organization_id, id, fund_id),
  FOREIGN KEY (organization_id, actor_staff_id) REFERENCES staff (organization_id, id)
);
CREATE UNIQUE INDEX one_opening_entry ON fund_ledger (fund_id) WHERE entry_type = 'OPENING_PAID';
