-- ============================================================
-- ZyeGram Tools — Chat Global + Kelola Akun (Ubah Password &
-- Perpanjang) — SQL untuk Supabase.
--
-- CARA PAKAI: buka Supabase Dashboard > SQL Editor > tempel
-- seluruh isi file ini > Run. Jalankan SEKALI saja.
--
-- ASUMSI (sesuaikan kalau beda): tabel akun bernama "accounts"
-- dengan kolom: username text (PK), password_hash text (bcrypt
-- via pgcrypto, seperti yang dipakai register_account /
-- login_account), plan text, expires_at bigint (milidetik),
-- created_at bigint, status text ('pending'/'active').
-- Kalau nama tabel/kolom di proyekmu beda, ubah di bawah ini
-- sebelum Run — fungsi-fungsi RPC di bawah semuanya mengacu ke
-- tabel itu.
-- ============================================================

-- pgcrypto dipakai untuk crypt() / gen_salt('bf') (bcrypt).
create extension if not exists pgcrypto;

-- ------------------------------------------------------------
-- 1) Tabel pesan chat global
-- ------------------------------------------------------------
create table if not exists public.global_chat_messages (
    id bigint generated always as identity primary key,
    username text not null,
    message text not null check (char_length(message) between 1 and 500),
    reply_to bigint references public.global_chat_messages(id) on delete set null,
    reply_username text,
    reply_text text,
    is_owner boolean not null default false,
    created_at timestamptz not null default now(),
    deleted_at timestamptz
);

-- Baca: semua orang (anon) boleh baca pesan yang belum dihapus.
-- Tulis: semua orang (anon) boleh insert — username diambil dari
-- sesi login aplikasi. Hapus HANYA lewat fungsi RPC di bawah
-- (security definer), jadi tidak ada policy UPDATE/DELETE untuk anon.
-- Catatan jujur: karena auth aplikasi ini custom (bukan Supabase
-- Auth / JWT), username di pesan adalah klaim dari client. Ini
-- sama dengan model kepercayaan login yang sudah dipakai aplikasi.
-- Kalau mau anti-spoofing penuh, pindahkan auth ke Supabase Auth.
alter table public.global_chat_messages enable row level security;

drop policy if exists "chat_read" on public.global_chat_messages;
create policy "chat_read" on public.global_chat_messages
    for select to anon, authenticated
    using (deleted_at is null);

drop policy if exists "chat_insert" on public.global_chat_messages;
create policy "chat_insert" on public.global_chat_messages
    for insert to anon, authenticated
    with check (char_length(message) between 1 and 500);

-- Hak akses tabel (WAJIB, jangan dihapus!): policy RLS di atas
-- hanya menyaring baris — role anon/authenticated tetap butuh
-- GRANT dasar pada tabel, kalau tidak PostgREST menolak dengan
-- error 42501 "permission denied for table". Sequence dibutuhkan
-- karena id memakai identity (insert butuh USAGE pada sequence).
grant select, insert on public.global_chat_messages to anon, authenticated;
grant usage, select on sequence public.global_chat_messages_id_seq to anon, authenticated;

-- ------------------------------------------------------------
-- 2) Hapus pesan chat (soft delete).
--    Boleh: pemilik pesan, atau owner (plan = 'owner').
-- ------------------------------------------------------------
create or replace function public.delete_chat_message(p_id bigint, p_username text)
returns jsonb
language plpgsql
security definer
as $$
declare
    v_owner text;
    v_is_owner boolean;
begin
    select username into v_owner
    from public.global_chat_messages
    where id = p_id and deleted_at is null;

    if v_owner is null then
        raise exception 'Pesan tidak ditemukan';
    end if;

    select exists(
        select 1 from public.accounts
        where username = p_username and plan = 'owner'
    ) into v_is_owner;

    if v_owner <> p_username and not v_is_owner then
        raise exception 'Bukan pesan kamu';
    end if;

    update public.global_chat_messages
    set deleted_at = now()
    where id = p_id;

    return jsonb_build_object('ok', true);
end;
$$;

-- ------------------------------------------------------------
-- 3) Ubah kata sandi sendiri.
--    Verifikasi kata sandi lama dengan crypt() (bcrypt), sama
--    seperti yang dipakai login_account.
-- ------------------------------------------------------------
create or replace function public.change_password(
    p_username text,
    p_old_password text,
    p_new_password text
)
returns jsonb
language plpgsql
security definer
as $$
declare
    v_hash text;
begin
    select password_hash into v_hash
    from public.accounts
    where username = p_username;

    if v_hash is null then
        raise exception 'Akun tidak ditemukan';
    end if;

    if v_hash <> crypt(p_old_password, v_hash) then
        raise exception 'Kata sandi lama salah';
    end if;

    if length(p_new_password) < 6 then
        raise exception 'Kata sandi baru minimal 6 karakter';
    end if;

    update public.accounts
    set password_hash = crypt(p_new_password, gen_salt('bf'))
    where username = p_username;

    return jsonb_build_object('ok', true);
end;
$$;

