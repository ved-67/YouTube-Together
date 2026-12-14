# Supabase setup

Run `schema.sql` in the Supabase SQL Editor after creating a project. It defines authenticated profiles, two-member rooms, messages, membership-based Row Level Security, and a private photo bucket.

Create separate Supabase Auth accounts for both phones. Never put the service-role key in the Android app. The local panel lock (default 6767) is only a device-side lock, not backend authentication.

This schema is not yet wired into the Android client. Realtime, storage transfer, presence, and push notifications remain integration work.
