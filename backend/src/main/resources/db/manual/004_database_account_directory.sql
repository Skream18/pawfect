-- Manual migration. Requires the existing populated public.auth_user_accounts table.
-- Legacy rows preserve booking/review identities; they are not registered login accounts.
begin;
create table if not exists pf_account_directory (
 id varchar(255) primary key,
 name varchar(255) not null,
 role varchar(255) not null check (role in ('OWNER','SITTER','ADMIN')),
 email varchar(255)
);
insert into pf_account_directory(id,name,role) values
('mei','Mei Lam','OWNER'),
('kit','Kit Wong','OWNER'),
('ada','Ada Cheung','OWNER'),
('revan','Revan','OWNER'),
('lin','Lin','OWNER'),
('shahmeer','Shahmeer','SITTER'),
('wing','Wing Chan','SITTER'),
('daniel','Daniel Ho','SITTER'),
('omar','Omar Siddiqui','SITTER'),
('grace','Grace Leung','SITTER'),
('priya','Priya Nair','SITTER'),
('hana','Hana Sato','SITTER'),
('ivy','Ivy Tsang','SITTER'),
('tom','Tom Fung','SITTER'),
('joe','Joe Lau','SITTER'),
('lena','Lena Kwok','SITTER'),
('ravi','Ravi Menon','SITTER'),
('sam','Sam Yip','ADMIN')
on conflict(id) do nothing;
insert into pf_account_directory(id,name,role)
select distinct owner_id,owner_id,'OWNER' from bookings on conflict(id) do nothing;
insert into pf_account_directory(id,name,role)
select distinct sitter_id,sitter_id,'SITTER' from bookings on conflict(id) do nothing;
create or replace view pf_directory_accounts with (security_invoker=true) as
select id,coalesce(nullif(display_name,''),id) as name,role,email from auth_user_accounts
union all
select legacy.id,legacy.name,legacy.role,legacy.email from pf_account_directory legacy
where not exists (select 1 from auth_user_accounts registered where registered.id=legacy.id);
alter table pf_account_directory enable row level security;
revoke all on pf_account_directory from public,anon,authenticated;
revoke all on pf_directory_accounts from public,anon,authenticated;
commit;
