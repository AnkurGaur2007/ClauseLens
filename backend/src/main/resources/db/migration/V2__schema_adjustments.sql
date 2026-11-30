-- Schema adjustments for prompt 2 ("finish the foundation").
--
-- V1 is immutable: every change below is additive or a widened constraint, so existing rows
-- (and later prompts) keep working. See docs/DECISIONS.md for the reasoning behind each change.

-- ---------------------------------------------------------------------------
-- document: distinguish "not started" from "extracted" / "segmented", and rename
-- the pasted-text source value to the contract's PASTED.
-- ---------------------------------------------------------------------------
alter table document drop constraint document_status_check;
alter table document
    add constraint document_status_check check (processing_status in
        ('UPLOADED', 'EXTRACTING', 'EXTRACTED', 'SEGMENTING', 'SEGMENTED', 'ANALYZING', 'COMPLETED', 'FAILED'));

alter table document drop constraint document_source_type_check;
alter table document drop constraint document_storage_check;
update document set source_type = 'PASTED' where source_type = 'TEXT';
alter table document
    add constraint document_source_type_check check (source_type in ('FILE', 'PASTED'));
-- storage_path is NULL for PASTED documents (their text lives in document_text) and required for
-- uploaded files. The column was already nullable in V1; the check is what enforces the pairing.
alter table document
    add constraint document_storage_check check (
        (source_type = 'PASTED' and storage_path is null)
            or (source_type = 'FILE' and storage_path is not null));

-- ---------------------------------------------------------------------------
-- app_user: role, so later prompts can add admin-only reference-data screens.
-- ---------------------------------------------------------------------------
alter table app_user add column role varchar(10) not null default 'USER';
alter table app_user add constraint app_user_role_check check (role in ('USER', 'ADMIN'));

-- ---------------------------------------------------------------------------
-- clause_analysis: heading-only or otherwise unscorable clauses, confidence flag,
-- exactly three complexity categories.
-- ---------------------------------------------------------------------------
alter table clause_analysis alter column complexity_score drop not null;
alter table clause_analysis alter column complexity_category drop not null;

alter table clause_analysis drop constraint clause_analysis_score_check;
alter table clause_analysis
    add constraint clause_analysis_score_check check (
        complexity_score is null or (complexity_score >= 0 and complexity_score <= 100));

alter table clause_analysis drop constraint clause_analysis_category_check;
alter table clause_analysis
    add constraint clause_analysis_category_check check (
        complexity_category is null or complexity_category in ('LOW', 'MODERATE', 'HIGH'));

alter table clause_analysis add column score_unavailable_reason varchar(200);
alter table clause_analysis add column low_confidence boolean not null default false;

-- A clause is either scored (score + category) or unscored (both null) with a reason.
alter table clause_analysis
    add constraint clause_analysis_unscored_reason_check check (
        (complexity_score is null and complexity_category is null and score_unavailable_reason is not null)
            or (complexity_score is not null and complexity_category is not null));

-- warnings stays jsonb; the API writes typed objects:
--   [{"type":"LONG_SENTENCE","message":"...","startOffset":0,"endOffset":42}]
comment on column clause_analysis.warnings is
    'Typed warnings: [{"type": string, "message": string, "startOffset"?: int, "endOffset"?: int}]';

-- ---------------------------------------------------------------------------
-- analysis_run: failure detail and a record of which NLP backend produced the run.
-- ---------------------------------------------------------------------------
alter table analysis_run add column error_message varchar(1000);
alter table analysis_run add column nlp_backend varchar(40);
