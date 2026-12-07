// node --test test/
const test = require('node:test');
const assert = require('node:assert');
const M = require('../web/motor.js');

const PZT = '2026-12-07'; // Pazartesi
const kur = (bugun = PZT) => { const v = M.yeniVeri(bugun); v.olusturma = '2026-11-01'; v.planlar.push(M.oePlani('2026-11-30')); return v; };

test('tarih yardımcıları', () => {
  assert.equal(M.haftaGunu(PZT), 0);
  assert.equal(M.haftaGunu('2026-12-13'), 6);
  assert.equal(M.haftaBasi('2026-12-10'), PZT);
  assert.equal(M.gunEkle('2026-12-31', 1), '2027-01-01');
  assert.equal(M.yarin('2026-12-12'), '2026-12-14'); // Cumartesi → Pazartesi
});

test('Open English haftası doğru dağılıyor', () => {
  const v = kur();
  const adlar = [0, 1, 2, 3, 4, 5, 6].map((i) => M.gunIsleri(v, M.gunEkle(PZT, i)).map((o) => o.gorevId).join());
  assert.deepEqual(adlar, ['canli', 'unite,tekrar', 'canli', 'unite,okuma,jenny', 'canli', 'unite,tekrar', 'unite']);
});

test('işaretleme, kota ve aylık sayaç', () => {
  const v = kur();
  M.isaretle(v, `oe|canli|${PZT}`, 'yapildi', PZT);
  M.isaretle(v, 'oe|unite|2026-12-08', 'kisa', '2026-12-08');
  const k = M.haftaKota(v, v.planlar[0], '2026-12-08');
  assert.deepEqual(k.map((x) => [x.gorev.id, x.hedef, x.yapilan]), [['canli', 3, 1], ['unite', 3, 0.5], ['tekrar', 2, 0], ['okuma', 1, 0], ['jenny', 1, 0]]); // Pazar hedefe girmez
  assert.equal(M.aylikSayac(v, v.planlar[0], v.planlar[0].gorevler[0], PZT).kullanilan, 1);
  // canlı ders kısa yapılamaz → yapıldı sayılır
  M.isaretle(v, 'oe|canli|2026-12-09', 'kisa', '2026-12-09');
  assert.equal(M.ornek(v, 'oe|canli|2026-12-09').durum, 'yapildi');
});

test('gün dönümü: yapılmayan iş kalanlara düşer, taşınabilir', () => {
  const v = kur();
  v.sonKontrol = '2026-12-06';
  M.gunDonumu(v, '2026-12-09'); // Pzt ve Salı geçti
  const kal = M.kalanlar(v).map((o) => o.id);
  assert.deepEqual(kal, [`oe|canli|${PZT}`, 'oe|unite|2026-12-08', 'oe|tekrar|2026-12-08']);
  M.tasi(v, kal[0], '2026-12-12');
  assert.ok(M.gunIsleri(v, '2026-12-12').some((o) => o.id === kal[0]));
  assert.equal(M.kalanlar(v).length, 2);
});

test('günlük sınır: dolu güne taşırken uyarı ve boş gün önerisi', () => {
  const v = kur();
  v.ayar.gunlukSinir = 2;
  M.tasi(v, 'oe|okuma|2026-12-10', PZT); // Pazartesi artık 2 iş
  const k = M.tasimaKontrol(v, PZT, 'oe|unite|2026-12-08');
  assert.equal(k.dolu, true);
  assert.equal(k.oneri, '2026-12-08'); // Salı: taşınan iş kendisi olduğu için yer var
});

test('seri: Pazar ve dinlenme günü bozmaz, boş geçen iş günü bozar', () => {
  const v = kur('2026-12-15');
  for (const [g, d] of [['canli', PZT], ['unite', '2026-12-08'], ['canli', '2026-12-09'], ['okuma', '2026-12-10'], ['canli', '2026-12-11'], ['unite', '2026-12-12']]) M.isaretle(v, `oe|${g}|${d}`, 'yapildi', d);
  M.isaretle(v, 'oe|canli|2026-12-14', 'yapildi', '2026-12-14');
  assert.equal(M.seri(v, '2026-12-15'), 7); // Pazar nötr, bugün henüz yapılmadı
  const v2 = kur('2026-12-10');
  M.isaretle(v2, `oe|canli|${PZT}`, 'yapildi', PZT);
  assert.equal(M.seri(v2, '2026-12-10'), 0); // Salı ve Çarşamba boş geçti
});

