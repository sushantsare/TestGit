-- Fix: a variable named "blocked" clashed with the blocks.blocked column (every new chat failed).
create or replace function public.open_direct_chat(other uuid) returns uuid language plpgsql security definer set search_path = public as $$
declare me uuid := auth.uid(); k text; cid uuid; is_blocked boolean;
begin
  if me is null or other is null or other = me then raise exception 'BAD_USER'; end if;
  select exists(select 1 from blocks b where b.blocker = other and b.blocked = me) into is_blocked;
  if is_blocked then raise exception 'BLOCKED'; end if;
  k := least(me::text, other::text) || ':' || greatest(me::text, other::text);
  select id into cid from chats where direct_key = k;
  if cid is null then
    insert into chats(kind, created_by, direct_key) values ('direct', me, k) returning id into cid;
    insert into chat_members(chat_id, user_id, role, state) values (cid, me, 'admin', 'accepted');
    -- the other person sees it as a message request until they accept (unless they already talk to me elsewhere)
    insert into chat_members(chat_id, user_id, role, state) values (cid, other, 'admin',
      case when exists(
        select 1 from chat_members a join chat_members b on a.chat_id = b.chat_id
        where a.user_id = me and b.user_id = other and a.state = 'accepted' and b.state = 'accepted'
      ) then 'accepted' else 'request' end);
  end if;
  return cid;
end $$;

