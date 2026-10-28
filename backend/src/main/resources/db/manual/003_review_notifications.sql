-- Run manually after 001 and 002, never through application startup.
-- Existing report notices and historical email eligibility remain unchanged.
begin;
alter table pf_notices alter column report_id drop not null;
alter table pf_notices add column if not exists review_id varchar(255);
alter table pf_notices add constraint pf_notice_review foreign key (review_id) references pf_reviews(id);
alter table pf_notices add constraint pf_notice_one_source check (
    (report_id is not null and review_id is null) or (report_id is null and review_id is not null)
);
create unique index if not exists pf_notice_review_recipient on pf_notices(review_id,user_id);
commit;
