-- PostgreSQL/Supabase only. Private module data is accessed through authorized Java APIs.
-- No direct anonymous/authenticated Data API access is required for this module.
alter table public.pf_reviews enable row level security;
revoke all on table public.pf_reviews from public, anon, authenticated;
alter table public.pf_reports enable row level security;
revoke all on table public.pf_reports from public, anon, authenticated;
alter table public.pf_evidence enable row level security;
revoke all on table public.pf_evidence from public, anon, authenticated;
alter table public.pf_account_status enable row level security;
revoke all on table public.pf_account_status from public, anon, authenticated;
alter table public.pf_notices enable row level security;
revoke all on table public.pf_notices from public, anon, authenticated;