test('ara ver: hatırlatma yok, seri bozulmaz, canlı ders kalanlarda kalır', () => {
  const v = kur();
  M.isaretle(v, `oe|canli|${PZT}`, 'yapildi', PZT);
  v.ara = { neden: 'hasta', bas: '2026-12-08', bit: '2026-12-09', notSus: false };
  v.sonKontrol = PZT;
  M.gunDonumu(v, '2026-12-10');
  assert.equal(v.ara, null);
  assert.ok(v.aradanDondu);
  assert.equal(M.ornek(v, 'oe|unite|2026-12-08').durum, 'ara');
  assert.deepEqual(M.kalanlar(v).map((o) => o.gorevId), ['canli']);
  M.isaretle(v, 'oe|okuma|2026-12-10', 'yapildi', '2026-12-10');
  v.ara = { neden: 'hasta', bas: '2026-12-08', bit: '2026-12-09' };
  assert.equal(M.seri(v, '2026-12-10'), 2);
});

test('hatırlatmalar: 12:30 ve 21:00, yapılınca akşam düşer, eve geldim öne çeker', () => {
  const v = kur();
  const simdi = new Date(2026, 11, 7, 9, 0).getTime();
  let a = M.alarmlar(v, simdi).filter((x) => x.zaman < new Date(2026, 11, 8).getTime());
  assert.deepEqual(a.map((x) => [x.tur, M.saatStr(x.zaman)]), [['ogle', '12:30'], ['aksam', '21:00']]);
  M.isaretle(v, `oe|canli|${PZT}`, 'yapildi', PZT);
  a = M.alarmlar(v, simdi).filter((x) => x.zaman < new Date(2026, 11, 8).getTime());
  assert.equal(a.length, 0);
  const v2 = kur();
  v2.eve = { tarih: PZT, zaman: new Date(2026, 11, 7, 18, 10).getTime() };
  a = M.alarmlar(v2, new Date(2026, 11, 7, 18, 10).getTime()).filter((x) => x.zaman < new Date(2026, 11, 8).getTime());
  assert.deepEqual(a.map((x) => [x.tur, M.saatStr(x.zaman)]), [['eve', '18:40']]); // akşam bildirimi yerine
  assert.ok(a[0].baslik.includes('Hoş geldin'));
  // iş kalmasa da eve geldim bildirimi gelir
  M.isaretle(v2, `oe|canli|${PZT}`, 'yapildi', PZT);
  a = M.alarmlar(v2, new Date(2026, 11, 7, 18, 10).getTime()).filter((x) => x.tur === 'eve');
  assert.equal(a.length, 1); assert.ok(a[0].metin.includes('kalmadı'));
  // 21:00'den sonra da gelir
  const v3 = kur(); v3.eve = { tarih: PZT, zaman: new Date(2026, 11, 7, 21, 30).getTime() };
  a = M.alarmlar(v3, new Date(2026, 11, 7, 21, 30).getTime()).filter((x) => x.tur === 'eve');
  assert.equal(M.saatStr(a[0].zaman), '22:00');
});

test('durdur-başlat ve bitmiş ara seriyi bozmaz; kaçırılan gün plan serisini bozar', () => {
  const v = M.yeniVeri('2026-11-30'); v.olusturma = '2026-11-30';
  const p = M.planEkle(v, { ad: 'Spor', gorevler: [{ ad: 'Koşu', dk: 20, gunler: [0, 1, 2, 3, 4, 5, 6] }] }, '2026-11-30');
  const yap = (d) => M.isaretle(v, `${p.id}|${p.gorevler[0].id}|${d}`, 'yapildi', d);
  yap('2026-11-30'); yap('2026-12-01');
  M.planDurdur(v, p, '2026-12-02');
  M.gunDonumu(v, '2026-12-05');
  M.planBaslat(v, p, '2026-12-05');
  yap('2026-12-05');
  assert.equal(M.seri(v, '2026-12-05'), 3);
  assert.equal(M.planSeri(v, p, '2026-12-05'), 3);
  // ara: 6-7 Aralık hasta, 8'de elle bitirildi → o günler nötr kalır
  v.ara = { neden: 'hasta', bas: '2026-12-06', bit: null };
  M.gunDonumu(v, '2026-12-08');
  M.araBitir(v, '2026-12-08', true);
  yap('2026-12-08');
  assert.equal(v.ara, null); assert.equal(v.aralar.length, 1);
  assert.equal(M.seri(v, '2026-12-08'), 4);
  // kaçırılan gün (9 Aralık) plan serisini de bozar
  M.gunDonumu(v, '2026-12-10'); yap('2026-12-10');
  assert.equal(M.planSeri(v, p, '2026-12-10'), 1);
});

