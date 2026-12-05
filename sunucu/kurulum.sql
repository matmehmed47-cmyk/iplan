-- iPlan Verki günlük kullanım sayacı. Yalnız sunucu (service role) okur/yazar.
create table if not exists public.iplan_kullanim (
  cihaz text not null,
  gun date not null,
  sayi int not null default 0,
  primary key (cihaz, gun)
);
alter table public.iplan_kullanim enable row level security;
