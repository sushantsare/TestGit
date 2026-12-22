-- ChatOne backend schema (Supabase Free, project ap-south-1). Apply once in the SQL editor.
-- Message bodies are end-to-end encrypted on the phone: the server only ever stores ciphertext.

create extension if not exists citext with schema extensions;
create extension if not exists pgcrypto with schema extensions;

-- ---------- profiles ----------
create table if not exists public.profiles (
  id uuid primary key references auth.users(id) on delete cascade,
  username extensions.citext unique not null check (username ~ '^[a-z0-9_.]{3,24}$'),
  display_name text not null check (char_length(display_name) between 1 and 40),
  bio text check (char_length(bio) <= 140),
  avatar_path text,
  hidden_from_search boolean not null default false,
  username_changed_at timestamptz not null default now(),
  public_key text,                      -- Tink hybrid public keyset (base64), one device per account
  device_id text,                       -- the one signed-in phone; a new sign-in replaces it
  fcm_token text,
  last_seen timestamptz not null default now(),
  created_at timestamptz not null default now()
);
alter table public.profiles enable row level security;
create policy "profiles readable by signed-in users" on public.profiles for select to authenticated using (true);
create policy "insert own profile" on public.profiles for insert to authenticated with check (id = auth.uid());
create policy "update own profile" on public.profiles for update to authenticated using (id = auth.uid()) with check (id = auth.uid());

-- username can change once every 30 days
create or replace function public.guard_username_change() returns trigger language plpgsql as $$
begin
  if new.username is distinct from old.username then
    if old.username_changed_at > now() - interval '30 days' then
      raise exception 'USERNAME_COOLDOWN';
    end if;
    new.username_changed_at := now();
  end if;
  return new;
end $$;
drop trigger if exists trg_username_guard on public.profiles;
create trigger trg_username_guard before update on public.profiles for each row execute function public.guard_username_change();

-- ---------- chats ----------
create table if not exists public.chats (
  id uuid primary key default gen_random_uuid(),
  kind text not null check (kind in ('direct','group')),
  name text check (char_length(name) <= 60),
  description text check (char_length(description) <= 300),
  avatar_path text,
  created_by uuid references public.profiles(id) on delete set null,
  only_admins_send boolean not null default false,
  only_admins_edit_info boolean not null default true,
  disappearing_seconds integer,
  invite_code text unique,
  direct_key text unique,               -- "<smaller uuid>:<bigger uuid>" so a pair has one direct chat
  last_message_at timestamptz not null default now(),
  created_at timestamptz not null default now()
);

create table if not exists public.chat_members (
  chat_id uuid not null references public.chats(id) on delete cascade,
  user_id uuid not null references public.profiles(id) on delete cascade,
  role text not null default 'member' check (role in ('admin','member')),
  state text not null default 'accepted' check (state in ('accepted','request')),
  joined_at timestamptz not null default now(),
  last_delivered_at timestamptz not null default 'epoch',
  last_read_at timestamptz not null default 'epoch',
  primary key (chat_id, user_id)
);
create index if not exists chat_members_user on public.chat_members(user_id);

create or replace function public.is_member(c uuid) returns boolean language sql stable security definer set search_path = public as $$
  select exists(select 1 from chat_members where chat_id = c and user_id = auth.uid());
$$;
create or replace function public.is_admin(c uuid) returns boolean language sql stable security definer set search_path = public as $$
  select exists(select 1 from chat_members where chat_id = c and user_id = auth.uid() and role = 'admin');
$$;

alter table public.chats enable row level security;
create policy "members read chats" on public.chats for select to authenticated using (public.is_member(id));
create policy "admins update chats" on public.chats for update to authenticated using (public.is_admin(id) or (kind = 'direct' and public.is_member(id)));

alter table public.chat_members enable row level security;
create policy "members read members" on public.chat_members for select to authenticated using (public.is_member(chat_id));
create policy "update own membership receipts" on public.chat_members for update to authenticated using (user_id = auth.uid()) with check (user_id = auth.uid());
create policy "leave chat" on public.chat_members for delete to authenticated using (user_id = auth.uid() or public.is_admin(chat_id));

-- ---------- messages ----------
create table if not exists public.messages (
  id uuid primary key,                  -- generated on the phone, so a retried send is never duplicated
  chat_id uuid not null references public.chats(id) on delete cascade,
  sender_id uuid references public.profiles(id) on delete set null,
  kind text not null default 'text',
  payload jsonb not null,               -- {"v":1,"iv":..,"ct":..,"keys":{user_id:wrapped_key}}
  reply_to uuid,
  edited_at timestamptz,
  deleted boolean not null default false,
  expires_at timestamptz,
  scheduled_at timestamptz,
  created_at timestamptz not null default now()
);
create index if not exists messages_chat_time on public.messages(chat_id, created_at);
alter table public.messages enable row level security;
create policy "members read messages" on public.messages for select to authenticated
  using (public.is_member(chat_id) and (scheduled_at is null or scheduled_at <= now() or sender_id = auth.uid()));
create policy "members send messages" on public.messages for insert to authenticated
  with check (
    sender_id = auth.uid() and public.is_member(chat_id)
    and not exists (select 1 from chats c where c.id = chat_id and c.only_admins_send and not public.is_admin(chat_id))
  );
create policy "edit or delete own messages" on public.messages for update to authenticated
  using (sender_id = auth.uid()) with check (sender_id = auth.uid());

