/* iPlan — uygulamanın beyni. Ekranla ilgisi yok: planlar, kalanlar, seri, hatırlatma hesapları.
   Hem telefonda (WebView) hem testte (node) çalışır. */
(function (kok) {
  'use strict';
  const M = {};

  // ---------- tarih yardımcıları (her şey yerel saat, 'YYYY-MM-DD') ----------
  const iki = (n) => String(n).padStart(2, '0');
  M.tarihStr = (d) => `${d.getFullYear()}-${iki(d.getMonth() + 1)}-${iki(d.getDate())}`;
  M.tarihOku = (s) => { const [y, m, g] = s.split('-').map(Number); return new Date(y, m - 1, g); };
  M.gunEkle = (s, n) => { const d = M.tarihOku(s); d.setDate(d.getDate() + n); return M.tarihStr(d); };
  M.haftaGunu = (s) => (M.tarihOku(s).getDay() + 6) % 7; // 0 = Pazartesi … 6 = Pazar
  M.haftaBasi = (s) => M.gunEkle(s, -M.haftaGunu(s));
  M.gunFarki = (a, b) => Math.round((M.tarihOku(b) - M.tarihOku(a)) / 86400000);
  M.saatMs = (tarih, saat) => { const d = M.tarihOku(tarih); const [h, m] = saat.split(':').map(Number); d.setHours(h, m, 0, 0); return d.getTime(); };
  M.saatStr = (ms) => { const d = new Date(ms); return `${iki(d.getHours())}:${iki(d.getMinutes())}`; };
  M.GUNLER = ['Pazartesi', 'Salı', 'Çarşamba', 'Perşembe', 'Cuma', 'Cumartesi', 'Pazar'];
  M.KISA = ['Pzt', 'Sal', 'Çar', 'Per', 'Cum', 'Cmt', 'Paz'];
  M.AYLAR = ['Ocak', 'Şubat', 'Mart', 'Nisan', 'Mayıs', 'Haziran', 'Temmuz', 'Ağustos', 'Eylül', 'Ekim', 'Kasım', 'Aralık'];
  M.guzelTarih = (s) => { const d = M.tarihOku(s); return `${d.getDate()} ${M.AYLAR[d.getMonth()]} ${M.GUNLER[M.haftaGunu(s)]}`; };
  M.kimlik = (on) => on + Math.random().toString(36).slice(2, 9);

  // ---------- veri ----------
  M.yeniVeri = (bugun) => ({
    surum: 1,
    ad: '',
    kurulum: false,
    ayar: { ogle: '12:30', aksam: '21:00', eveDk: 30, gunlukSinir: 3, ozet: true },
    planlar: [],
    ornekler: {},   // sadece değişen işler saklanır; değişmeyenler plan şablonundan hesaplanır
    notlar: [],
    notBitti: {},
    ara: null,
    eve: null,
    sonKontrol: M.gunEkle(bugun, -1),
    olusturma: bugun,
  });

  M.oePlani = (bugun) => ({
    id: 'oe', ad: 'Open English', simge: '🇬🇧', renk: '#3b6cf6', baslangic: bugun, aktif: true,
    gorevler: [
      { id: 'canli', ad: 'Canlı ders', dk: 25, gunler: [0, 2, 4], kisalmaz: true, aylikSinir: 12,
        aciklama: '25 dakikalık canlı derse katıl. Akşam kalabalık olabiliyor, bir gün önceden yer ayırtmak işini kolaylaştırır.' },
      ...M.OE_BOLUNMUS,
    ],
  });
  /** İki parçalı işler ayrı ayrı: birini yapıp diğerini aktarabilesin. */
  M.OE_BOLUNMUS = [
    { id: 'unite', ad: 'Ünite dersi', dk: 15, gunler: [1, 3, 5, 6], aciklama: 'Sıradaki dersi bitir.' },
    { id: 'tekrar', ad: 'Sesli tekrar', dk: 5, gunler: [1, 5], aciklama: 'Ünite dersindeki cümleleri 3-5 dakika sesli söyle.' },
    { id: 'okuma', ad: 'Haber metni', dk: 10, gunler: [3], aciklama: 'Seviyene uygun bir haber metni oku, soruları çöz.' },
    { id: 'jenny', ad: 'Jenny ile sohbet', dk: 5, gunler: [3], aciklama: '2-3 dakika Jenny ile haber metnindeki kelimelerle sohbet et.' },
  ];
  /** Eski Open English planını (birleşik işler) yeni bölünmüş hâline çevirir. Geçmiş korunur. Değiştiyse true. */
  M.oeBol = (v, bugun) => {
    const p = M.plan(v, 'oe');
    if (!p || p.gorevler.some((g) => g.id === 'tekrar' || g.id === 'jenny')) return false;
    const unite = p.gorevler.find((g) => g.id === 'unite'), okuma = p.gorevler.find((g) => g.id === 'okuma');
    if (!(unite && unite.ad.includes('+')) && !(okuma && okuma.ad.includes('+'))) return false;
    const yeni = [];
    for (const g of p.gorevler) {
      if (g.id === 'unite' && g.ad.includes('+')) { const [a, b] = M.OE_BOLUNMUS; yeni.push({ ...a, gunler: g.gunler }, { ...b, gunler: g.gunler }); }
      else if (g.id === 'okuma' && g.ad.includes('+')) { const [, , a, b] = M.OE_BOLUNMUS; yeni.push({ ...a, gunler: g.gunler }, { ...b, gunler: g.gunler }); }
      else yeni.push(g);
    }
    M.planGuncelle(v, 'oe', { ...p, gorevler: yeni }, bugun);
    if (v.ayar && v.ayar.gunlukSinir === 2) v.ayar.gunlukSinir = 3; // işler bölündü, gün daha çabuk dolmasın
    return true;
  };

  /** 5 Aralık 2026: ünite dersi haftada 2 günden 3 güne (Perşembe eklendi). Bir kez uygulanır, geçmiş korunur. */
  M.uniteGunEkle = (v, bugun) => {
    v.gocler = v.gocler || {};
    if (v.gocler.unitePersembe) return false;
    v.gocler.unitePersembe = true;
    const p = M.plan(v, 'oe');
    const u = p && p.gorevler.find((g) => g.id === 'unite');
    if (!u || u.gunler.includes(3) || u.gunler.join() !== '1,5') return false; // kendisi değiştirdiyse dokunma
    M.planGuncelle(v, 'oe', { ...p, gorevler: p.gorevler.map((g) => (g.id === 'unite' ? { ...g, gunler: [1, 3, 5] } : g)) }, bugun);
    return true;
  };

  /** 5 Aralık 2026: ünite dersi Pazar da (haftada 4 gün). Pazar yapılırsa seri uzar, yapılmazsa bozulmaz. Bir kez uygulanır. */
  M.unitePazar = (v, bugun) => {
    v.gocler = v.gocler || {};
    if (v.gocler.unitePazar) return false;
    v.gocler.unitePazar = true;
    const p = M.plan(v, 'oe');
    const u = p && p.gorevler.find((g) => g.id === 'unite');
    if (!u || u.gunler.includes(6) || u.gunler.join() !== '1,3,5') return false; // kendisi değiştirdiyse dokunma
    M.planGuncelle(v, 'oe', { ...p, gorevler: p.gorevler.map((g) => (g.id === 'unite' ? { ...g, gunler: [1, 3, 5, 6] } : g)) }, bugun);
    return true;
  };

  /** Bitiş tarihi olan planda kaçıncı gün olduğu. */
  M.planIlerleme = (p, bugun) => {
    if (!p.bitis) return null;
    const toplam = M.gunFarki(p.baslangic, p.bitis) + 1;
    const gun = Math.min(Math.max(M.gunFarki(p.baslangic, bugun) + 1, 0), toplam);
    return { gun, toplam, bitti: bugun > p.bitis };
  };
  /** Planın kendi serisi: o planın işi olan günlerde üst üste en az bir iş yapılan gün sayısı. */
  M.planSeri = (v, p, bugun) => {
    let seri = 0;
    for (let i = 0; i < 400; i++) {
      const d = M.gunEkle(bugun, -i);
      if (d < p.baslangic) break;
      const isler = M.gunIsleri(v, d).filter((o) => o.planId === p.id && o.durum !== 'ara' && o.durum !== 'birakildi');
      if (isler.some(M.bittiMi)) { seri++; continue; }
      if (i === 0 || M.araMi(v, d) || M.haftaGunu(d) === 6 || durakta(p, d)) continue; // bugün bitmedi / ara / Pazar / durdurulmuş: nötr
      const kacti = isler.length || Object.values(v.ornekler).some((o) => o.planId === p.id && o.asil === d && o.durum !== 'ara');
      if (!kacti) continue; // o gün bu planın işi yoktu
      break;
    }
    return seri;
  };
  /** Planın bugün olmayan görevlerini yalnız bugüne bir kez ekler ("Bugün de başlayalım"). */
  M.bugunBaslat = (v, pId, bugun) => {
    const p = M.plan(v, pId); if (!p) return 0;
    let n = 0;
    for (const g of p.gorevler) {
      const id = ornekId(p.id, g.id, bugun);
      if (M.gunIsleri(v, bugun).some((o) => o.id === id)) continue;
      v.ornekler[id] = { id, planId: p.id, gorevId: g.id, asil: bugun, tarih: bugun, durum: 'bekliyor', bitis: null };
      n++;
    }
    return n;
  };

  // ---------- ara verme ----------
  M.araMi = (v, d) => !!(v.ara && d >= v.ara.bas && (v.ara.bit == null || d <= v.ara.bit)) ||
    (v.aralar || []).some((a) => d >= a.bas && d <= a.bit);
  /** Arayı kapatır ama günlerini unutmaz (bitmiş aralar v.aralar'da kalır, seri ve puan korunur). */
  M.araBitir = (v, bugun, elle) => {
    if (!v.ara) return;
    const a = v.ara;
    const bit = elle ? M.gunEkle(bugun, -1) : a.bit;
    if (bit != null && bit >= a.bas) v.aralar = [...(v.aralar || []), { neden: a.neden, bas: a.bas, bit }].slice(-50);
    v.aradanDondu = { neden: a.neden, tarih: bugun };
    v.ara = null;
  };

  // ---------- plan durdurma: durulan günler boş sayılır ----------
  M.planDurdur = (v, p, bugun) => { if (!p.aktif) return; p.aktif = false; p.durdu = bugun; };
  M.planBaslat = (v, p, bugun) => {
    if (p.aktif) return;
    p.aktif = true;
    if (p.durdu && p.durdu < bugun) p.duraklar = [...(p.duraklar || []), { bas: p.durdu, bit: M.gunEkle(bugun, -1) }];
    delete p.durdu;
    if (bugun < p.baslangic) p.baslangic = bugun;
  };
  const durakta = (p, d) => (p.duraklar || []).some((k) => d >= k.bas && d <= k.bit);
  /** Planın şablonuna göre g görevi d gününde var mı (başlangıç, bitiş, durak, gün değişikliği dahil). */
  const sablonda = (p, g, d) => p.aktif && d >= p.baslangic && !(p.bitis && d > p.bitis) && !durakta(p, d) &&
    !(g.baslangic && d < g.baslangic) && (g.degisim && d < g.degisim.tarih ? g.degisim.eski : g.gunler).includes(M.haftaGunu(d));

  // ---------- işler (plan örnekleri) ----------
  const ornekId = (pId, gId, asil) => `${pId}|${gId}|${asil}`;
  M.ornekParca = (id) => { const [planId, gorevId, asil] = id.split('|'); return { planId, gorevId, asil }; };
  M.plan = (v, id) => v.planlar.find((p) => p.id === id);
  M.gorev = (v, pId, gId) => { const p = M.plan(v, pId); return p && p.gorevler.find((g) => g.id === gId); };

  /** Şablondan doğan (değişmemiş) işi ya da saklanan hâlini verir. */
  M.ornek = (v, id) => {
    if (v.ornekler[id]) return v.ornekler[id];
    const { planId, gorevId, asil } = M.ornekParca(id);
    return { id, planId, gorevId, asil, tarih: asil, durum: 'bekliyor', bitis: null };
  };
  const sakla = (v, o) => { v.ornekler[o.id] = { ...o }; return v.ornekler[o.id]; };

  /** Bir günün işleri: şablondan gelenler + o güne taşınanlar. */
  M.gunIsleri = (v, d) => {
    const liste = [];
    const gun = M.haftaGunu(d);
    for (const p of v.planlar) {
      if (!p.aktif || d < p.baslangic || (p.bitis && d > p.bitis) || durakta(p, d)) continue;
      for (const g of p.gorevler) {
        // sonradan eklenen görev geçmişe yazılmaz; gün değiştiyse geçmiş eski düzenle kalır
        if (!sablonda(p, g, d)) continue;
        const o = M.ornek(v, ornekId(p.id, g.id, d));
        if (o.tarih === d) liste.push(o);
      }
    }
    for (const o of Object.values(v.ornekler)) {
      if (o.tarih === d && !liste.some((x) => x.id === o.id)) liste.push(o);
    }
    return liste.filter((o) => M.gorev(v, o.planId, o.gorevId) || o.ad);
  };

  /** Programdan silinen işin bekleyen kayıtları da gider (geçmişte yapılanlar kalır). */
  M.sahipsizTemizle = (v, bugun) => {
    for (const [k, o] of Object.entries(v.ornekler))
      if (o.durum === 'bekliyor' && (o.tarih == null || o.tarih >= bugun) && !M.gorev(v, o.planId, o.gorevId)) delete v.ornekler[k];
  };
  /** Tek seferlik hatırlatma günü geçince aktarılmaz: yapılmadıysa silinir (yapılanlar raporlar için kalır). */
  M.eskiNotlariSil = (v, bugun) => {
    const sil = new Set(v.notlar.filter((n) => n.tekrar === 'yok' && n.tarih < bugun && v.notBitti[`${n.id}|${n.tarih}`] !== true).map((n) => n.id));
    if (!sil.size) return;
    v.notlar = v.notlar.filter((n) => !sil.has(n.id));
    for (const k of Object.keys(v.notBitti)) if (sil.has(k.split('|')[0])) delete v.notBitti[k];
  };
  M.kalanlar = (v) => Object.values(v.ornekler).filter((o) => o.tarih == null && o.durum === 'bekliyor' && M.gorev(v, o.planId, o.gorevId))
    .sort((a, b) => (a.asil < b.asil ? -1 : 1));

  /** İşin adı: bitmiş işte o günkü adı (sonradan ad değişse de geçmiş değişmez), yoksa görevin şimdiki adı. */
  M.isAdi = (v, o) => { if (o.ad && o.durum !== 'bekliyor') return o.ad; const g = M.gorev(v, o.planId, o.gorevId); return g ? g.ad : (o.ad || 'İş'); };
  M.bittiMi = (o) => o.durum === 'yapildi' || o.durum === 'kisa';

  M.isaretle = (v, id, durum, bugun) => {
    const o = sakla(v, M.ornek(v, id));
    const g = M.gorev(v, o.planId, o.gorevId);
    if (g) o.ad = g.ad;
    if (durum === 'kisa' && g && g.kisalmaz) durum = 'yapildi';
    o.durum = durum;
    if (durum === 'bekliyor') o.bitis = null;
    else { o.bitis = bugun; if (o.tarih == null || o.tarih > bugun) o.tarih = bugun; }
    return o;
  };

  M.gunYuku = (v, d) => M.gunIsleri(v, d).length;

  /** Yarın Pazar ise Pazartesi'ye atar (Pazar dinlenme günü). */
  M.yarin = (bugun) => { const y = M.gunEkle(bugun, 1); return M.haftaGunu(y) === 6 ? M.gunEkle(y, 1) : y; };

  /** Taşımadan önce kontrol: gün doluysa uyarı ve boş bir gün önerisi. */
  M.tasimaKontrol = (v, hedef, haricId) => {
    const yuk = M.gunIsleri(v, hedef).filter((o) => o.id !== haricId).length;
    if (yuk < v.ayar.gunlukSinir) return { dolu: false };
    let oneri = null;
    for (let i = 1; i <= 14 && !oneri; i++) {
      const d = M.gunEkle(hedef, i);
      if (M.haftaGunu(d) === 6 || M.araMi(v, d)) continue;
      if (M.gunIsleri(v, d).filter((o) => o.id !== haricId).length < v.ayar.gunlukSinir) oneri = d;
    }
    return { dolu: true, yuk, oneri };
  };

  M.tasi = (v, id, hedef) => {
    const o = sakla(v, M.ornek(v, id));
    const g = M.gorev(v, o.planId, o.gorevId);
    if (g) o.ad = g.ad;
    o.tarih = hedef; o.durum = 'bekliyor'; o.bitis = null;
    return o;
  };

  M.birak = (v, id) => { const o = sakla(v, M.ornek(v, id)); o.durum = 'birakildi'; return o; };

  // ---------- gün dönümü: geçmiş günlerde yapılmayan işler "kalanlar"a düşer ----------
  M.gunDonumu = (v, bugun) => {
    M.sahipsizTemizle(v, bugun);
    M.eskiNotlariSil(v, bugun);
    const degisti = [];
    let bas = v.sonKontrol ? M.gunEkle(v.sonKontrol, 1) : M.gunEkle(bugun, -1);
    const enEski = M.gunEkle(bugun, -60); // uzun süre açılmasa da geçmiş günler işlenir
    if (bas < enEski) bas = enEski;
    for (let d = bas; d < bugun; d = M.gunEkle(d, 1)) {
      const durdu = M.araMi(v, d);
      for (const o of M.gunIsleri(v, d)) {
        if (o.durum !== 'bekliyor') continue;
        const k = sakla(v, o);
        const g = M.gorev(v, k.planId, k.gorevId);
        if (g) k.ad = g.ad;
        if (durdu && !(g && g.aylikSinir)) k.durum = 'ara';
        else if (M.haftaGunu(d) === 6 && k.asil === d && !(g && g.aylikSinir)) k.durum = 'birakildi'; // Pazar fazladandır, borç olmaz
        else k.tarih = null; // kalanlara
        degisti.push(k.id);
      }
    }
    // Çok eski kalanlar ve ayı geçen canlı dersler bırakılır (kaç tane olduğu kullanıcıya söylenir)
    let birakilan = 0;
    for (const o of M.kalanlar(v)) {
      const g = M.gorev(v, o.planId, o.gorevId);
      if (M.gunFarki(o.asil, bugun) > 14 || (g && g.aylikSinir && o.asil.slice(0, 7) < bugun.slice(0, 7))) { o.durum = 'birakildi'; degisti.push(o.id); birakilan++; }
    }
    // Aynı işten birden çok kalan birikmesin: en yenisi kalır, kaç gündür kaldığını bilir (canlı ders hariç, her biri ayrı sayılır)
    const enYeni = {};
    for (const o of M.kalanlar(v).reverse()) {
      const g = M.gorev(v, o.planId, o.gorevId);
      if (g && g.aylikSinir) continue;
      const k = `${o.planId}|${o.gorevId}`;
      if (!enYeni[k]) { enYeni[k] = o; continue; }
      enYeni[k].birikti = (enYeni[k].birikti || 1) + (o.birikti || 1);
      o.durum = 'birakildi'; degisti.push(o.id);
    }
    if (birakilan) v.sonBirakilan = (v.sonBirakilan || 0) + birakilan;
    // Ara bitti mi? (geçmiş günler işlendikten sonra kapatılır)
    if (v.ara && v.ara.bit != null && v.ara.bit < bugun) { M.araBitir(v, bugun); degisti.push('ara'); }
    v.sonKontrol = M.gunEkle(bugun, -1);
    if (v.eve && v.eve.tarih !== bugun) v.eve = null;
    return degisti;
  };

  // ---------- sayaçlar ----------
  /** Bir günde "girdin" mi: en az bir iş yapıldı ya da kısa yapıldı. */
  M.girdiMi = (v, d) => M.gunIsleri(v, d).some(M.bittiMi) ||
    Object.values(v.ornekler).some((o) => M.bittiMi(o) && o.tarih === d);

  /** Seri: art arda "girdiğin" günler. Pazar, iş olmayan günler ve ara günleri bozmaz. */
  M.seri = (v, bugun) => {
    let seri = 0;
    for (let i = 0; i < 400; i++) {
      const d = M.gunEkle(bugun, -i);
      if (d < v.olusturma) break;
      if (M.girdiMi(v, d)) { seri++; continue; }
      if (i === 0) continue;                              // bugün henüz bitmedi
      if (M.araMi(v, d) || M.haftaGunu(d) === 6) continue; // nötr gün
      const planli = M.gunIsleri(v, d).some((o) => o.durum !== 'birakildi' && o.durum !== 'ara') ||
        Object.values(v.ornekler).some((o) => o.asil === d && o.durum !== 'ara');
      if (!planli) continue;                              // dinlenme günü
      break;
    }
    return seri;
  };

  /** Haftalık puan: işi olan günlerden kaçında girdin (bugüne kadar). */
  M.haftaPuani = (v, bugun) => {
    const bas = M.haftaBasi(bugun);
    let gun = 0, girdi = 0;
    for (let i = 0; i < 7; i++) {
      const d = M.gunEkle(bas, i);
      if (d > bugun) break;
      if (M.araMi(v, d)) continue;
      const g = M.girdiMi(v, d);
      if (M.haftaGunu(d) === 6 && !g) continue; // Pazar yapılmadıysa sayılmaz, yapıldıysa artı
      const planli = g || Object.values(v.ornekler).some((o) => o.asil === d && o.durum !== 'ara') ||
        v.planlar.some((p) => p.gorevler.some((x) => sablonda(p, x, d)));
      if (planli) gun++;
      if (g) girdi++;
    }
    return { gun, girdi };
  };

  /**
   * Haftalık hedef: bu haftanın gerçek günlerinde (Pzt–Cmt; ara ve durak hariç) kaç kere planlandı, kaçı yapıldı (kısa = yarım).
   * Pazar hedefe girmez, yapılırsa fazladan sayılır. Başka haftadan taşınan iş kendi haftasına sayılır.
   */
  M.haftaKota = (v, p, bugun) => {
    const bas = M.haftaBasi(bugun), son = M.gunEkle(bas, 6);
    return p.gorevler.map((g) => {
      let yapilan = 0, hedef = 0;
      for (let i = 0; i < 6; i++) { const d = M.gunEkle(bas, i); if (sablonda(p, g, d) && !M.araMi(v, d)) hedef++; }
      for (const o of Object.values(v.ornekler)) {
        if (o.planId !== p.id || o.gorevId !== g.id || !M.bittiMi(o)) continue;
        if (o.asil >= bas && o.asil <= son) yapilan += o.durum === 'kisa' ? 0.5 : 1;
      }
      return { gorev: g, hedef, yapilan };
    });
  };

  /** Aylık sınırlı görevler (canlı ders): bu ay kaç tane yapıldı. */
  M.aylikSayac = (v, p, g, bugun) => {
    const ay = bugun.slice(0, 7);
    let n = 0;
    for (const o of Object.values(v.ornekler)) if (o.planId === p.id && o.gorevId === g.id && o.durum === 'yapildi' && o.tarih && o.tarih.slice(0, 7) === ay) n++;
    const ayinSonu = (() => { const d = M.tarihOku(bugun); d.setMonth(d.getMonth() + 1, 0); return M.tarihStr(d); })();
    return { kullanilan: n, sinir: g.aylikSinir, kalanGun: M.gunFarki(bugun, ayinSonu) };
  };

  // ---------- dönem özetleri: aylık rapor ve yıl özeti (hepsi telefonda hesaplanır) ----------
  /** Bir işin kaç dakika sayıldığı: kısa yapılan en çok 5 dk. */
  const isDk = (g, o) => (!g || !g.dk ? 0 : o.durum === 'kisa' ? Math.min(5, g.dk) : g.dk);
  /** bas..son arasında (kurulum gününe ve bugüne kırpılır) neler yapıldı. */
  M.donemOzeti = (v, bas, son, bugun) => {
    const ilk = v.olusturma && v.olusturma > bas ? v.olusturma : bas;
    const sonGun = son > bugun ? bugun : son;
    const gunler = {}; // tarih -> { plan, not }
    const planlar = {}, isler = {};
    let planIs = 0, notIs = 0, kisa = 0, dakika = 0, oeDk = 0, canli = 0;
    const say = (d, tur) => { (gunler[d] = gunler[d] || { plan: 0, not: 0 })[tur]++; };
    for (const o of Object.values(v.ornekler)) {
      if (!M.bittiMi(o) || !o.tarih || o.tarih < ilk || o.tarih > sonGun) continue;
      const g = M.gorev(v, o.planId, o.gorevId), p = M.plan(v, o.planId);
      const dk = isDk(g, o);
      planIs++; dakika += dk;
      if (o.durum === 'kisa') kisa++;
      if (o.planId === 'oe') oeDk += dk;
      if (g && g.aylikSinir && o.durum === 'yapildi') canli++;
      say(o.tarih, 'plan');
      const pk = planlar[o.planId] = planlar[o.planId] || { id: o.planId, ad: p ? p.ad : 'Eski plan', simge: p ? p.simge : '📌', renk: p ? p.renk : '#8b6cff', is: 0, dk: 0 };
      pk.is++; pk.dk += dk;
      const ad = M.isAdi(v, o); isler[ad] = (isler[ad] || 0) + 1;
    }
    for (const [k, x] of Object.entries(v.notBitti || {})) {
      if (x !== true) continue;
      const d = k.slice(k.lastIndexOf('|') + 1);
      if (d < ilk || d > sonGun) continue;
      notIs++; say(d, 'not');
    }
    // Günler: aktif gün, en dolu gün, haftanın günleri ve dönem içindeki en uzun seri (seri ile aynı kural)
    const haftaGunleri = [0, 0, 0, 0, 0, 0, 0];
    let gunSayisi = 0, aktifGun = 0, seri = 0, enUzunSeri = 0, enDolu = null;
    for (let d = ilk; d <= sonGun; d = M.gunEkle(d, 1)) {
      gunSayisi++;
      const x = gunler[d], n = x ? x.plan + x.not : 0;
      if (n) { aktifGun++; haftaGunleri[M.haftaGunu(d)] += n; if (!enDolu || n > enDolu.sayi) enDolu = { tarih: d, sayi: n }; }
      if (x && x.plan) { seri++; if (seri > enUzunSeri) enUzunSeri = seri; continue; }
      if (d === bugun || M.araMi(v, d) || M.haftaGunu(d) === 6) continue; // nötr gün
      const planli = M.gunIsleri(v, d).some((o) => o.durum !== 'birakildi' && o.durum !== 'ara') ||
        Object.values(v.ornekler).some((o) => o.asil === d && o.durum !== 'ara');
      if (planli) seri = 0;
    }
    const enIyi = Math.max(...haftaGunleri);
    const cokIs = Object.entries(isler).sort((a, b) => b[1] - a[1])[0];
    return {
      bas: ilk, son: sonGun, gunSayisi, aktifGun, toplam: planIs + notIs, planIs, notIs, kisa, dakika, oeDk, canli,
      enUzunSeri, enDolu, haftaGunleri, enIyiGun: enIyi ? haftaGunleri.indexOf(enIyi) : null,
      enCokIs: cokIs ? { ad: cokIs[0], sayi: cokIs[1] } : null,
      enCokIsler: Object.entries(isler).sort((a, b) => b[1] - a[1]).slice(0, 5).map(([ad, sayi]) => ({ ad, sayi })),
      planlar: Object.values(planlar).sort((a, b) => b.is - a.is), gunler,
    };
  };
  /** 'YYYY-MM' ayının ilk ve son günü. */
  M.ayAraligi = (ay) => { const [y, m] = ay.split('-').map(Number); return [`${ay}-01`, M.tarihStr(new Date(y, m, 0))]; };
  M.ayEkle = (ay, n) => { const [y, m] = ay.split('-').map(Number); return M.tarihStr(new Date(y, m - 1 + n, 1)).slice(0, 7); };
  /** Aylık rapor: o ay + geçen ayla karşılaştırma. */
  M.ayOzeti = (v, ay, bugun) => {
    const [bas, son] = M.ayAraligi(ay);
    const o = M.donemOzeti(v, bas, son, bugun);
    const [gb, gs] = M.ayAraligi(M.ayEkle(ay, -1));
    const g = v.olusturma && gs < v.olusturma ? null : M.donemOzeti(v, gb, gs, bugun);
    return { ...o, ay, ayAd: M.AYLAR[+ay.slice(5) - 1], yil: +ay.slice(0, 4), bitti: son < bugun,
      gecen: g && g.toplam ? { toplam: g.toplam, dakika: g.dakika, aktifGun: g.aktifGun, ayAd: M.AYLAR[+gb.slice(5, 7) - 1] } : null };
  };
  /** Yıl özeti: yıl boyunca her şey + ay ay dağılım. */
  M.yilOzeti = (v, yil, bugun) => {
    const o = M.donemOzeti(v, `${yil}-01-01`, `${yil}-12-31`, bugun);
    const aylar = Array(12).fill(0);
    for (const [d, x] of Object.entries(o.gunler)) aylar[+d.slice(5, 7) - 1] += x.plan + x.not;
    const enIyi = Math.max(...aylar);
    return { ...o, yil, aylar, enIyiAy: enIyi ? aylar.indexOf(enIyi) : null };
  };

  // ---------- notlar ----------
  M.notGunuMu = (n, d) => {
    if (d < n.tarih || (n.bitis && d > n.bitis) || (n.istisna || []).includes(d)) return false;
    switch (n.tekrar) {
      case 'gun': return true;
      case 'hafta': return M.haftaGunu(d) === M.haftaGunu(n.tarih);
      case 'ay': { // 31'ine kurulan not kısa aylarda ayın son günü çıkar
        const x = M.tarihOku(d), ayinSonu = new Date(x.getFullYear(), x.getMonth() + 1, 0).getDate();
        return x.getDate() === Math.min(M.tarihOku(n.tarih).getDate(), ayinSonu);
      }
      default: return d === n.tarih;
    }
  };
  /** Yarından itibaren yaklaşan hatırlatmalar (her gün tekrar edenler hariç): tek seferlikler tarihinde, haftalık/aylıklar sıradaki gününde. */
  M.yaklasanlar = (v, bugun) => {
    const out = [];
    for (const n of v.notlar) {
      if (n.tekrar === 'gun') continue;
      let d = null;
      if (n.tekrar === 'yok') d = n.tarih > bugun && M.notGunuMu(n, n.tarih) ? n.tarih : null;
      else for (let i = 1; i <= 62 && !d; i++) { const g = M.gunEkle(bugun, i); if (M.notGunuMu(n, g)) d = g; }
      if (d && M.notDurum(v, n, d) === 'bekliyor') out.push({ n, d });
    }
    return out.sort((a, b) => (a.d + (a.n.saat || '99')) < (b.d + (b.n.saat || '99')) ? -1 : 1);
  };
  M.gunNotlari = (v, d) => v.notlar.filter((n) => M.notGunuMu(n, d))
    .sort((a, b) => (a.saat || '99') < (b.saat || '99') ? -1 : 1);
  /** Kendi eklediğin işin o günkü durumu: 'yapildi', 'yapilmadi' ya da 'bekliyor'. */
  M.notDurum = (v, n, d) => { const x = v.notBitti[`${n.id}|${d}`]; return x === 'atla' ? 'yapilmadi' : x ? 'yapildi' : 'bekliyor'; };
  M.notBittiMi = (v, n, d) => M.notDurum(v, n, d) === 'yapildi';

  // ---------- hatırlatmalar ----------
  const ozet = (adlar) => adlar.length <= 2 ? adlar.join(' ve ') : `${adlar.slice(0, 2).join(', ')} ve ${adlar.length - 2} iş daha`;
  const sayiId = (s) => { let h = 7; for (const c of s) h = (h * 31 + c.charCodeAt(0)) | 0; return Math.abs(h) % 2000000000 + 1; };

  /** Önümüzdeki günlerin bütün bildirimleri. Telefon bunları kendi alarmıyla kurar. */
  M.alarmlar = (v, simdi, gunSayisi = 14) => {
    const out = [];
    const bugun = M.tarihStr(new Date(simdi));
    for (let i = 0; i < gunSayisi; i++) {
      const d = M.gunEkle(bugun, i);
      const durdu = M.araMi(v, d);
      const isler = durdu ? [] : M.gunIsleri(v, d).filter((o) => o.durum === 'bekliyor');
      const isSaati = (o) => (M.gorev(v, o.planId, o.gorevId) || {}).saat || null;
      const saatliIsler = isler.filter(isSaati);
      const ogleIsler = isler.filter((o) => !isSaati(o));
      const notlar = (durdu && v.ara.notSus) ? [] : M.gunNotlari(v, d).filter((n) => n.hatirlat !== false && M.notDurum(v, n, d) === 'bekliyor');
      const saatsiz = notlar.filter((n) => !n.saat);
      const adlar = isler.map((o) => M.isAdi(v, o));
      if (ogleIsler.length || saatsiz.length) {
        const hepsi = [...ogleIsler.map((o) => M.isAdi(v, o)), ...saatsiz.map((n) => n.baslik)];
        const tek = hepsi.length === 1;
        out.push({ id: sayiId('ogle' + d), tur: 'ogle', zaman: M.saatMs(d, v.ayar.ogle),
          baslik: 'Bugünün planı 📋', metin: ozet(hepsi) + (tek ? (ogleIsler.length ? '. Akşama kadar bir yerine sığdır 💪' : '') : '. Dokun, tek tek işaretle 👆'),
          ids: [...ogleIsler.map((o) => o.id), ...saatsiz.map((n) => `not|${n.id}|${d}`)], eylemler: tek ? ['yapildi'] : [] });
      }
      // Kendi saati olan plan işleri tam saatinde gelir.
      for (const o of saatliIsler) {
        const g = M.gorev(v, o.planId, o.gorevId) || {};
        const pl = M.plan(v, o.planId) || {};
        const baslik = `${pl.simge || '⭐'} ${M.isAdi(v, o)}`;
        const saatler = M.gorevSaatleri(g);
        // Birden çok saat: her saatte gelir; ilki dışındakiler iş bildirimden "Yaptım" denmişse gelmez.
        saatler.forEach((s, j) => out.push({ id: sayiId(j ? `is${o.id}@${s}` : `is${o.id}`), tur: 'is', zaman: M.saatMs(d, s), baslik,
          metin: `⏰ ${s}${g.dk ? ' · ' + g.dk + ' dk' : ''}${pl.ad ? ' · ' + pl.ad : ''}`, ids: [o.id], eylemler: ['yapildi', 'yarina'], ...(j ? { kosullu: true } : {}) }));
        // Yapmazsan tekrar: son saatten sonra en çok 3 kez, gece yarısını geçmeden.
        if (g.tekrarDk > 0 && saatler.length) {
          const son = M.saatMs(d, saatler[saatler.length - 1]), gece = M.saatMs(d, '23:59');
          for (let k = 1; k <= 3; k++) {
            const z = son + k * g.tekrarDk * 60000;
            if (z > gece) break;
            out.push({ id: sayiId(`ist${o.id}#${k}`), tur: 'is', zaman: z, baslik: '🔁 ' + baslik,
              metin: `Hâlâ bekliyor (⏰ ${saatler[saatler.length - 1]})${g.dk ? ' · ' + g.dk + ' dk' : ''}`, ids: [o.id], eylemler: ['yapildi', 'yarina'], kosullu: true });
          }
        }
      }
      const eveVar = i === 0 && v.eve && v.eve.tarih === d;
      if (eveVar) {
        // "Eve geldim": her durumda gelir; bekleyen plan işleri ve hatırlatmaları sayar.
        const bekleyen = [...adlar, ...notlar.map((n) => n.baslik)];
        const tek = isler.length === 1 && !notlar.length;
        out.push({ id: sayiId(`eve${d}${v.eve.zaman}`), tur: 'eve', zaman: v.eve.zaman + v.ayar.eveDk * 60000,
          baslik: bekleyen.length ? 'Hoş geldin 🏠 Sıra bugünkü işinde' : 'Hoş geldin 🏠',
          metin: bekleyen.length ? ozet(bekleyen) + ' seni bekliyor.' + (tek ? '' : ' Dokun, tek tek işaretle 👆') : 'Bugün işin kalmadı 🎉 Dinlenebilirsin.',
          ids: tek ? isler.map((o) => o.id) : [], eylemler: tek ? ['yapildi', 'yarina'] : [] });
      }
      if (isler.length && !eveVar) {
        const tek = isler.length === 1;
        out.push({ id: sayiId('aksam' + d), tur: 'aksam', zaman: M.saatMs(d, v.ayar.aksam), baslik: 'Bugünkü işlerini yaptın mı? ✅',
          metin: ozet(adlar) + ' seni bekliyor.' + (tek ? '' : ' Dokun, tek tek işaretle 👆'),
          ids: isler.map((o) => o.id), eylemler: tek ? ['yapildi', 'yarina'] : [], kosullu: true });
      }
      // Süresiz arada unutulmasın: 3 günde bir öğle saatinde sorulur.
      if (v.ara && v.ara.bit == null && d > v.ara.bas && M.gunFarki(v.ara.bas, d) % 3 === 0) {
        out.push({ id: sayiId('ara' + d), tur: 'ara', zaman: M.saatMs(d, v.ayar.ogle), baslik: 'Dönmeye hazır mısın? 🌱',
          metin: 'Ara veriyorsun, hatırlatmalar susuyor. Hazırsan uygulamayı açıp arayı bitir.', ids: [], eylemler: [] });
      }
      for (const n of notlar.filter((x) => x.saat)) {
        // Önceden haber: randevudan şu kadar önce (ör. 1 gün önce, 1 saat önce)
        for (const m of M.oncedenTemiz(n.onceden)) {
          const z = M.saatMs(d, n.saat) - m * 60000;
          if (z > simdi) out.push({ id: sayiId(`not${n.id}${d}@${m}`), tur: 'not', zaman: z, baslik: '🔔 ' + n.baslik,
            metin: `${M.oncedenYazi(m)} sonra · ${m >= 1440 ? M.GUNLER[M.haftaGunu(d)] + ' ' : ''}⏰ ${n.saat}`, ids: [`not|${n.id}|${d}`], eylemler: ['yapildi'], kosullu: true });
        }
        out.push({ id: sayiId(`not${n.id}${d}`), tur: 'not', zaman: M.saatMs(d, n.saat), baslik: n.baslik,
          metin: `⏰ ${n.saat}${n.aciklama ? ' · ' + n.aciklama : ''}`, ids: [`not|${n.id}|${d}`], eylemler: ['yapildi'] });
      }
      if (v.ayar.ozet && M.haftaGunu(d) === 6 && !durdu && v.planlar.some((p) => p.aktif)) {
        out.push({ id: sayiId('ozet' + d), tur: 'ozet', zaman: M.saatMs(d, '20:00'), baslik: 'Haftanın özeti hazır 📊',
          metin: 'Bu hafta neler yaptığına bir bak. Kalan işler varsa gelecek haftaya taşıyabilirsin.', ids: [], eylemler: [] });
      }
    }
    // Uygulama uzun süre açılmazsa hatırlatmalar biter; son gün bir uyarı kalsın.
    const son = M.gunEkle(bugun, gunSayisi - 1);
    out.push({ id: sayiId('yenile' + son), tur: 'yenile', zaman: M.saatMs(son, '11:00'), baslik: 'iPlan seni özledi 🌱',
      metin: 'Hatırlatmaların devam etmesi için uygulamayı bir kez aç.', ids: [], eylemler: [] });
    return out.filter((a) => a.zaman > simdi).sort((a, b) => a.zaman - b.zaman);
  };

  // ---------- bildirimden gelen işlemler (uygulama kapalıyken basılanlar) ----------
  M.olaylariUygula = (v, olaylar) => {
    for (const ol of olaylar || []) {
      const gun = M.tarihStr(new Date(ol.zaman));
      for (const id of ol.ids || []) {
        if (id.startsWith('not|')) {
          if (ol.tur === 'yapildi') { const [, nId, d] = id.split('|'); const k = `${nId}|${d}`; if (!v.notBitti[k]) v.notBitti[k] = true; }
          continue;
        }
        const o = M.ornek(v, id);
        if (o.durum !== 'bekliyor') continue;
        if (ol.tur === 'yapildi') M.isaretle(v, id, 'yapildi', gun);
        else if (ol.tur === 'yarina') { const y = M.yarin(gun); const k = M.tasimaKontrol(v, y, id); M.tasi(v, id, k.dolu && k.oneri ? k.oneri : y); }
      }
    }
    return v;
  };

  // ---------- plan oluşturma yardımcıları ----------
  /** Ek saatler ve "yapmazsam tekrar hatırlat" (boşsa hiç yazılmaz). */
  function ekHatirlat(g) {
    const ek = {};
    const ekS = [...new Set((g.ekSaatler || []).filter((x) => /^\d\d:\d\d$/.test(x) && x !== g.saat))].sort();
    if (g.saat && ekS.length) ek.ekSaatler = ekS;
    if (g.saat && +g.tekrarDk > 0) ek.tekrarDk = +g.tekrarDk;
    return ek;
  }
  /** Randevunun "önceden haber" süreleri (dakika): 5 dk – 7 gün, en çok 3, büyükten küçüğe. */
  M.oncedenTemiz = (a) => [...new Set((Array.isArray(a) ? a : []).map((x) => Math.round(+x)).filter((x) => x >= 5 && x <= 10080))].sort((x, y) => y - x).slice(0, 3);
  M.oncedenYazi = (m) => (m % 1440 === 0 ? `${m / 1440} gün` : m % 60 === 0 ? `${m / 60} saat` : m > 60 ? `${Math.floor(m / 60)} saat ${m % 60} dk` : `${m} dk`);
  /** Bir plan işinin bütün hatırlatma saatleri, sıralı. */
  M.gorevSaatleri = (g) => (g && g.saat ? [...new Set([g.saat, ...(g.ekSaatler || [])])].sort() : []);
  M.planEkle = (v, p, bugun) => {
    const yeni = { id: p.id || M.kimlik('p'), ad: p.ad, simge: p.simge || '⭐', renk: p.renk || '#7c5cff',
      baslangic: p.baslangic || bugun, aktif: true, bitis: p.bitis || null,
      gorevler: (p.gorevler || []).map((g) => ({ id: g.id || M.kimlik('g'), ad: g.ad, dk: +g.dk || 0, gunler: [...g.gunler].sort(), saat: g.saat || null, ...ekHatirlat(g),
        aciklama: g.aciklama || '', kisalmaz: !!g.kisalmaz, aylikSinir: g.aylikSinir ? +g.aylikSinir : undefined })) };
    v.planlar.push(yeni);
    return yeni;
  };

  /** Plan değişince geçmişi bozmamak için: bugünden önceki şablon işleri saklanır, sonra yeni şablon geçerli olur. */
  M.planGuncelle = (v, id, yeni, bugun) => {
    const p = M.plan(v, id);
    if (!p) return null;
    for (let d = M.gunEkle(bugun, -14); d < bugun; d = M.gunEkle(d, 1)) {
      if (d < p.baslangic) continue;
      for (const o of M.gunIsleri(v, d)) if (!v.ornekler[o.id]) { const k = sakla(v, o); k.ad = M.isAdi(v, o); }
    }
    const eski = Object.fromEntries(p.gorevler.map((g) => [g.id, g]));
    const yeniPlanMi = bugun <= p.baslangic;
    Object.assign(p, { ad: yeni.ad, simge: yeni.simge, renk: yeni.renk, bitis: yeni.bitis === undefined ? (p.bitis || null) : (yeni.bitis || null),
      gorevler: yeni.gorevler.map((g) => {
        const k = { id: g.id || M.kimlik('g'), ad: g.ad, dk: +g.dk || 0, gunler: [...g.gunler].sort(), saat: g.saat || null, ...ekHatirlat(g),
          aciklama: g.aciklama || '', kisalmaz: !!g.kisalmaz, aylikSinir: g.aylikSinir ? +g.aylikSinir : undefined };
        const o = eski[k.id];
        if (yeniPlanMi) return k;
        if (!o) k.baslangic = bugun;
        else {
          if (o.baslangic) k.baslangic = o.baslangic;
          if (o.gunler.join() !== k.gunler.join()) k.degisim = { tarih: bugun, eski: o.degisim && o.degisim.tarih === bugun ? o.degisim.eski : [...o.gunler] }; // aynı gün iki değişiklik: en eski düzen korunur
          else if (o.degisim) k.degisim = o.degisim;
        }
        return k;
      }) });
    M.sahipsizTemizle(v, bugun);
    return p;
  };

  if (typeof module !== 'undefined' && module.exports) module.exports = M;
  else kok.M = M;
})(typeof window !== 'undefined' ? window : globalThis);
