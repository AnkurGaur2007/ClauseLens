-- Segmentation metadata. V1's clause table already stores text, offsets, hierarchy, page and
-- sequence; prompt 3 adds the classification used by the outline UI and later scoring.
alter table clause add column clause_type varchar(20) not null default 'UNCLASSIFIED';
alter table clause add column depth integer not null default 0;
alter table clause add column flags jsonb not null default '[]'::jsonb;

alter table clause
    add constraint clause_clause_type_check check (clause_type in
        ('NUMBERED', 'HEADING', 'PARAGRAPH', 'SENTENCE', 'UNCLASSIFIED'));
alter table clause add constraint clause_depth_check check (depth >= 0);

create index ix_clause_document_type on clause (document_id, clause_type);