test('notlar: tekrar kuralları ve saatli hatırlatma', () => {
  const v = kur();
  v.notlar.push({ id: 'n1', baslik: 'Dişçi', tarih: '2026-12-10', saat: '15:00', tekrar: 'yok' });
  v.notlar.push({ id: 'n2', baslik: 'Su iç', tarih: PZT, saat: null, tekrar: 'gun', istisna: ['2026-12-08'] });
  v.notlar.push({ id: 'n3', baslik: 'Kira', tarih: '2026-11-07', saat: '10:00', tekrar: 'ay' });
  assert.deepEqual(M.gunNotlari(v, '2026-12-08').map((n) => n.id), []);
  assert.deepEqual(M.gunNotlari(v, PZT).map((n) => n.id), ['n3', 'n2']);
  const a = M.alarmlar(v, new Date(2026, 11, 7, 9, 0).getTime());
  assert.ok(a.some((x) => x.tur === 'not' && x.baslik === 'Dişçi' && M.saatStr(x.zaman) === '15:00'));
});

test('bildirimden basılan Yaptım ve Yarına aktar uygulanır', () => {
  const v = kur();
  M.olaylariUygula(v, [
    { tur: 'yapildi', ids: [`oe|canli|${PZT}`, 'not|n1|2026-12-07'], zaman: new Date(2026, 11, 7, 21, 1).getTime() },
    { tur: 'yarina', ids: ['oe|unite|2026-12-12'], zaman: new Date(2026, 11, 12, 21, 1).getTime() },
  ]);
  assert.equal(M.ornek(v, `oe|canli|${PZT}`).durum, 'yapildi');
  assert.ok(v.notBitti['n1|2026-12-07']);
  assert.equal(M.ornek(v, 'oe|unite|2026-12-12').tarih, '2026-12-14');
});

test('plan güncellemesi geçmişi bozmaz', () => {
  const v = kur('2026-12-09');
  M.isaretle(v, `oe|canli|${PZT}`, 'yapildi', PZT);
  const p = v.planlar[0];
  M.planGuncelle(v, 'oe', { ...p, gorevler: p.gorevler.map((g) => g.id === 'unite' ? { ...g, gunler: [3] } : g) }, '2026-12-09');
  assert.ok(M.gunIsleri(v, '2026-12-08').some((o) => o.gorevId === 'unite')); // geçmiş Salı korunur
  assert.ok(M.gunIsleri(v, '2026-12-10').some((o) => o.gorevId === 'unite')); // yeni gün Perşembe
});

test('eski birleşik Open English planı ikiye bölünür, geçmiş korunur', () => {
  const v = M.yeniVeri('2026-12-09'); v.olusturma = '2026-11-01';
  const p = M.oePlani('2026-11-30');
  p.gorevler = [p.gorevler[0], { id: 'unite', ad: 'Ünite dersi + sesli tekrar', dk: 20, gunler: [1, 5] }, { id: 'okuma', ad: 'Haber metni + Jenny', dk: 15, gunler: [3] }];
  v.planlar.push(p);
  M.isaretle(v, 'oe|unite|2026-12-08', 'yapildi', '2026-12-08');
  assert.equal(M.oeBol(v, '2026-12-09'), true);
  assert.equal(M.oeBol(v, '2026-12-09'), false); // ikinci kez dokunmaz
  assert.deepEqual(M.gunIsleri(v, '2026-12-10').map((o) => o.gorevId), ['okuma', 'jenny']);
  assert.equal(M.uniteGunEkle(v, '2026-12-09'), true);
  assert.deepEqual(M.gunIsleri(v, '2026-12-10').map((o) => o.gorevId), ['unite', 'okuma', 'jenny']);
  assert.ok(!M.gunIsleri(v, '2026-12-03').some((o) => o.gorevId === 'unite')); // geçmiş Perşembe değişmez
  assert.equal(M.uniteGunEkle(v, '2026-12-09'), false);
  assert.equal(M.unitePazar(v, '2026-12-09'), true);
  assert.deepEqual(M.gunIsleri(v, '2026-12-13').map((o) => o.gorevId), ['unite']);
  assert.ok(!M.gunIsleri(v, '2026-12-03').some((o) => o.gorevId === 'unite')); // aynı gün iki değişiklik: geçmiş yine eski
  assert.deepEqual(M.gunIsleri(v, '2026-12-06').map((o) => o.gorevId), []); // geçmiş Pazar boş kalır
  assert.equal(M.ornek(v, 'oe|unite|2026-12-08').durum, 'yapildi');
});

