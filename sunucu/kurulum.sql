-- iPlan Verki günlük kullanım sayacı. Yalnız sunucu (service role) okur/yazar.
create table if not exists public.iplan_kullanim (
  cihaz text not null,
  gun date not null,
  sayi int not null default 0,
  primary key (cihaz, gun)
);
alter table public.iplan_kullanim enable row level security;

-- (5 Aralık 2026) Cihazların ilk görüldüğü gün + tek adımda sayan fonksiyon.
-- Eski cihazlar (3 günden eski) ortak sınırdan muaftır; günde en çok 10 yeni cihaz kabul edilir.
create table if not exists public.iplan_cihaz (
  cihaz text primary key,
  ilk date not null
);
alter table public.iplan_cihaz enable row level security;
insert into public.iplan_cihaz (cihaz, ilk)
  select cihaz, min(gun) from public.iplan_kullanim where cihaz not like '%#d' group by cihaz
  on conflict do nothing;

create or replace function public.iplan_say(c text, g date, duz boolean) returns json
language plpgsql security definer set search_path = public as $$
declare
  ilk_gun date; yeni_sayi int; s int; t int; anahtar text;
begin
  select i.ilk into ilk_gun from iplan_cihaz i where i.cihaz = c;
  if ilk_gun is null then
    select count(*) into yeni_sayi from iplan_cihaz i where i.ilk = g;
    if yeni_sayi >= 10 then return json_build_object('red', true); end if;
    insert into iplan_cihaz (cihaz, ilk) values (c, g) on conflict do nothing;
    ilk_gun := g;
  end if;
  anahtar := case when duz then c || '#d' else c end;
  insert into iplan_kullanim (cihaz, gun, sayi) values (anahtar, g, 1)
    on conflict (cihaz, gun) do update set sayi = iplan_kullanim.sayi + 1
    returning sayi into s;
  select coalesce(sum(k.sayi), 0) into t from iplan_kullanim k join iplan_cihaz i on i.cihaz = k.cihaz
    where k.gun = g and i.ilk > g - 3;
  return json_build_object('sayi', s, 'toplam', t, 'yeni', ilk_gun > g - 3);
end $$;
revoke all on function public.iplan_say(text, date, boolean) from public, anon, authenticated;
