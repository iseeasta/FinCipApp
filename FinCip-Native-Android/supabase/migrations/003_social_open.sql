-- Open social: users are signed in automatically with Supabase ANONYMOUS auth (no email, no setup for them).
-- 1) In Supabase: Authentication -> Sign In / Providers -> enable "Allow anonymous sign-ins".
-- 2) Run this file in the SQL Editor after 002_social.sql. Safe to re-run.
-- Two people picking the same @handle no longer breaks: the second one gets a numeric suffix.

create or replace function public.ensure_social(p_handle text, p_name text, p_avatar jsonb, p_level int, p_signature jsonb)
returns text language plpgsql security definer set search_path = public as $$
declare t text; h text; n int := 0; base text;
begin
  if auth.uid() is null then raise exception 'not signed in'; end if;
  base := left(regexp_replace(lower(coalesce(p_handle, '')), '[^a-z0-9_.]', '', 'g'), 20);
  if length(base) < 3 then base := base || '_fc'; end if;
  select handle into h from public.social_profiles where user_id = auth.uid();
  if h is null then
    h := base;
    while exists (select 1 from public.social_profiles where handle = h) loop n := n + 1; h := base || n::text; end loop;
    insert into public.social_profiles (user_id, handle, display_name, avatar, level, signature, updated_at)
    values (auth.uid(), h, left(coalesce(nullif(trim(p_name), ''), 'FinCip user'), 60), coalesce(p_avatar, '{}'), coalesce(p_level, 1), coalesce(p_signature, '{}'), now());
  else
    update public.social_profiles set display_name = left(coalesce(nullif(trim(p_name), ''), 'FinCip user'), 60), avatar = coalesce(p_avatar, '{}'),
      level = coalesce(p_level, 1), signature = coalesce(p_signature, '{}'), updated_at = now() where user_id = auth.uid();
  end if;
  insert into public.social_qr (user_id) values (auth.uid()) on conflict do nothing;
  select token into t from public.social_qr where user_id = auth.uid();
  return t;
end $$;
grant execute on function public.ensure_social(text, text, jsonb, int, jsonb) to authenticated;
