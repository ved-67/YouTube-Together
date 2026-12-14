create extension if not exists pgcrypto;

create table if not exists public.profiles (
  id uuid primary key references auth.users(id) on delete cascade,
  display_name text not null default 'Together user',
  avatar_path text,
  updated_at timestamptz not null default now()
);
create table if not exists public.couple_rooms (
  id uuid primary key default gen_random_uuid(),
  created_by uuid not null references auth.users(id) on delete cascade,
  invite_code_hash text not null unique,
  created_at timestamptz not null default now(),
  is_active boolean not null default true
);
create table if not exists public.room_members (
  room_id uuid not null references public.couple_rooms(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  joined_at timestamptz not null default now(),
  primary key (room_id, user_id)
);
create table if not exists public.messages (
  id uuid primary key default gen_random_uuid(),
  room_id uuid not null references public.couple_rooms(id) on delete cascade,
  sender_id uuid not null references auth.users(id) on delete cascade,
  body text,
  image_path text,
  reply_to uuid references public.messages(id) on delete set null,
  created_at timestamptz not null default now(),
  edited_at timestamptz,
  deleted_at timestamptz,
  read_at timestamptz,
  constraint message_has_content check (coalesce(length(trim(body)), 0) > 0 or image_path is not null)
);
create index if not exists messages_room_created_idx on public.messages(room_id, created_at);

create or replace function public.create_private_room(p_invite_code text)
returns uuid language plpgsql security definer set search_path = public as $$
declare new_room uuid;
begin
  if auth.uid() is null then raise exception 'Authentication required'; end if;
  if length(p_invite_code) < 8 then raise exception 'Invite code must be at least 8 characters'; end if;
  insert into public.couple_rooms(created_by, invite_code_hash)
  values (auth.uid(), encode(digest(p_invite_code, 'sha256'), 'hex'))
  returning id into new_room;
  insert into public.room_members(room_id, user_id) values (new_room, auth.uid());
  return new_room;
end;
$$;

create or replace function public.join_private_room(p_invite_code text)
returns uuid language plpgsql security definer set search_path = public as $$
declare target_room uuid; member_count integer;
begin
  if auth.uid() is null then raise exception 'Authentication required'; end if;
  select id into target_room from public.couple_rooms
  where invite_code_hash = encode(digest(p_invite_code, 'sha256'), 'hex') and is_active = true limit 1;
  if target_room is null then raise exception 'Invalid invite code'; end if;
  select count(*) into member_count from public.room_members where room_id = target_room;
  if member_count >= 2 and not exists (
    select 1 from public.room_members where room_id = target_room and user_id = auth.uid()
  ) then raise exception 'This room is full'; end if;
  insert into public.room_members(room_id, user_id) values (target_room, auth.uid()) on conflict do nothing;
  return target_room;
end;
$$;

alter table public.profiles enable row level security;
alter table public.couple_rooms enable row level security;
alter table public.room_members enable row level security;
alter table public.messages enable row level security;

create policy "profile owner can manage own profile" on public.profiles
for all to authenticated using (id = auth.uid()) with check (id = auth.uid());
create policy "room members can view their rooms" on public.couple_rooms
for select to authenticated using (
  exists (select 1 from public.room_members m where m.room_id = id and m.user_id = auth.uid())
);
create policy "room members can view membership" on public.room_members
for select to authenticated using (
  exists (select 1 from public.room_members mine where mine.room_id = room_id and mine.user_id = auth.uid())
);
create policy "room members can read messages" on public.messages
for select to authenticated using (
  exists (select 1 from public.room_members m where m.room_id = messages.room_id and m.user_id = auth.uid())
);
create policy "room members can send messages as themselves" on public.messages
for insert to authenticated with check (
  sender_id = auth.uid() and
  exists (select 1 from public.room_members m where m.room_id = messages.room_id and m.user_id = auth.uid())
);
create policy "sender can edit own messages" on public.messages
for update to authenticated using (sender_id = auth.uid()) with check (sender_id = auth.uid());

grant execute on function public.create_private_room(text) to authenticated;
grant execute on function public.join_private_room(text) to authenticated;

insert into storage.buckets (id, name, public)
values ('together-chat-media', 'together-chat-media', false)
on conflict (id) do nothing;
create policy "room members can view room media" on storage.objects
for select to authenticated using (
  bucket_id = 'together-chat-media' and exists (
    select 1 from public.room_members m
    where m.room_id::text = (storage.foldername(name))[1] and m.user_id = auth.uid()
  )
);
create policy "room members can upload room media" on storage.objects
for insert to authenticated with check (
  bucket_id = 'together-chat-media' and exists (
    select 1 from public.room_members m
    where m.room_id::text = (storage.foldername(name))[1] and m.user_id = auth.uid()
  )
);