test('yapmadım: kalanlara düşmez, hatırlatma gelmez', () => {
  const v = kur();
  M.isaretle(v, 'oe|unite|2026-12-08', 'yapilmadi', '2026-12-08');
  v.sonKontrol = PZT;
  M.gunDonumu(v, '2026-12-09');
  assert.deepEqual(M.kalanlar(v).map((o) => o.gorevId), ['tekrar']);
  v.notlar.push({ id: 'n1', baslik: 'Dişçi', tarih: '2026-12-10', saat: '15:00', tekrar: 'yok' });
  v.notBitti['n1|2026-12-10'] = 'atla';
  assert.equal(M.notDurum(v, v.notlar[0], '2026-12-10'), 'yapilmadi');
  assert.equal(M.notBittiMi(v, v.notlar[0], '2026-12-10'), false);
  assert.ok(!M.alarmlar(v, new Date(2026, 11, 9, 9, 0).getTime()).some((x) => x.tur === 'not'));
});

test('el ile plan: saatli iş tam saatinde, bitiş tarihi, bugün başlat, plan serisi', () => {
  const v = M.yeniVeri(PZT); v.olusturma = '2026-11-01';
  const p = M.planEkle(v, { ad: 'Yürüyüş', simge: '🚶', bitis: '2026-12-20', gorevler: [{ ad: 'Yürü', dk: 30, gunler: [1, 3], saat: '07:30' }] }, PZT);
  // Pazartesi plan günü değil → bugün başlat
  assert.deepEqual(M.gunIsleri(v, PZT).map((o) => o.planId), []);
  assert.equal(M.bugunBaslat(v, p.id, PZT), 1);
  assert.deepEqual(M.gunIsleri(v, PZT).map((o) => o.planId), [p.id]);
  // saatli iş: öğle özetine girmez, kendi alarmı 07:30
  const a = M.alarmlar(v, new Date(2026, 11, 7, 6, 0).getTime()).filter((x) => x.zaman < new Date(2026, 11, 9).getTime());
  assert.ok(a.some((x) => x.tur === 'is' && M.saatStr(x.zaman) === '07:30' && x.baslik.includes('Yürü')));
  assert.ok(!a.some((x) => x.tur === 'ogle' && x.metin.includes('Yürü')));
  // bitiş sonrası iş yok
  assert.equal(M.gunIsleri(v, '2026-12-22').length, 0);
  assert.deepEqual(M.planIlerleme(p, '2026-12-08'), { gun: 2, toplam: 14, bitti: false });
  // seri: Pzt (eklenen) + Salı yapıldı, Perşembe bugün
  M.isaretle(v, `${p.id}|${p.gorevler[0].id}|${PZT}`, 'yapildi', PZT);
  M.isaretle(v, `${p.id}|${p.gorevler[0].id}|2026-12-08`, 'yapildi', '2026-12-08');
  assert.equal(M.planSeri(v, p, '2026-12-10'), 2);
});

test('aylık not ayın son gününe kayar; Pazar işi borç olmaz; bitmiş iş eski adını korur', () => {
  const n = { id: 'k', baslik: 'Kira', tarih: '2027-01-31', tekrar: 'ay', istisna: [] };
  assert.ok(M.notGunuMu(n, '2027-02-28'));
  assert.ok(M.notGunuMu(n, '2027-04-30'));
  assert.ok(!M.notGunuMu(n, '2027-04-29'));
  assert.ok(M.notGunuMu(n, '2027-03-31'));
  const v = kur();
  v.sonKontrol = '2026-12-12';
  M.gunDonumu(v, '2026-12-14'); // Pazar (13) geçti
  assert.ok(!M.kalanlar(v).some((o) => o.asil === '2026-12-13'));
  M.isaretle(v, `oe|canli|${PZT}`, 'yapildi', PZT);
  const t = JSON.parse(JSON.stringify(v.planlar[0])); t.gorevler[0].ad = 'Yeni ad';
  M.planGuncelle(v, 'oe', t, '2026-12-14');
  assert.equal(M.isAdi(v, M.ornek(v, `oe|canli|${PZT}`)), v.ornekler[`oe|canli|${PZT}`].ad);
  assert.notEqual(M.isAdi(v, M.ornek(v, `oe|canli|${PZT}`)), 'Yeni ad');
});