create or replace function public.touch_chat() returns trigger language plpgsql security definer set search_path = public as $$
begin
  update chats set last_message_at = new.created_at where id = new.chat_id;
  return new;
end $$;
drop trigger if exists trg_touch_chat on public.messages;
create trigger trg_touch_chat after insert on public.messages for each row execute function public.touch_chat();

-- ---------- reactions, blocks, join requests ----------
create table if not exists public.reactions (
  message_id uuid not null references public.messages(id) on delete cascade,
  chat_id uuid not null references public.chats(id) on delete cascade,
  user_id uuid not null references public.profiles(id) on delete cascade,
  emoji text not null check (char_length(emoji) <= 16),
  primary key (message_id, user_id)
);
alter table public.reactions enable row level security;
create policy "members read reactions" on public.reactions for select to authenticated using (public.is_member(chat_id));
create policy "react as self" on public.reactions for insert to authenticated with check (user_id = auth.uid() and public.is_member(chat_id));
create policy "change own reaction" on public.reactions for update to authenticated using (user_id = auth.uid());
create policy "remove own reaction" on public.reactions for delete to authenticated using (user_id = auth.uid());

create table if not exists public.blocks (
  blocker uuid not null references public.profiles(id) on delete cascade,
  blocked uuid not null references public.profiles(id) on delete cascade,
  primary key (blocker, blocked)
);
alter table public.blocks enable row level security;
create policy "own blocks" on public.blocks for all to authenticated using (blocker = auth.uid()) with check (blocker = auth.uid());

create table if not exists public.join_requests (
  chat_id uuid not null references public.chats(id) on delete cascade,
  user_id uuid not null references public.profiles(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (chat_id, user_id)
);
alter table public.join_requests enable row level security;
create policy "admins and requester read requests" on public.join_requests for select to authenticated
  using (user_id = auth.uid() or public.is_admin(chat_id));

-- ---------- RPCs (all membership changes go through these) ----------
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

create or replace function public.accept_request(c uuid) returns void language sql security definer set search_path = public as $$
  update chat_members set state = 'accepted' where chat_id = c and user_id = auth.uid();
$$;

create or replace function public.create_group(gname text, members uuid[]) returns uuid language plpgsql security definer set search_path = public as $$
declare me uuid := auth.uid(); cid uuid; m uuid;
begin
  if me is null then raise exception 'NOT_SIGNED_IN'; end if;
  if coalesce(array_length(members, 1), 0) > 49 then raise exception 'GROUP_FULL'; end if;
  insert into chats(kind, name, created_by, invite_code) values ('group', gname, me, encode(extensions.gen_random_bytes(9), 'hex')) returning id into cid;
  insert into chat_members(chat_id, user_id, role) values (cid, me, 'admin');
  foreach m in array members loop
    if m <> me then insert into chat_members(chat_id, user_id) values (cid, m) on conflict do nothing; end if;
  end loop;
  return cid;
end $$;

create or replace function public.add_members(c uuid, members uuid[]) returns void language plpgsql security definer set search_path = public as $$
declare m uuid;
begin
  if not is_admin(c) then raise exception 'NOT_ADMIN'; end if;
  if (select count(*) from chat_members where chat_id = c) + coalesce(array_length(members, 1), 0) > 50 then raise exception 'GROUP_FULL'; end if;
  foreach m in array members loop
    insert into chat_members(chat_id, user_id) values (c, m) on conflict do nothing;
    delete from join_requests where chat_id = c and user_id = m;
  end loop;
end $$;

create or replace function public.set_member_role(c uuid, u uuid, r text) returns void language plpgsql security definer set search_path = public as $$
begin
  if not is_admin(c) then raise exception 'NOT_ADMIN'; end if;
  update chat_members set role = r where chat_id = c and user_id = u;
end $$;

create or replace function public.request_join(code text) returns uuid language plpgsql security definer set search_path = public as $$
declare cid uuid;
begin
  select id into cid from chats where invite_code = code and kind = 'group';
  if cid is null then raise exception 'BAD_LINK'; end if;
  if not exists(select 1 from chat_members where chat_id = cid and user_id = auth.uid()) then
    insert into join_requests(chat_id, user_id) values (cid, auth.uid()) on conflict do nothing;
  end if;
  return cid;
end $$;

create or replace function public.reset_invite(c uuid) returns text language plpgsql security definer set search_path = public as $$
declare code text := encode(extensions.gen_random_bytes(9), 'hex');
begin
  if not is_admin(c) then raise exception 'NOT_ADMIN'; end if;
  update chats set invite_code = code where id = c;
  return code;
end $$;

-- if the last admin leaves a group, the longest-standing member becomes admin
create or replace function public.keep_an_admin() returns trigger language plpgsql security definer set search_path = public as $$
begin
  if not exists(select 1 from chat_members where chat_id = old.chat_id and role = 'admin') then
    update chat_members set role = 'admin'
      where (chat_id, user_id) = (select chat_id, user_id from chat_members where chat_id = old.chat_id order by joined_at limit 1);
  end if;
  return old;
end $$;
drop trigger if exists trg_keep_admin on public.chat_members;
create trigger trg_keep_admin after delete on public.chat_members for each row execute function public.keep_an_admin();

-- ---------- realtime ----------
alter publication supabase_realtime add table public.messages, public.chat_members, public.reactions, public.chats;
