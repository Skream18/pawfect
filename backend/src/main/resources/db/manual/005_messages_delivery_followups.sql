-- Manual transactional migration; stop the old application before applying.
-- Retain pf_notices untouched as the legacy audit source. No message is re-emailed.
begin;
create table if not exists pf_messages (
 id varchar(255) primary key,user_id varchar(255) not null,sender_user_id varchar(255),
 report_id varchar(255) references pf_reports(id),review_id varchar(255) references pf_reviews(id),
 text varchar(5000) not null,created_at timestamp(6) with time zone not null,
 constraint pf_message_source check ((report_id is null) <> (review_id is null))
);
create table if not exists pf_email_jobs (
 id varchar(255) primary key,message_id varchar(255) not null references pf_messages(id),
 user_id varchar(255) not null,subject varchar(255) not null,status varchar(255) not null,
 attempts integer not null,next_attempt_at timestamp(6) with time zone,last_error varchar(300),
 unique(message_id,user_id)
);
create table if not exists pf_message_reads (
 id varchar(255) primary key,message_id varchar(255) not null references pf_messages(id),
 user_id varchar(255) not null,read_at timestamp(6) with time zone not null,unique(message_id,user_id)
);
create table if not exists pf_report_followups (
 id varchar(255) primary key,report_id varchar(255) not null references pf_reports(id),
 author_id varchar(255) not null,request_hash varchar(64) not null,text varchar(3000) not null,created_at timestamp(6) with time zone not null
);
alter table pf_evidence add column if not exists followup_id varchar(255) references pf_report_followups(id);
insert into pf_messages(id,user_id,sender_user_id,report_id,review_id,text,created_at)
select n.id,n.user_id,r.owner_id,n.report_id,n.review_id,n.text,n.created_at
from pf_notices n left join pf_reviews r on r.id=n.review_id on conflict(id) do nothing;
insert into pf_email_jobs(id,message_id,user_id,subject,status,attempts,next_attempt_at,last_error)
select id,id,user_id,case when review_id is not null then 'Pawfect - you received a new review'
 when id like 'v2:submitted:%' then 'Pawfect report received - investigation pending'
 else 'Pawfect report investigation outcome' end,email_status,attempts,next_attempt_at,last_error
from pf_notices on conflict(id) do nothing;
create index if not exists pf_messages_recipient on pf_messages(user_id,created_at desc);
create index if not exists pf_messages_sender on pf_messages(sender_user_id,created_at desc);
create index if not exists pf_email_jobs_due on pf_email_jobs(status,next_attempt_at,id);
create index if not exists pf_message_reads_user on pf_message_reads(user_id);
create index if not exists pf_followups_report on pf_report_followups(report_id,created_at,id);
create index if not exists pf_evidence_followup on pf_evidence(followup_id);
create index if not exists pf_reports_reporter_status on pf_reports(reporter_id,status,created_at desc);
create index if not exists pf_reports_target_status on pf_reports(reported_user_id,status,created_at desc);
alter table pf_messages enable row level security;
alter table pf_email_jobs enable row level security;
alter table pf_message_reads enable row level security;
alter table pf_report_followups enable row level security;
revoke all on pf_messages,pf_email_jobs,pf_message_reads,pf_report_followups from public,anon,authenticated;
commit;