test('birden çok saat ve yapmazsan tekrar', () => {
  const v = M.yeniVeri('2026-12-07'); v.kurulum = true;
  M.planEkle(v, { ad: 'Ders', gorevler: [{ ad: 'Çalış', dk: 20, gunler: [0, 1, 2, 3, 4, 5, 6], saat: '16:00', ekSaatler: ['15:45', '16:00', 'bozuk'], tekrarDk: 60 }] }, '2026-12-07');
  const g = v.planlar[0].gorevler[0];
  assert.deepEqual(g.ekSaatler, ['15:45']);
  assert.deepEqual(M.gorevSaatleri(g), ['15:45', '16:00']);
  const a = M.alarmlar(v, new Date('2026-12-07T08:00:00').getTime(), 1).filter((x) => x.tur === 'is');
  const saat = (x) => new Date(x.zaman).toTimeString().slice(0, 5);
  assert.deepEqual(a.map(saat), ['15:45', '16:00', '17:00', '18:00', '19:00']);
  assert.equal(a[0].kosullu, undefined);
  assert.ok(a.slice(1).every((x) => x.kosullu));
  assert.equal(new Set(a.map((x) => x.id)).size, 5);
  // saat kaldırılınca ekler de gider
  const s = M.planEkle(v, { ad: 'B', gorevler: [{ ad: 'x', gunler: [1], saat: null, ekSaatler: ['10:00'], tekrarDk: 30 }] }, '2026-12-07');
  assert.equal(s.gorevler[0].ekSaatler, undefined); assert.equal(s.gorevler[0].tekrarDk, undefined);
});

test('programdan silinen işin dünden kalanı gider', () => {
  const v = M.yeniVeri('2026-12-04'); v.kurulum = true;
  const p = M.planEkle(v, { ad: 'Spor', gorevler: [{ id: 'el', ad: 'El', dk: 15, gunler: [0, 1, 2, 3, 4, 5, 6] }, { id: 'bar', ad: 'Barfiks', dk: 15, gunler: [0, 1, 2, 3, 4, 5, 6] }] }, '2026-12-04');
  const bar = M.gunIsleri(v, '2026-12-04').find((o) => o.gorevId === 'bar');
  M.isaretle(v, bar.id, 'yapildi', '2026-12-04');
  M.gunDonumu(v, '2026-12-05');
  assert.ok(M.kalanlar(v).some((o) => o.gorevId === 'el'));
  M.planGuncelle(v, p.id, { ...p, gorevler: [p.gorevler.find((g) => g.id === 'bar')] }, '2026-12-05');
  assert.ok(!M.kalanlar(v).some((o) => o.gorevId === 'el'));
  assert.ok(!Object.values(v.ornekler).some((o) => o.gorevId === 'el' && o.durum === 'bekliyor'));
  assert.ok(Object.values(v.ornekler).some((o) => o.gorevId === 'bar' && o.durum === 'yapildi')); // yapılan geçmiş durur
});

test('randevuya önceden haber', () => {
  const v = M.yeniVeri('2026-12-06'); v.kurulum = true;
  v.notlar.push({ id: 'n1', baslik: 'Dişçi', tarih: '2026-12-08', saat: '15:00', tekrar: 'yok', onceden: [60, 1440, 1440, 2], aciklama: '', istisna: [], hatirlat: true });
  const a = M.alarmlar(v, new Date('2026-12-06T08:00:00').getTime()).filter((x) => x.tur === 'not');
  const z = (x) => new Date(x.zaman).toString().slice(4, 21);
  assert.deepEqual(a.map(z), ['Dec 07 2026 15:00', 'Dec 08 2026 14:00', 'Dec 08 2026 15:00']);
  assert.equal(new Set(a.map((x) => x.id)).size, 3);
  assert.equal(M.oncedenYazi(1440), '1 gün'); assert.equal(M.oncedenYazi(90), '1 saat 30 dk');
  v.notBitti['n1|2026-12-08'] = true; // yapıldı denince önceden haberler de gelmez
  assert.equal(M.alarmlar(v, new Date('2026-12-06T08:00:00').getTime()).filter((x) => x.tur === 'not').length, 0);
});

