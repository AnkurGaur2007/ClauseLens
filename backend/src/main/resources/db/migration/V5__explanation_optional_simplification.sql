-- Explanations may be withheld when the preservation check fails, so the simplified text is optional.
alter table clause_explanation
    alter column simplified_text drop not null;
