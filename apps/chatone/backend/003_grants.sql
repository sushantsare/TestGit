-- The project was created with "auto-grant" off, so tables get no access for the app's signed-in role by default.
-- Signed-in users (role "authenticated") get table access here; row-level security (001_schema.sql) still
-- decides which rows each user can read or change. The "anon" role (not signed in) gets nothing.
grant usage on schema public to authenticated;
grant select, insert, update, delete on public.profiles, public.chats, public.chat_members, public.messages,
  public.reactions, public.blocks, public.join_requests to authenticated;
grant execute on function public.open_direct_chat(uuid), public.accept_request(uuid), public.create_group(text, uuid[]),
  public.add_members(uuid, uuid[]), public.set_member_role(uuid, uuid, text), public.request_join(text),
  public.reset_invite(uuid), public.is_member(uuid), public.is_admin(uuid) to authenticated;

-- the push edge function (server role) reads messages and members and clears dead push tokens
grant usage on schema public to service_role;
grant select on public.messages, public.chat_members to service_role;
grant select, update on public.profiles to service_role;