-- ------------------------------------------------------------
-- 4) Permintaan perpanjang masa aktif (oleh user) + persetujuan
--    (oleh owner). Owner menyetujui dari Panel Owner di aplikasi,
--    yang memanggil extend_account yang sudah ada + fungsi ini
--    untuk menandai permintaan selesai.
-- ------------------------------------------------------------
create table if not exists public.extend_requests (
    id bigint generated always as identity primary key,
    username text not null,
    unit text not null check (unit in ('hari', 'bulan', 'tahun')),
    count int not null check (count > 0 and count <= 10),
    status text not null default 'pending' check (status in ('pending', 'approved', 'rejected')),
    created_at timestamptz not null default now(),
    decided_at timestamptz
);

alter table public.extend_requests enable row level security;
-- Tidak ada policy baca/tulis langsung untuk anon: semua akses
-- lewat RPC security definer di bawah.

create or replace function public.request_extension(
    p_username text,
    p_unit text,
    p_count int
)
returns jsonb
language plpgsql
security definer
as $$
declare
    v_exists boolean;
    v_id bigint;
begin
    if p_unit not in ('hari', 'bulan', 'tahun') then
        raise exception 'Satuan tidak valid';
    end if;
    if p_count is null or p_count <= 0 or p_count > 10 then
        raise exception 'Jumlah tidak valid (1-10)';
    end if;

    select exists(
        select 1 from public.extend_requests
        where username = p_username and status = 'pending'
    ) into v_exists;
    if v_exists then
        raise exception 'Kamu masih punya permintaan perpanjang yang menunggu persetujuan owner';
    end if;

    insert into public.extend_requests (username, unit, count)
    values (p_username, p_unit, p_count)
    returning id into v_id;

    return jsonb_build_object('ok', true, 'id', v_id);
end;
$$;

-- Permintaan perpanjang milik user sendiri (untuk menampilkan
-- status "menunggu persetujuan" di layar Kelola Akun).
create or replace function public.my_extend_request(p_username text)
returns jsonb
language plpgsql
security definer
as $$
declare
    r record;
begin
    select * into r
    from public.extend_requests
    where username = p_username and status = 'pending'
    order by created_at desc
    limit 1;

    if r is null then
        return jsonb_build_object('ok', true, 'request', null);
    end if;

    return jsonb_build_object('ok', true, 'request', jsonb_build_object(
        'id', r.id,
        'username', r.username,
        'unit', r.unit,
        'count', r.count,
        'status', r.status,
        'created_at', extract(epoch from r.created_at) * 1000
    ));
end;
$$;

-- Daftar permintaan perpanjang yang masih pending (owner saja).
create or replace function public.list_extend_requests(p_owner_password text)
returns jsonb
language plpgsql
security definer
as $$
declare
    v_owner text;
begin
    -- Verifikasi owner dengan cara yang sama seperti list_accounts:
    -- kata sandi owner dicek ke akun owner (sesuaikan dengan
    -- fungsi list_accounts yang sudah ada di proyek ini).
    select username into v_owner
    from public.accounts
    where plan = 'owner'
      and password_hash = crypt(p_owner_password, password_hash)
    limit 1;

    if v_owner is null then
        raise exception 'Bukan owner';
    end if;

    return coalesce((
        select jsonb_agg(jsonb_build_object(
            'id', id,
            'username', username,
            'unit', unit,
            'count', count,
            'status', status,
            'created_at', extract(epoch from created_at) * 1000
        ) order by created_at asc)
        from public.extend_requests
        where status = 'pending'
    ), '[]'::jsonb);
end;
$$;

-- Tandai permintaan selesai (disetujui/ditolak) — dipanggil owner
-- SETELAH memanggil extend_account (kalau disetujui).
create or replace function public.decide_extend_request(
    p_id bigint,
    p_approved boolean,
    p_owner_password text
)
returns jsonb
language plpgsql
security definer
as $$
declare
    v_owner text;
begin
    select username into v_owner
    from public.accounts
    where plan = 'owner'
      and password_hash = crypt(p_owner_password, password_hash)
    limit 1;

    if v_owner is null then
        raise exception 'Bukan owner';
    end if;

    update public.extend_requests
    set status = case when p_approved then 'approved' else 'rejected' end,
        decided_at = now()
    where id = p_id and status = 'pending';

    return jsonb_build_object('ok', true);
end;
$$;

-- ------------------------------------------------------------
-- 5) Hapus riwayat chat otomatis tiap jam 00.00 WIB.
--    Supabase pg_cron berjalan dalam UTC, jadi 00.00 WIB
--    (UTC+7) = 17.00 UTC sehari sebelumnya.
--    Yang dihapus: SEMUA pesan — riwayat chat direset tiap hari
--    supaya tabel tidak membengkak. Kalau mau menyimpan 7 hari
--    terakhir saja, ganti perintah DELETE di bawah jadi:
--      delete from public.global_chat_messages
--      where created_at < now() - interval '7 days';
--    Catatan: kalau Supabase bilang pg_cron tidak tersedia di
--    paketmu, hapus bagian ini dan kabari Kai — ada cara lain
--    (jadwal hapus dari aplikasi).
-- ------------------------------------------------------------
create extension if not exists pg_cron;

-- Idempotent: hapus jadwal lama (kalau ada) sebelum buat baru,
-- supaya file ini aman dijalankan ulang.
select cron.unschedule(jobname)
from cron.job
where jobname = 'purge-global-chat-midnight';

select cron.schedule(
    'purge-global-chat-midnight',
    '0 17 * * *',
    $$delete from public.global_chat_messages$$
);
