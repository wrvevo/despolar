CREATE TABLE IF NOT EXISTS accounts (
  id BIGSERIAL PRIMARY KEY,
  username VARCHAR(30) NOT NULL UNIQUE,
  imported_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE TABLE IF NOT EXISTS profiles (
  id BIGSERIAL PRIMARY KEY,
  account_id BIGINT NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
  username VARCHAR(30) NOT NULL,
  follows BOOLEAN NOT NULL DEFAULT FALSE,
  followed_by BOOLEAN NOT NULL DEFAULT FALSE,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  status VARCHAR(24) NOT NULL,
  attempts INTEGER NOT NULL DEFAULT 0,
  last_error TEXT,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  UNIQUE(account_id,username)
);
CREATE INDEX IF NOT EXISTS idx_profiles_queue ON profiles(account_id,active,status);
CREATE TABLE IF NOT EXISTS imports (
  id BIGSERIAL PRIMARY KEY,
  account_id BIGINT NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
  filename TEXT NOT NULL,
  follower_count INTEGER NOT NULL,
  following_count INTEGER NOT NULL,
  imported_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE TABLE IF NOT EXISTS operations (
  id BIGSERIAL PRIMARY KEY,
  account_id BIGINT NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
  mode VARCHAR(20) NOT NULL,
  targets VARCHAR(20) NOT NULL,
  requested INTEGER NOT NULL,
  processed INTEGER NOT NULL DEFAULT 0,
  removed INTEGER NOT NULL DEFAULT 0,
  status VARCHAR(24) NOT NULL DEFAULT 'QUEUED',
  pause_requested BOOLEAN NOT NULL DEFAULT FALSE,
  message TEXT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  finished_at TIMESTAMPTZ
);
CREATE TABLE IF NOT EXISTS operation_items (
  operation_id BIGINT NOT NULL REFERENCES operations(id) ON DELETE CASCADE,
  username VARCHAR(30) NOT NULL,
  status VARCHAR(24) NOT NULL DEFAULT 'QUEUED',
  pause_requested BOOLEAN NOT NULL DEFAULT FALSE,
  message TEXT,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  PRIMARY KEY(operation_id,username)
);
CREATE TABLE IF NOT EXISTS events (
  id BIGSERIAL PRIMARY KEY,
  account_id BIGINT NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
  operation_id BIGINT REFERENCES operations(id),
  username VARCHAR(30),
  action VARCHAR(40) NOT NULL,
  details TEXT,
  occurred_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_events_account ON events(account_id,occurred_at DESC);

-- Proteção conservadora para ações locais do Instagram (v2).
-- CREATE IF NOT EXISTS preserva todas as contas e operações existentes.
CREATE TABLE IF NOT EXISTS safety_settings (
  account_id BIGINT PRIMARY KEY REFERENCES accounts(id) ON DELETE CASCADE,
  max_per_day INTEGER NOT NULL DEFAULT 10 CHECK (max_per_day BETWEEN 1 AND 20),
  max_per_hour INTEGER NOT NULL DEFAULT 3 CHECK (max_per_hour BETWEEN 1 AND 5),
  min_gap_seconds INTEGER NOT NULL DEFAULT 900 CHECK (min_gap_seconds BETWEEN 300 AND 3600),
  start_hour INTEGER NOT NULL DEFAULT 9 CHECK (start_hour BETWEEN 0 AND 22),
  end_hour INTEGER NOT NULL DEFAULT 21 CHECK (end_hour BETWEEN 1 AND 24),
  hold_since TIMESTAMPTZ,
  hold_reason VARCHAR(500),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  CHECK (end_hour > start_hour)
);
CREATE TABLE IF NOT EXISTS safety_attempts (
  id BIGSERIAL PRIMARY KEY,
  account_id BIGINT NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
  operation_id BIGINT NOT NULL REFERENCES operations(id) ON DELETE CASCADE,
  username VARCHAR(30) NOT NULL,
  attempted_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  UNIQUE (operation_id,username)
);
CREATE INDEX IF NOT EXISTS idx_safety_attempts_account_time
  ON safety_attempts (account_id,attempted_at DESC);

-- v3: análise textual de polarização (não infere ideologia ou filiação de pessoas).
CREATE TABLE IF NOT EXISTS content_assessments (
  account_id BIGINT NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
  username VARCHAR(30) NOT NULL,
  score SMALLINT NOT NULL CHECK(score BETWEEN 0 AND 100),
  sample_count SMALLINT NOT NULL CHECK(sample_count BETWEEN 1 AND 20),
  political_count SMALLINT NOT NULL DEFAULT 0 CHECK(political_count BETWEEN 0 AND 20),
  confidence VARCHAR(20) NOT NULL,
  signals TEXT NOT NULL,
  approved_for_review BOOLEAN NOT NULL DEFAULT FALSE,
  analyzed_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  PRIMARY KEY(account_id,username),
  FOREIGN KEY(account_id,username) REFERENCES profiles(account_id,username) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_content_assessments_score ON content_assessments(account_id,score DESC);
ALTER TABLE operations ADD COLUMN IF NOT EXISTS min_polarization SMALLINT CHECK(min_polarization BETWEEN 0 AND 100);

ALTER TABLE content_assessments ADD COLUMN IF NOT EXISTS political_count SMALLINT NOT NULL DEFAULT 0;


-- v4: histórico temporal imutável por perfil. Preserva a pontuação atual da v3.
CREATE TABLE IF NOT EXISTS content_assessment_history (
  id BIGSERIAL PRIMARY KEY,
  account_id BIGINT NOT NULL,
  username VARCHAR(30) NOT NULL,
  score SMALLINT NOT NULL CHECK (score BETWEEN 0 AND 100),
  sample_count SMALLINT NOT NULL CHECK (sample_count BETWEEN 1 AND 20),
  political_count SMALLINT NOT NULL DEFAULT 0 CHECK (political_count BETWEEN 0 AND 20),
  confidence VARCHAR(20) NOT NULL,
  signals TEXT NOT NULL,
  sample_fingerprint CHAR(64),
  method_version VARCHAR(32) NOT NULL DEFAULT 'heuristic-v0.1',
  source VARCHAR(20) NOT NULL DEFAULT 'MANUAL',
  recorded_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  FOREIGN KEY (account_id,username) REFERENCES profiles(account_id,username) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_content_history_profile_date
  ON content_assessment_history(account_id,username,recorded_at DESC,id DESC);
-- Migração não destrutiva: para cada perfil com avaliação v3 e sem histórico,
-- guardar a avaliação antiga como primeiro marco, uma única vez.
INSERT INTO content_assessment_history(
  account_id,username,score,sample_count,political_count,confidence,signals,
  sample_fingerprint,method_version,source,recorded_at)
SELECT a.account_id,a.username,a.score,a.sample_count,a.political_count,a.confidence,a.signals,
       NULL,'heuristic-v0.1','MIGRATED',a.analyzed_at
FROM content_assessments a
WHERE NOT EXISTS (
  SELECT 1 FROM content_assessment_history h
  WHERE h.account_id=a.account_id AND h.username=a.username
);


-- v4.1: rastreamento separado de Stories e posts; sem armazenar imagens nem texto original.
ALTER TABLE content_assessment_history ADD COLUMN IF NOT EXISTS story_count SMALLINT NOT NULL DEFAULT 0;
ALTER TABLE content_assessment_history ADD COLUMN IF NOT EXISTS post_count SMALLINT NOT NULL DEFAULT 0;
ALTER TABLE content_assessment_history ADD COLUMN IF NOT EXISTS story_score SMALLINT;
ALTER TABLE content_assessment_history ADD COLUMN IF NOT EXISTS post_score SMALLINT;
ALTER TABLE content_assessment_history ADD COLUMN IF NOT EXISTS source_details VARCHAR(40) NOT NULL DEFAULT 'TEXT';
ALTER TABLE content_assessments ADD COLUMN IF NOT EXISTS story_count SMALLINT NOT NULL DEFAULT 0;
ALTER TABLE content_assessments ADD COLUMN IF NOT EXISTS post_count SMALLINT NOT NULL DEFAULT 0;
ALTER TABLE content_assessments ADD COLUMN IF NOT EXISTS story_score SMALLINT;
ALTER TABLE content_assessments ADD COLUMN IF NOT EXISTS post_score SMALLINT;
-- Registros migrados da v3 tinham apenas postagens manuais.
UPDATE content_assessment_history SET post_count=sample_count WHERE source='MIGRATED' AND story_count=0 AND post_count=0;
UPDATE content_assessments SET post_count=sample_count WHERE story_count=0 AND post_count=0;


-- v4.2: registro de checagem manual por afirmação específica, com trilha de auditoria.
-- A flag NÃO infere caráter, ideologia ou intenção do autor.
CREATE TABLE IF NOT EXISTS fact_checks (
 id BIGSERIAL PRIMARY KEY,
 account_id BIGINT NOT NULL,
 username VARCHAR(30) NOT NULL,
 claim_text VARCHAR(1500) NOT NULL,
 content_type VARCHAR(12) NOT NULL CHECK (content_type IN ('POST','STORY','OTHER')),
 content_url VARCHAR(1200),
 evidence_url VARCHAR(1200),
 verdict VARCHAR(24) NOT NULL CHECK (verdict IN ('UNVERIFIED','DISPUTED','FALSE_VERIFIED','TRUE_VERIFIED','CORRECTED')),
 note VARCHAR(1500) NOT NULL DEFAULT '',
 reviewer VARCHAR(80) NOT NULL DEFAULT 'Usuário local',
 created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
 reviewed_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
 FOREIGN KEY (account_id,username) REFERENCES profiles(account_id,username) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_factchecks_account_user ON fact_checks(account_id,username,reviewed_at DESC);
CREATE TABLE IF NOT EXISTS fact_check_audit (
 id BIGSERIAL PRIMARY KEY,
 fact_check_id BIGINT NOT NULL REFERENCES fact_checks(id) ON DELETE CASCADE,
 old_verdict VARCHAR(24),
 new_verdict VARCHAR(24) NOT NULL,
 changed_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
 note VARCHAR(1500) NOT NULL DEFAULT ''
);


-- v7: monitoramento a cada 4 horas por conta, sem salvar posts, Stories ou OCR bruto.
CREATE TABLE IF NOT EXISTS monitor_settings (
 account_id BIGINT PRIMARY KEY REFERENCES accounts(id) ON DELETE CASCADE,
 enabled BOOLEAN NOT NULL DEFAULT FALSE,
 updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE TABLE IF NOT EXISTS monitor_evidence (
 id BIGSERIAL PRIMARY KEY,
 account_id BIGINT NOT NULL,
 username VARCHAR(30) NOT NULL,
 kind VARCHAR(10) NOT NULL CHECK(kind IN ('POST','STORY')),
 fingerprint CHAR(64) NOT NULL,
 score SMALLINT NOT NULL CHECK(score BETWEEN 0 AND 100),
 political_topics SMALLINT NOT NULL DEFAULT 0,
 signal_count SMALLINT NOT NULL DEFAULT 0,
 created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
 UNIQUE(account_id,username,fingerprint),
 FOREIGN KEY(account_id,username) REFERENCES profiles(account_id,username) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_monitor_evidence_time ON monitor_evidence(account_id,username,created_at DESC);
CREATE TABLE IF NOT EXISTS monitor_runs (
 id BIGSERIAL PRIMARY KEY,
 account_id BIGINT NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
 bucket_at TIMESTAMPTZ NOT NULL,
 started_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
 window_from TIMESTAMPTZ NOT NULL,
 finished_at TIMESTAMPTZ,
 status VARCHAR(20) NOT NULL DEFAULT 'RUNNING',
 profiles_scanned INT NOT NULL DEFAULT 0,
 UNIQUE(account_id,bucket_at)
);
CREATE TABLE IF NOT EXISTS monitor_snapshots (
 id BIGSERIAL PRIMARY KEY,
 run_id BIGINT NOT NULL REFERENCES monitor_runs(id) ON DELETE CASCADE,
 account_id BIGINT NOT NULL,
 username VARCHAR(30) NOT NULL,
 score SMALLINT CHECK(score BETWEEN 0 AND 100),
 sample_count INTEGER NOT NULL DEFAULT 0,
 post_count INTEGER NOT NULL DEFAULT 0,
 story_count INTEGER NOT NULL DEFAULT 0,
 coverage VARCHAR(30) NOT NULL,
 trend VARCHAR(24) NOT NULL,
 delta INT,
 verified_false_claims INT NOT NULL DEFAULT 0,
 created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
 UNIQUE(run_id,username),
 FOREIGN KEY(account_id,username) REFERENCES profiles(account_id,username) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_monitor_profile_history ON monitor_snapshots(account_id,username,id DESC);

-- v7.1: provenance of scoring (no prompts or raw texts).
ALTER TABLE monitor_evidence ADD COLUMN IF NOT EXISTS method VARCHAR(24) NOT NULL DEFAULT 'HEURISTIC';
