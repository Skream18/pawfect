-- Additive module migration. Review on a disposable database before applying to shared Supabase.
-- Existing booking records and legacy review flags are not modified.

create table if not exists pf_reviews (
    id varchar(255) primary key,
    booking_id varchar(255) not null unique,
    owner_id varchar(255) not null,
    sitter_id varchar(255) not null,
    rating integer not null,
    comment varchar(3000),
    created_at timestamp(6) with time zone not null,
    removed_at timestamp(6) with time zone,
    removed_by varchar(255),
    constraint pf_review_rating check (rating between 1 and 5),
    constraint pf_review_booking foreign key (booking_id) references bookings(id)
);

create table if not exists pf_reports (
    id varchar(255) primary key,
    reporter_id varchar(255) not null,
    reported_user_id varchar(255) not null,
    review_id varchar(255),
    review_text varchar(3000),
    rating integer,
    reason varchar(255) not null,
    details varchar(3000) not null,
    status varchar(255) not null,
    resolution varchar(255),
    decision varchar(2000),
    resolved_by varchar(255),
    review_removed boolean not null,
    created_at timestamp(6) with time zone not null,
    resolved_at timestamp(6) with time zone,
    open_key varchar(255) unique
);

create table if not exists pf_evidence (
    id varchar(255) primary key,
    report_id varchar(255) not null,
    name varchar(200) not null,
    type varchar(255) not null,
    size integer not null,
    content bytea not null,
    constraint pf_evidence_report foreign key (report_id) references pf_reports(id),
    constraint pf_evidence_size check (size between 1 and 524288)
);

create table if not exists pf_account_status (
    id varchar(255) primary key,
    suspended boolean not null
);

create table if not exists pf_notices (
    id varchar(255) primary key,
    user_id varchar(255) not null,
    report_id varchar(255) not null,
    text varchar(5000) not null,
    created_at timestamp(6) with time zone not null,
    email_status varchar(255) not null,
    attempts integer not null,
    next_attempt_at timestamp(6) with time zone,
    last_error varchar(300),
    constraint pf_notice_report foreign key (report_id) references pf_reports(id)
);

create index if not exists pf_reviews_sitter on pf_reviews(sitter_id, removed_at);
create index if not exists pf_reports_status on pf_reports(status, created_at);
create index if not exists pf_evidence_report_idx on pf_evidence(report_id);
create index if not exists pf_notices_user on pf_notices(user_id, created_at);
