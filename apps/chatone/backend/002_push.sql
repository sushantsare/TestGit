-- ChatOne push trigger: every new message calls the "push" edge function, which sends a data-only FCM
-- message to the other members' phones (backend/push/index.ts). No secret is stored here.
create extension if not exists pg_net with schema extensions;

create or replace function public.notify_push() returns trigger language plpgsql security definer set search_path = public, extensions as $$
begin
  if new.scheduled_at is null or new.scheduled_at <= now() then
    perform net.http_post(
      url := 'https://aismpcffbtextncjxslu.supabase.co/functions/v1/push',
      body := jsonb_build_object('message_id', new.id),
      headers := '{"Content-Type": "application/json"}'::jsonb
    );
  end if;
  return new;
end $$;

drop trigger if exists trg_notify_push on public.messages;
create trigger trg_notify_push after insert on public.messages for each row execute function public.notify_push();