test('aylık rapor ve yıl özeti', () => {
  const v = kur(); // plan 30 Kasım'da başladı, bugün 7 Aralık Pazartesi
  const yap = (gorev, d, durum = 'yapildi') => M.isaretle(v, `oe|${gorev}|${d}`, durum, d);
  yap('canli', '2026-11-30');
  yap('unite', '2026-12-01'); yap('tekrar', '2026-12-01', 'kisa'); yap('canli', '2026-12-02');
  // 3 Aralık Perşembe hiçbir şey yapılmadı: seri kırılır
  yap('canli', '2026-12-04'); yap('unite', '2026-12-05'); yap('unite', '2026-12-06'); // Pazar da yapıldı
  v.notlar.push({ id: 'n1', baslik: 'Su iç', tarih: '2026-12-01', saat: null, tekrar: 'gun', istisna: [] });
  v.notBitti['n1|2026-12-02'] = true; v.notBitti['n1|2026-12-03'] = 'atla'; // "yapılmadı" sayılmaz
  const a = M.ayOzeti(v, '2026-12', PZT);
  assert.equal(a.ayAd, 'Aralık'); assert.equal(a.bitti, false);
  assert.deepEqual([a.planIs, a.notIs, a.toplam, a.kisa], [6, 1, 7, 1]);
  assert.equal(a.dakika, 15 + 5 + 25 + 25 + 15 + 15); // kısa yapılan tekrar 5 dk
  assert.deepEqual([a.oeDk, a.canli], [100, 2]);
  assert.deepEqual([a.gunSayisi, a.aktifGun, a.enUzunSeri], [7, 5, 3]); // 4-5-6 Aralık
  assert.deepEqual(a.enDolu, { tarih: '2026-12-01', sayi: 2 });
  assert.equal(a.enIyiGun, 1); // Salı
  assert.deepEqual(a.enCokIs, { ad: 'Ünite dersi', sayi: 3 });
  assert.equal(a.planlar[0].ad, 'Open English');
  assert.deepEqual(a.gecen, { toplam: 1, dakika: 25, aktifGun: 1, ayAd: 'Kasım' });
  // kurulumdan önceki ayın raporu boş, geçen ay yok
  assert.equal(M.ayOzeti(v, '2026-10', PZT).toplam, 0);
  assert.equal(M.ayOzeti(v, '2026-11', PZT).gecen, null);
  const y = M.yilOzeti(v, 2026, PZT);
  assert.equal(y.toplam, 8); assert.equal(y.aylar[10], 1); assert.equal(y.aylar[11], 7); assert.equal(y.enIyiAy, 11);
  assert.equal(M.ayEkle('2026-01', -1), '2025-12');
  assert.deepEqual(M.ayAraligi('2028-02'), ['2028-02-01', '2028-02-29']);
});

test('yaklaşanlar: ileri tarihliler sıralı, her gün tekrar edenler yok', () => {
  const v = M.yeniVeri('2026-12-07');
  const not = (id, tarih, saat, tekrar = 'yok') => v.notlar.push({ id, baslik: id, tarih, saat, tekrar, aciklama: '', istisna: [], hatirlat: true });
  not('dis', '2026-12-08', '12:45'); not('kuafor', '2027-02-10', '14:00'); not('su', '2026-12-01', '10:00', 'gun');
  not('bugun', '2026-12-07', '18:00'); not('eski', '2026-12-01', null); not('kira', '2026-11-15', null, 'ay'); not('bitti', '2026-12-09', null);
  v.notBitti['bitti|2026-12-09'] = true;
  assert.deepEqual(M.yaklasanlar(v, '2026-12-07').map((x) => `${x.n.id} ${x.d}`), ['dis 2026-12-08', 'kira 2026-12-15', 'kuafor 2027-02-10']);
});

test('tek seferlik hatırlatma günü geçince aktarılmaz, yapılmadıysa silinir', () => {
  const v = M.yeniVeri('2026-12-01');
  const not = (id, tarih, tekrar = 'yok') => v.notlar.push({ id, baslik: id, tarih, saat: '12:45', tekrar, aciklama: '', istisna: [], hatirlat: true });
  not('dis', '2026-12-07'); not('yapilan', '2026-12-07'); not('atlanan', '2026-12-07'); not('haftalik', '2026-12-01', 'hafta'); not('yarin', '2026-12-09');
  v.notBitti['yapilan|2026-12-07'] = true; v.notBitti['atlanan|2026-12-07'] = 'atla';
  M.gunDonumu(v, '2026-12-08');
  assert.deepEqual(v.notlar.map((n) => n.id).sort(), ['haftalik', 'yapilan', 'yarin']);
  assert.equal(v.notBitti['atlanan|2026-12-07'], undefined);
  assert.ok(!M.gunNotlari(v, '2026-12-08').some((n) => n.id === 'dis'));
});
