/* iPlan ekranları: Kurulum, Ana sayfa, Bugün, Takvim, Planım, Haftam, Ayarlar, Verki. */
(() => {
  'use strict';
  const K = window.Kopru;
  const SITE = 'https://matmehmed47-cmyk.github.io/iplan/';
  const INDIR = 'https://github.com/matmehmed47-cmyk/iplan/releases/download/android/';

  let v = null;                // bütün veri
  let ekran = 'ana';
  let yenidenYukle = false;   // yeni tasarım indi: uygun anda sayfayı yenile
  let haftaKay = 0, ayKay = 0, secGun = null;
  let kurulumAdim = 0;
  let yapi = { oe: false };
  let yeniSurum = null;
  let sonBiten = null;

  const bugun = () => M.tarihStr(new Date());

  // ---------- küçük yardımcılar ----------
  function h(etiket, ozellik, ...cocuklar) {
    const e = document.createElement(etiket);
    for (const [k, d] of Object.entries(ozellik || {})) {
      if (d == null || d === false) continue;
      if (k === 'class') e.className = d;
      else if (k === 'style' && typeof d === 'object') Object.assign(e.style, d);
      else if (k.startsWith('--')) e.style.setProperty(k, d);
      else if (k.startsWith('on')) e.addEventListener(k.slice(2), d);
      else if (k === 'html') e.innerHTML = d;
      else e.setAttribute(k, d === true ? '' : d);
    }
    for (const c of cocuklar.flat(9)) if (c != null && c !== false) e.append(c.nodeType ? c : String(c));
    return e;
  }
  const I = {
    bugun: '<path d="M12 3v2M12 19v2M5 12H3M21 12h-2M6.3 6.3 4.9 4.9M19.1 19.1l-1.4-1.4M6.3 17.7l-1.4 1.4M19.1 4.9l-1.4 1.4"/><circle cx="12" cy="12" r="4"/>',
    hafta: '<rect x="3" y="4" width="18" height="16" rx="3"/><path d="M3 9h18M8 13h3M8 16h6"/>',
    takvim: '<rect x="3" y="5" width="18" height="16" rx="3"/><path d="M3 10h18M8 3v4M16 3v4"/><circle cx="8" cy="15" r="1"/><circle cx="12" cy="15" r="1"/><circle cx="16" cy="15" r="1"/>',
    plan: '<path d="M9 6h11M9 12h11M9 18h11"/><path d="m3.5 6 1.2 1.2L7 5M3.5 12l1.2 1.2L7 11M3.5 18l1.2 1.2L7 17"/>',
    ayar: '<circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 0 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 0 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 0 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 0 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z"/>',
    tik: '<path d="m5 12.5 4.5 4.5L19 7.5"/>',
    daha: '<circle cx="5" cy="12" r="1.6"/><circle cx="12" cy="12" r="1.6"/><circle cx="19" cy="12" r="1.6"/>',
    ev: '<path d="M3.5 11 12 4l8.5 7"/><path d="M5.5 9.5V20h13V9.5"/><path d="M10 20v-5.5h4V20"/>',
    sol: '<path d="m15 5-7 7 7 7"/>', sag: '<path d="m9 5 7 7-7 7"/>', arti: '<path d="M12 5v14M5 12h14"/>', sil: '<path d="M4 7h16M10 11v6M14 11v6M6 7l1 13h10l1-13M9 7V4h6v3"/>',
  };
  const ikon = (ad, boyut = 24, ek = {}) => {
    const s = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
    s.setAttribute('viewBox', '0 0 24 24'); s.setAttribute('width', boyut); s.setAttribute('height', boyut);
    s.setAttribute('fill', ad === 'daha' ? 'currentColor' : 'none'); s.setAttribute('stroke', ek.stroke || 'currentColor');
    s.setAttribute('stroke-width', ek.kalin || 2); s.setAttribute('stroke-linecap', 'round'); s.setAttribute('stroke-linejoin', 'round');
    s.innerHTML = I[ad]; return s;
  };

  // ---------- kaydetme ve geri alma ----------
  let kayitKilit = false; // veri okunamadıysa, kullanıcı karar verene kadar hiçbir şey yazılmaz
  // Değişmeyen veri ve bildirim listesi tekrar yazılmaz (açılışı yavaşlatıyordu)
  let sonYazilan = null;
  function kaydet() {
    if (kayitKilit) return;
    const ham = JSON.stringify(v);
    if (ham !== sonYazilan) { K.veriYaz(ham); sonYazilan = ham; }
    try {
      const a = JSON.stringify(M.alarmlar(v, Date.now()));
      let eski = null; try { eski = localStorage.getItem('iplan-son-alarm'); } catch (e) { /* yok */ }
      if (a !== eski) { K.alarmlariKur(a); try { localStorage.setItem('iplan-son-alarm', a); } catch (e) { /* yok */ } }
    } catch (e) { console.error(e); }
  }
  /** Önce ekran görünsün, kaydetme bir sonraki karede. */
  const sonraKaydet = () => requestAnimationFrame(() => setTimeout(kaydet, 0));
  let yudumZaman = null;
  function yudum(mesaj, geriAl) {
    const y = document.getElementById('yudum');
    y.querySelector('span').textContent = mesaj;
    const b = y.querySelector('button');
    b.classList.toggle('gizli', !geriAl);
    b.onclick = () => { y.classList.remove('acik'); if (geriAl) { tabakaKapat(true); geriAl(); } };
    y.classList.add('acik');
    clearTimeout(yudumZaman);
    yudumZaman = setTimeout(() => y.classList.remove('acik'), geriAl ? 5000 : 2600);
  }
  /** Her değişiklik buradan geçer: kaydedilir, ekran yenilenir, 5 saniye geri alınabilir. */
  function degistir(fn, mesaj, geriAlinir = true) {
    const once = JSON.stringify(v);
    fn();
    kaydet(); ciz();
    if (mesaj) yudum(mesaj, geriAlinir ? () => { v = JSON.parse(once); kaydet(); ciz(); yudum('Geri alındı'); } : null);
  }

  /** Değişiklik zaten yapıldıysa: kaydet, çiz, eski hâle (once) dönebilen geri al göster. */
  function degistirSonra(once, mesaj) {
    kaydet(); ciz();
    yudum(mesaj, () => { v = JSON.parse(once); kaydet(); ciz(); yudum('Geri alındı'); });
  }

  /**
   * Elle yazılan saat: [SS] : [DD]. Rakam klavyesi açılır, saat yazılınca dakikaya geçer.
   * .value "SS:DD" verir (eksikse tamamlar); değişince degisti(deger) çağrılır.
   */
  function saatKutusu(deger, degisti, ek = {}) {
    const [s0, d0] = String(deger || '09:00').split(':');
    const kutu = (val, ad) => h('input', { class: 'sk-kutu', type: 'text', inputmode: 'numeric', pattern: '[0-9]*', maxlength: 2, value: val, 'aria-label': ad, autocomplete: 'off' });
    const sa = kutu(s0, 'Saat'), dk = kutu(d0, 'Dakika');
    const kap = h('div', { class: `saat-kutu${ek.kucuk ? ' kucuk' : ''}` }, sa, h('span', { class: 'sk-iki' }, ':'), dk);
    const sayi = (el, ust) => { const n = parseInt(el.value.replace(/\D/g, ''), 10); return Number.isFinite(n) ? Math.min(Math.max(n, 0), ust) : null; };
    const iki = (n) => String(n).padStart(2, '0');
    const deger_ = () => { const a = sayi(sa, 23), b = sayi(dk, 59); return `${iki(a == null ? 9 : a)}:${iki(b == null ? 0 : b)}`; };
    Object.defineProperty(kap, 'value', { get: deger_ });
    const duzenle = () => { const [a, b] = deger_().split(':'); sa.value = a; dk.value = b; kap.classList.remove('hata'); if (degisti) degisti(deger_()); };
    for (const el of [sa, dk]) {
      el.addEventListener('focus', () => setTimeout(() => el.select(), 0));
      el.addEventListener('input', () => { el.value = el.value.replace(/\D/g, '').slice(0, 2); if (ek.canli && degisti) degisti(deger_()); });
    }
    sa.addEventListener('input', () => { if (sa.value.length === 2 || parseInt(sa.value, 10) > 2) { if (sayi(sa, 99) > 23) kap.classList.add('hata'); else dk.focus(); } });
    sa.addEventListener('blur', () => { if (sa.value) { if (parseInt(sa.value, 10) > 23) yudum('Saat 0 ile 23 arası olmalı, 23 yaptım'); sa.value = iki(sayi(sa, 23)); } });
    dk.addEventListener('blur', () => { if (dk.value) dk.value = iki(sayi(dk, 59)); setTimeout(() => { if (!kap.contains(document.activeElement)) duzenle(); }, 0); });
    dk.addEventListener('keydown', (e) => { if (e.key === 'Backspace' && !dk.value) sa.focus(); if (e.key === 'Enter') dk.blur(); });
    return kap;
  }

  // ---------- alt tabaka (sheet) ----------
  let acikTabaka = null;
  function tabaka(icerik) {
    tabakaKapat(true);
    document.getElementById('yudum').classList.remove('acik'); // eski bildirim yeni pencerenin seçeneklerini örtmesin
    const perde = h('div', { class: 'perde', onclick: () => tabakaKapat() });
    const t = h('div', { class: 'tabaka', role: 'dialog' }, h('div', { class: 'ic' }, h('div', { class: 'tutamak' }), icerik));
    document.body.append(perde, t);
    requestAnimationFrame(() => { perde.classList.add('acik'); t.classList.add('acik'); });
    acikTabaka = { perde, t };
    return t;
  }
  function tabakaKapat(hemen) {
    if (!acikTabaka) return;
    const { perde, t } = acikTabaka; acikTabaka = null;
    if (yenidenYukle && !hemen) { setTimeout(() => location.reload(), 300); }
    if (hemen) { perde.remove(); t.remove(); return; }
    perde.classList.remove('acik'); t.classList.remove('acik');
    setTimeout(() => { perde.remove(); t.remove(); }, 260);
  }
  const secenek = (simge, yazi, alt, fn, ek = {}) => h('button', { class: 'secenek', type: 'button', onclick: fn, ...ek },
    h('span', { class: 'ikon' }, simge), h('span', {}, yazi, alt ? h('span', { class: 'alt' }, alt) : null));

  // ---------- ortak parçalar ----------
  const planRenk = (o) => (M.plan(v, o.planId) || {}).renk || '#7c5cff';
  const planSimge = (o) => (M.plan(v, o.planId) || {}).simge || '⭐';
  const gunAdi = (d) => {
    const fark = M.gunFarki(bugun(), d);
    if (fark === 0) return 'Bugün'; if (fark === 1) return 'Yarın'; if (fark === -1) return 'Dün';
    return M.guzelTarih(d);
  };
  const kisaTarih = (d) => { const t = M.tarihOku(d); return `${t.getDate()} ${M.AYLAR[t.getMonth()]}`; };

  function halka(oran, boyut = 84) {
    const r = boyut / 2 - 7, c = 2 * Math.PI * r;
    const s = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
    s.setAttribute('width', boyut); s.setAttribute('height', boyut); s.setAttribute('viewBox', `0 0 ${boyut} ${boyut}`);
    s.innerHTML = `<circle cx="${boyut / 2}" cy="${boyut / 2}" r="${r}" fill="none" stroke="rgba(255,255,255,.22)" stroke-width="8"/>
      <circle cx="${boyut / 2}" cy="${boyut / 2}" r="${r}" fill="none" stroke="#fff" stroke-width="8" stroke-linecap="round"
      stroke-dasharray="${c}" stroke-dashoffset="${c * (1 - oran)}" transform="rotate(-90 ${boyut / 2} ${boyut / 2})" style="transition:stroke-dashoffset .5s ease"/>`;
    return s;
  }

  const KUTLAMA = ['Harika, bir iş daha bitti! 🎉', 'Süpersin! ✅', 'Bugün de yaptın 💪', 'Damla damla göl olur 💧', 'Seri büyüyor 🔥'];
  const kutlama = () => KUTLAMA[Math.floor(Math.random() * KUTLAMA.length)];

  function isMenu(o, gun) {
    const g = M.gorev(v, o.planId, o.gorevId) || {};
    const bitti = M.bittiMi(o);
    const bas = h('div', {},
      h('h2', {}, M.isAdi(v, o)),
      h('p', { class: 'aciklama' }, `${planSimge(o)} ${(M.plan(v, o.planId) || {}).ad || ''}${g.dk ? ' · ' + g.dk + ' dakika' : ''}${o.tarih ? ' · ' + gunAdi(o.tarih) : ' · bekleyen iş'}`),
      g.aciklama ? h('div', { class: 'rehber' }, g.aciklama) : null);
    const liste = h('div', { style: { marginTop: '10px' } });
    if (!bitti) {
      liste.append(secenek('✅', 'Yaptım', null, () => { tabakaKapat(); sonBiten = o.id; degistir(() => M.isaretle(v, o.id, 'yapildi', bugun()), kutlama()); }));
      if (!g.kisalmaz) liste.append(secenek('🌤️', 'Kısa yaptım (5 dk)', 'Yorgun günler için. Gün sayılır, serin bozulmaz.', () => { tabakaKapat(); degistir(() => M.isaretle(v, o.id, 'kisa', bugun()), 'Az da olsa yaptın, bu çok değerli 🌱'); }));
      liste.append(secenek('➡️', 'Yarına aktar', gunAdi(M.yarin(o.tarih && o.tarih > bugun() ? o.tarih : bugun())), () => { tabakaKapat(); tasiIste(o, M.yarin(o.tarih && o.tarih > bugun() ? o.tarih : bugun())); }));
      liste.append(secenek('📅', 'Gün seç', 'Önümüzdeki iki hafta', () => gunSec(o)));
      if (o.tarih == null) liste.append(secenek('🕊️', 'Bırak', 'Bu işi listeden çıkar', () => { tabakaKapat(); degistir(() => M.birak(v, o.id), 'İş bırakıldı'); }));
    } else {
      liste.append(secenek('↩️', 'İşareti kaldır', 'Yanlışlıkla işaretlediysen', () => { tabakaKapat(); degistir(() => M.isaretle(v, o.id, 'bekliyor', bugun()), 'İşaret kaldırıldı'); }));
    }
    tabaka([bas, liste]);
  }

  function tasiIste(o, hedef) {
    const k = M.tasimaKontrol(v, hedef, o.id);
    if (!k.dolu) { degistir(() => M.tasi(v, o.id, hedef), `${gunAdi(hedef)} gününe aktarıldı`); return; }
    tabaka([
      h('h2', {}, `${gunAdi(hedef)} biraz dolu`),
      h('p', { class: 'aciklama' }, `O gün zaten ${k.yuk} işin var. Bir güne çok iş yığılınca gözüne dağ gibi görünür.${k.oneri ? ` ${gunAdi(k.oneri)} daha boş.` : ''}`),
      k.oneri ? h('button', { class: 'dugme tam', type: 'button', onclick: () => { tabakaKapat(); degistir(() => M.tasi(v, o.id, k.oneri), `${gunAdi(k.oneri)} gününe aktarıldı`); } }, `${gunAdi(k.oneri)} gününe koy`) : null,
      h('button', { class: 'dugme sade tam', type: 'button', style: { marginTop: '10px' }, onclick: () => { tabakaKapat(); degistir(() => M.tasi(v, o.id, hedef), `${gunAdi(hedef)} gününe aktarıldı`); } }, 'Yine de oraya koy'),
    ]);
  }

  function gunSec(o) {
    const liste = h('div', { class: 'gun-liste' });
    for (let i = 0; i < 14; i++) {
      const d = M.gunEkle(bugun(), i);
      if (d === o.tarih) continue;
      const yuk = M.gunIsleri(v, d).filter((x) => x.id !== o.id).length;
      const nokta = h('span', { class: 'yuk' }, ...Array.from({ length: Math.max(2, yuk) }, (_, j) => h('i', { class: j < yuk ? 'dolu' : '' })));
      liste.append(secenek(M.KISA[M.haftaGunu(d)], gunAdi(d), M.araMi(v, d) ? 'Ara verdiğin gün' : (yuk ? `${yuk} iş var` : 'Boş'), () => { tabakaKapat(); tasiIste(o, d); }));
      liste.lastChild.append(nokta);
    }
    tabaka([h('h2', {}, 'Hangi güne?'), h('p', { class: 'aciklama' }, 'Sarı noktalar o günün dolu yerleri.'), liste]);
  }

  // ---------- bildirim durumu ----------
  function bildirimSorunu() {
    if (!K.telefon) return false;
    const d = K.durum();
    return !(d.izin && d.tamAlarm && d.pil !== false);
  }
  function bildirimSorunMetni() {
    const d = K.durum();
    if (d.kanalKapali) return 'Hatırlatmalar kanalı kapalı, bildirim gelmez.';
    if (!d.izin) return 'Bildirimler kapalı, hatırlatma alamazsın.';
    if (!d.tamAlarm) return 'Tam saatli alarm izni kapalı, hatırlatmalar gecikebilir.';
    return 'Pil tasarrufu iPlan\'ı uyutabilir, hatırlatmalar gelmeyebilir.';
  }
  let kacanSayi = 0; // açılışta: zamanı geçtiği hâlde gelmeyen hatırlatma sayısı

  const MARKA_REHBER = {
    tecno: { ad: 'Tecno', adimlar: ['Aşağıdaki "Otomatik başlatma" düğmesine bas.', 'Listede iPlan\'ı bul ve anahtarını aç.', 'Telefon Yöneticisi (Phone Master) açılırsa: Uygulama başlatma yönetimi → iPlan → "Otomatik başlat", "İkincil başlatma" ve "Arka planda çalış" açık olsun.', 'Son olarak son uygulamalar ekranında iPlan\'ı aşağı çekip kilitle (🔒).', 'Phone Master\'daki "Hızlandır / Temizle" iPlan\'ı kapatır: Ayarlarından iPlan\'ı beyaz listeye (hariç tutulanlara) ekle.'] },
    infinix: null, itel: null,
    xiaomi: { ad: 'Xiaomi', adimlar: ['"Otomatik başlatma" düğmesine bas, iPlan\'ı aç.', 'Ayarlar → Uygulamalar → iPlan → Pil tasarrufu → "Kısıtlama yok" seç.', 'Son uygulamalarda iPlan\'ı aşağı çekip kilitle (🔒).'] },
    samsung: { ad: 'Samsung', adimlar: ['Ayarlar → Pil → Arka plan kullanım sınırları.', '"Hiç uyumayan uygulamalar" listesine iPlan\'ı ekle.', 'iPlan "Uyuyan uygulamalar" listesindeyse oradan çıkar.'] },
    oppo: { ad: 'Oppo / Realme', adimlar: ['Ayarlar → Pil → Daha fazla ayar → Uygulama hızlı dondurma: iPlan kapalı olsun.', 'Ayarlar → Uygulamalar → iPlan → Pil kullanımı: "Arka planda çalışmasına izin ver" açık.'] },
    huawei: { ad: 'Huawei / Honor', adimlar: ['Ayarlar → Pil → Uygulama başlatma → iPlan.', 'Otomatik yönetimi kapat, üç seçeneği de aç.'] },
  };
  MARKA_REHBER.infinix = MARKA_REHBER.tecno; MARKA_REHBER.itel = MARKA_REHBER.tecno; MARKA_REHBER.realme = MARKA_REHBER.oppo; MARKA_REHBER.redmi = MARKA_REHBER.xiaomi; MARKA_REHBER.poco = MARKA_REHBER.xiaomi; MARKA_REHBER.honor = MARKA_REHBER.huawei;

  function izinPaneli(yenile) {
    const d = K.durum();
    if (d.web) return h('div', { class: 'rehber' }, '👀 Bu bir önizleme. Bildirimler, telefona yüklenen iPlan uygulamasında çalışır.');
    const satir = (simge, ad, alt, tamam, fn) => h('div', { class: 'satir' },
      h('span', { class: 'ikon' }, simge), h('span', { class: 'yazi' }, h('b', {}, ad), h('span', {}, alt)),
      tamam ? h('span', { class: 'durum iyi' }, '✓ Açık') : h('button', { class: 'dugme', type: 'button', style: { minHeight: '40px', padding: '0 14px', fontSize: '14.5px' }, onclick: () => { fn(); setTimeout(yenile, 1500); } }, 'Aç'));
    const marka = (d.marka || '').toLowerCase();
    const rehber = Object.entries(MARKA_REHBER).find(([k]) => marka.includes(k));
    return h('div', {},
      satir('🔔', 'Bildirim izni', 'Hatırlatmaların gelmesi için', d.izin, () => K.bildirimIste()),
      satir('⏰', 'Tam saatinde hatırlatma', 'Bildirim geç kalmasın', d.tamAlarm, () => K.tamAlarmAc()),
      satir('🔋', 'Pil kısıtlaması yok', 'Telefon iPlan\'ı uyutmasın', d.pil, () => K.pilAc()),
      rehber ? h('div', { class: 'rehber' },
        h('b', {}, `📱 ${rehber[1].ad} telefonlar için ek ayar`),
        h('p', { class: 'soluk kucuk', style: { marginTop: '4px' } }, 'Bu marka pil tasarrufu için arka plandaki uygulamaları kapatabiliyor. Bir kere yapman yeter:'),
        h('ol', {}, rehber[1].adimlar.map((a) => h('li', {}, a))),
        h('button', { class: 'dugme ikincil tam', type: 'button', style: { marginTop: '10px' }, onclick: () => { if (!K.otoBaslatAc()) K.uygulamaAyarAc(); } }, 'Otomatik başlatma ayarını aç')) : null,
      h('button', { class: 'dugme yesil tam', type: 'button', style: { marginTop: '14px' }, onclick: () => { K.deneme(); yudum('Bildirim gönderildi. Uygulamayı kapat, 1 dakika sonra bir tane daha gelecek.'); } }, '🔔 Deneme bildirimi gönder'));
  }

  // =====================================================================
  // KURULUM
  // =====================================================================
  function kurulumCiz(kok) {
    const toplam = 3;
    const adimlar = h('div', { class: 'adimlar' }, ...Array.from({ length: toplam }, (_, i) => h('i', { class: i <= kurulumAdim ? 'tamam' : '' })));
    const sayfa = h('div', { class: 'kurulum sayfa' });
    if (kurulumAdim === 0) {
      const ad = h('input', { class: 'girdi', placeholder: 'Adın', value: v.ad || '', autocomplete: 'given-name', maxlength: 30 });
      sayfa.append(
        h('img', { class: 'logo', src: 'simge/simge-192.png', alt: '' }),
        h('h1', {}, 'iPlan\'a hoş geldin'),
        h('p', { class: 'giris' }, 'Planlarını yaz, gününü unutma. Ben de sana zamanında hatırlatayım.'),
        h('div', { class: 'icerik' },
          h('div', { class: 'ozellik' }, h('span', { class: 'ikon' }, '📅'), h('div', {}, h('b', {}, 'Ekle'), h('span', {}, 'Alttaki ＋ ile ne yapacağını yaz, istediğin saatte bildirim gelsin.'))),
          h('div', { class: 'ozellik' }, h('span', { class: 'ikon' }, '✅'), h('div', {}, h('b', {}, 'Planım'), h('span', {}, 'Haftalık programın. Yaptıkça işaretle, kaçırdığını başka güne aktar.'))),
          h('div', { class: 'ozellik' }, h('span', { class: 'ikon' }, '🔥'), h('div', {}, h('b', {}, 'Seri'), h('span', {}, 'Her gün biraz. Hasta olduğunda ara ver, serin bozulmaz.'))),
          h('div', { class: 'alan', style: { marginTop: '22px' } }, h('label', {}, 'Sana nasıl hitap edeyim?'), ad)),
        adimlar,
        h('button', { class: 'dugme tam', type: 'button', onclick: () => { v.ad = ad.value.trim(); kurulumAdim = 1; kaydet(); ciz(); } }, 'Başlayalım'));
    } else if (kurulumAdim === 1) {
      const panel = h('div', {});
      const yenile = () => { panel.replaceChildren(izinPaneli(yenile)); };
      yenile();
      sayfa.append(
        h('h1', {}, 'Hatırlatmalar 🔔'),
        h('p', { class: 'giris' }, 'iPlan\'ın işe yaraması için bildirimlerin zamanında gelmesi lazım. Kırmızı olanların yanındaki "Aç" düğmesine bas.'),
        h('div', { class: 'icerik' }, h('div', { class: 'kart' }, panel)),
        adimlar,
        h('button', { class: 'dugme tam', type: 'button', onclick: () => { kurulumAdim = 2; ciz(); } }, 'Devam'));
      window.iplanIzinYenile = yenile;
    } else {
      const oe = M.plan(v, 'oe');
      const icerik = h('div', { class: 'icerik' });
      if (oe) {
        icerik.append(h('div', { class: 'kart' },
          h('div', { class: 'plan-kart', '--renk': oe.renk }, h('div', { class: 'bas' }, h('span', { class: 'simge' }, oe.simge), h('div', {}, h('h3', {}, oe.ad), h('div', { class: 'alt' }, 'Günde 15-25 dakika')))),
          h('div', { style: { marginTop: '12px' } }, oe.gorevler.map((g) => h('div', { class: 'onizleme-is' }, h('b', {}, g.ad), h('span', { class: 'gunler-k' }, g.gunler.map((x) => M.KISA[x]).join(' · '), h('br'), `${g.dk} dk`))))),
        h('p', { class: 'soluk kucuk' }, 'Pazar dinlenme günü. Günleri ve süreleri istediğin zaman "Planım" bölümünden değiştirebilirsin.'));
      } else {
        icerik.append(
          h('div', { class: 'ozellik' }, h('span', { class: 'ikon' }, '✍️'), h('div', {}, h('b', {}, 'Kendi planını kur'), h('span', {}, 'Spor, kitap, ders… "Planım" bölümünden bir plan yap; günlerini ve süresini sen seç.'))),
          h('div', { class: 'ozellik' }, h('span', { class: 'ikon' }, '📅'), h('div', {}, h('b', {}, 'Ya da sadece takvimi kullan'), h('span', {}, 'Randevularını ve yapacaklarını yaz, saatinde hatırlatayım.'))));
      }
      sayfa.append(
        h('h1', {}, oe ? 'Open English planın hazır 🇬🇧' : 'Her şey hazır ✨'),
        h('p', { class: 'giris' }, oe ? 'Konuştuğumuz program bu. Her gün 12:30\'da hatırlatır, akşam 21:00\'de "Yaptın mı?" diye sorar.' : 'Hatırlatmalar her gün 12:30\'da ve akşam 21:00\'de gelir. Saatleri Ayarlar\'dan değiştirebilirsin.'),
        icerik, adimlar,
        h('button', { class: 'dugme tam', type: 'button', onclick: () => { v.kurulum = true; ekran = oe ? 'ana' : 'plan'; kaydet(); ciz(); } }, oe ? 'Hadi başlayalım' : 'Uygulamaya geç'));
    }
    kok.append(sayfa);
  }

  // =====================================================================
  // ORTAK: başlık, gezinme, şeritler, günün listesi
  // =====================================================================
  function selam() {
    const s = new Date().getHours();
    const z = s < 5 ? 'İyi geceler' : s < 12 ? 'Günaydın' : s < 18 ? 'İyi günler' : 'İyi akşamlar';
    return v.ad ? `${z}, ${v.ad}` : z;
  }
  function git(e) { ekran = e; if (e === 'hafta') haftaKay = 0; if (e === 'takvim') { ayKay = 0; secGun = bugun(); } window.scrollTo(0, 0); ciz(); }

  /** Her ekranın başlığı: solda (gerekirse) geri oku, sağda ayarlar çarkı. */
  function ustBaslik(ustYazi, baslik, { geri = false, cark = true } = {}) {
    const sorun = bildirimSorunu() || !!yeniSurum;
    return h('header', { class: 'ust' },
      h('div', { class: 'ust-sol' },
        geri ? h('button', { class: 'geri', type: 'button', 'aria-label': 'Geri', onclick: () => git('ana') }, ikon('sol', 22, { kalin: 2.4 })) : null,
        h('div', {}, ustYazi ? h('div', { class: 'tarih' }, ustYazi) : null, h('h1', {}, baslik))),
      cark ? h('button', { class: 'cark', type: 'button', 'aria-label': 'Ayarlar', onclick: () => git('ayarlar') }, ikon('ayar', 22), sorun ? h('i', { class: 'nokta' }) : null) : null);
  }

  function seritler(sayfa) {
    if (bildirimSorunu()) sayfa.append(h('div', { class: 'serit sari' }, h('span', { class: 'ikon' }, '🔕'), h('span', { class: 'metin' }, bildirimSorunMetni()), h('button', { type: 'button', onclick: () => git('ayarlar') }, 'Düzelt')));
    else if (kacanSayi > 0) sayfa.append(h('div', { class: 'serit sari' }, h('span', { class: 'ikon' }, '⚠️'), h('span', { class: 'metin' }, `Son 2 günde ${kacanSayi} hatırlatma gelmedi. Telefon iPlan'ı kapatmış olabilir.`), h('button', { type: 'button', onclick: () => { kacanSayi = 0; git('ayarlar'); } }, 'Düzelt')));
    if (yeniSurum) sayfa.append(h('div', { class: 'serit mor' }, h('span', { class: 'ikon' }, '✨'), h('span', { class: 'metin' }, 'iPlan\'ın yeni sürümü hazır.'), h('button', { type: 'button', onclick: indir }, 'İndir')));
    if (v.aradanDondu) sayfa.append(h('div', { class: 'serit yesil' }, h('span', { class: 'ikon' }, '🌱'), h('span', { class: 'metin' }, `Tekrar hoş geldin! ${v.aradanDondu.neden === 'hasta' ? 'Geçmiş olsun. ' : ''}Programa kaldığın yerden devam.`), h('button', { type: 'button', onclick: () => { degistir(() => { v.aradanDondu = null; }); } }, 'Tamam')));
    if (v.ara) sayfa.append(araSeridi());
  }

  const TEKRAR_AD = { gun: 'her gün', hafta: 'her hafta', ay: 'her ay' };

  /** Bir günün bütün işleri tek listede: plandan gelenler + kendi eklediklerin. Saatliler saat sırasıyla, bitenler en altta. */
  function gunListesi(d) {
    const durdu = M.araMi(v, d);
    const isler = durdu ? [] : M.gunIsleri(v, d).filter((o) => o.durum !== 'birakildi' && o.durum !== 'ara')
      .map((o) => ({ tur: 'is', o, d, durum: o.durum, anahtar: o.id, bitti: M.bittiMi(o), acik: o.durum === 'bekliyor', saat: (M.gorev(v, o.planId, o.gorevId) || {}).saat || null }));
    const notlar = (durdu && v.ara && v.ara.notSus) ? [] : M.gunNotlari(v, d).map((n) => {
      const dr = M.notDurum(v, n, d);
      return { tur: 'not', n, d, durum: dr, anahtar: `${n.id}|${d}`, bitti: dr === 'yapildi', acik: dr === 'bekliyor', saat: n.saat };
    });
    const saatli = [...notlar, ...isler].filter((x) => x.saat).sort((a, b) => a.saat.localeCompare(b.saat));
    // Geçmiş günde yapılmayıp Bekleyenler'e düşen işler o günde soluk "Kaçırıldı" olarak görünür
    const kacan = d < bugun() && !durdu ? M.kalanlar(v).filter((o) => o.asil === d)
      .map((o) => ({ tur: 'is', o, d, durum: 'kacirildi', anahtar: 'k' + o.id, bitti: false, acik: false, saat: null })) : [];
    return [...[...saatli, ...isler.filter((x) => !x.saat), ...notlar.filter((x) => !x.saat)].sort((a, b) => b.acik - a.acik), ...kacan];
  }
  /**
   * Bir iş kartı. Bugün ya da geçmiş günde karar verilmemişse altında 3 düğme:
   * ✓ Yaptım · → Aktar · ✕ Yapmadım. Karar verilince kart küçülür, sonucu ve "Geri al" görünür.
   */
  function satir(x) {
    const o = x.o, n = x.n;
    const g = x.tur === 'is' ? (M.gorev(v, o.planId, o.gorevId) || {}) : {};
    const ad = x.tur === 'is' ? M.isAdi(v, o) : n.baslik;
    const bilgi = x.tur === 'is'
      ? [`${planSimge(o)} ${(M.plan(v, o.planId) || {}).ad || ''}`, g.dk ? ` · ${g.dk} dk` : '', o.tarih && o.asil !== o.tarih ? h('span', { class: 'etiket mor' }, `${kisaTarih(o.asil)}'den`) : null]
      : [n.saat ? '🔔 hatırlatma var' : 'gün içinde', n.tekrar !== 'yok' ? h('span', { class: 'etiket' }, TEKRAR_AD[n.tekrar]) : null];
    const menu = () => (x.tur === 'is' ? isMenu(o, x.d) : notMenu(n, x.d));
    const kart = h('div', { class: `is2 d-${x.durum}${sonBiten === x.anahtar ? ' yeni-bitti' : ''}`, '--renk': x.tur === 'is' ? planRenk(o) : '#e39a0c' },
      h('div', { class: 'is2-ust', onclick: menu },
        h('div', { class: 'govde' }, h('div', { class: 'ad' }, ad), h('div', { class: 'bilgi' }, ...bilgi)),
        x.saat ? h('span', { class: 'saat-sag' }, x.saat) : null,
        h('span', { class: 'daha' }, ikon('daha', 20))));
    const gecmisIs = x.tur === 'is' && x.d < bugun();
    if (x.durum === 'kacirildi' || (x.durum === 'bekliyor' && gecmisIs)) {
      kart.classList.add('d-kacirildi');
      kart.append(h('div', { class: 'sonuc' }, h('span', {}, x.durum === 'kacirildi' ? '⏭ Kaçırıldı → Bekleyenlerde' : '⏭ Kaçırıldı')));
    } else if (x.durum === 'bekliyor' && x.d <= bugun()) {
      kart.append(h('div', { class: 'uclu' },
        h('button', { type: 'button', class: 'u-yap', onclick: () => karar(x, 'yapildi') }, '✓ Yaptım'),
        h('button', { type: 'button', class: 'u-aktar', onclick: () => aktarSec(x) }, '→ Aktar'),
        h('button', { type: 'button', class: 'u-yok', onclick: () => karar(x, 'yapilmadi') }, '✕ Yapmadım')));
    } else if (x.durum !== 'bekliyor') {
      kart.append(h('div', { class: 'sonuc' },
        h('span', {}, { yapildi: '✓ Yapıldı', kisa: '🌤️ Kısa yapıldı', yapilmadi: '✕ Yapılmadı' }[x.durum] || ''),
        h('button', { type: 'button', class: 'geri-al', onclick: () => karar(x, 'bekliyor') }, 'Geri al')));
    }
    return kart;
  }

  /** Yaptım / Yapmadım / Geri al: hem plan işleri hem kendi eklediklerin için. */
  function karar(x, durum) {
    if (durum === 'yapildi') sonBiten = x.anahtar;
    const mesaj = durum === 'yapildi' ? kutlama() : durum === 'yapilmadi' ? 'Tamam, "yapılmadı" diye not ettim' : 'Geri alındı';
    degistir(() => {
      if (x.tur === 'is') M.isaretle(v, x.o.id, durum, bugun());
      else {
        const k = `${x.n.id}|${x.d}`;
        if (durum === 'bekliyor') delete v.notBitti[k]; else v.notBitti[k] = durum === 'yapildi' ? true : 'atla';
      }
    }, mesaj, durum !== 'bekliyor');
    setTimeout(() => { sonBiten = null; }, 600);
  }

  function aktarSec(x) {
    const ad = x.tur === 'is' ? M.isAdi(v, x.o) : x.n.baslik;
    const yarin = x.tur === 'is' ? M.yarin(bugun()) : M.gunEkle(bugun(), 1);
    const aktar = (hedef) => (x.tur === 'is' ? tasiIste(x.o, hedef) : degistir(() => notTasi(x.n, x.d, hedef), `${gunAdi(hedef)} gününe aktarıldı`));
    tabaka([h('h2', {}, 'Ne zamana aktarayım?'), h('p', { class: 'aciklama' }, ad),
      secenek('➡️', gunAdi(yarin), `${kisaTarih(yarin)} ${M.GUNLER[M.haftaGunu(yarin)]}`, () => { tabakaKapat(); aktar(yarin); }),
      secenek('📅', 'Gün seç', 'Önümüzdeki günlerden birini seç', () => (x.tur === 'is' ? gunSec(x.o) : notGunSec(x.n, x.d)))]);
  }

  /** Ana sayfadaki "Sıradaki iş": saati gelmemiş ilk saatli iş, yoksa ilk yapılmamış iş. */
  function siradaki(liste) {
    const acik = liste.filter((x) => x.acik);
    const simdi = M.saatStr(Date.now());
    // Önce saati geçmiş ama yapılmamış iş, sonra saati gelecek olan, sonra saatsiz
    return acik.find((x) => x.saat && x.saat < simdi) || acik.find((x) => x.saat && x.saat >= simdi) || acik.find((x) => !x.saat) || null;
  }


  // =====================================================================
  // ANA SAYFA
  // =====================================================================
  let yaklasanAcik = false;
  function anaCiz(kok) {
    const d = bugun();
    const sayfa = h('div', { class: 'sayfa' });
    sayfa.append(ustBaslik(M.guzelTarih(d), selam()));
    seritler(sayfa);

    const liste = gunListesi(d);
    const biten = liste.filter((x) => x.bitti).length;
    const durdu = M.araMi(v, d);
    const sira = siradaki(liste);
    const kal = durdu ? [] : M.kalanlar(v);
    const kutu = h('div', { class: 'siradaki' });
    if (durdu && !sira) {
      kutu.append(h('div', { class: 'bos-mini' }, h('span', {}, v.ara.neden === 'hasta' ? '🤒' : '🏖️'), h('div', {}, h('b', {}, v.ara.neden === 'hasta' ? 'Bugün dinlen, iyileşmene bak' : 'Ara verdin, keyfini çıkar'), h('small', {}, 'Plan hatırlatmaları duruyor, serin bozulmaz.'))));
    } else if (sira) {
      const ad = sira.tur === 'is' ? M.isAdi(v, sira.o) : sira.n.baslik;
      const gecti = sira.saat && sira.saat < M.saatStr(Date.now());
      const alt = (sira.tur === 'is' ? `${planSimge(sira.o)} ${(M.plan(v, sira.o.planId) || {}).ad || ''}${sira.saat ? ' · ⏰ ' + sira.saat : ''}` : (sira.saat ? `🔔 ${sira.saat}` : 'gün içinde')) + (gecti ? ' · saati geçti' : '');
      kutu.append(h('div', { class: 'bolum-ad' }, 'SIRADAKİ İŞ'),
        h('div', { class: 'sira-is' },
          h('div', { class: 'govde', onclick: () => (sira.tur === 'is' ? isMenu(sira.o, d) : notMenu(sira.n, d)) }, h('b', {}, ad), h('small', {}, alt)),
          h('button', { class: 'yaptim', type: 'button', onclick: () => karar(sira, 'yapildi') }, ikon('tik', 18, { kalin: 3 }), 'Yaptım')));
    } else if (kal.length) {
      kutu.append(h('div', { class: 'bos-mini', onclick: () => git('bugun'), style: { cursor: 'pointer' } }, h('span', {}, '📌'), h('div', {}, h('b', {}, `Önceki günlerden ${kal.length} iş kaldı`), h('small', {}, 'Bugün ekranında bekliyor. Dokun, bak →'))));
    } else if (liste.length) {
      kutu.append(h('div', { class: 'bos-mini' }, h('span', {}, '🎉'), h('div', {}, h('b', {}, 'Bugünkü her şey tamam!'), h('small', {}, 'Gurur duy. Yarın görüşürüz.'))));
    } else {
      kutu.append(h('div', { class: 'bos-mini' }, h('span', {}, '🌙'), h('div', {}, h('b', {}, 'Bugün boş'), h('small', {}, 'Bir şey eklemek için alttaki ＋ düğmesine bas.'))));
    }
    sayfa.append(kutu);
    // Yaklaşanlar: ileri tarihli hatırlatmalar (randevu, not…), en yakın 4'ü; fazlası "Hepsini gör" ile
    const yak = M.yaklasanlar(v, d);
    if (yak.length) {
      const gorunen = yaklasanAcik ? yak : yak.slice(0, 4);
      const ykAlt = (n, g) => { const f = M.gunFarki(bugun(), g); return `${f === 1 ? 'Yarın' : f < 7 ? M.GUNLER[M.haftaGunu(g)] : f + ' gün sonra'}${n.saat ? ' · ⏰ ' + n.saat : ''}${n.tekrar !== 'yok' ? ' · 🔁' : ''}`; };
      sayfa.append(h('div', { class: 'yaklasan' },
        h('div', { class: 'yk-ust' }, h('span', { class: 'yk-simge' }, '🔔'), h('b', {}, 'Yaklaşanlar'), h('span', { class: 'karo-rozet' }, String(yak.length))),
        ...gorunen.map(({ n, d: g }) => { const t = M.tarihOku(g);
          return h('button', { type: 'button', class: 'yk-satir', onclick: () => notMenu(n, g) },
            h('span', { class: 'yk-yaprak' }, h('b', {}, String(t.getDate())), h('small', {}, M.AYLAR[t.getMonth()].slice(0, 3))),
            h('span', { class: 'yk-govde' }, h('b', {}, n.baslik), h('small', {}, ykAlt(n, g))),
            h('span', { class: 'yk-ok' }, '›')); }),
        yak.length > 4 ? h('button', { type: 'button', class: 'yk-hepsi', onclick: () => { yaklasanAcik = !yaklasanAcik; ciz(); } },
          yaklasanAcik ? 'Daha az göster' : `Hepsini gör (+${yak.length - 4})`) : null));
    }
    sayfa.append(h('div', { class: 'verki-bar' },
      h('button', { type: 'button', class: 'vb-yaz', onclick: () => git('verki') }, h('span', { class: 'vb-yuz' }, '🦉'), h('span', {}, 'Verki\'ye sor ya da söyle…')),
      h('button', { type: 'button', class: 'vb-mik', 'aria-label': 'Sesli söyle', onclick: () => { git('verki'); if (K.sesVar) verkiSesle(); } }, '🎤')));

    const p = v.planlar.find((x) => x.aktif);
    const aktifler = v.planlar.filter((x) => x.aktif);
    const hp = M.haftaPuani(v, d);
    const eveAcik = v.eve && v.eve.tarih === d;
    const karo = (sinif, simge, rozet, ad, alt, fn) => h('button', { class: `karo ${sinif}`, type: 'button', onclick: fn },
      h('div', { class: 'karo-ust' }, h('span', { class: 'karo-simge' }, simge), rozet ? h('span', { class: 'karo-rozet' }, rozet) : null),
      h('div', {}, h('b', {}, ad), h('small', {}, alt)));
    const ozet = ozetSeridi(); if (ozet) sayfa.append(ozet);
    sayfa.append(h('div', { class: 'karolar' },
      karo('k-bugun', '☀️', liste.length ? `${biten} / ${liste.length}` : null, 'Bugün', kal.length ? `Yapacaklarım · +${kal.length} kalan` : 'Yapacaklarım', () => git('bugun')),
      karo('k-plan', p ? p.simge : '✍️', p ? `🔥 ${M.seri(v, d)}` : null, 'Planım',
        aktifler.length > 1 ? `${aktifler.length} plan: ${aktifler.map((x) => x.simge).join(' ')}` : p ? p.ad : v.planlar.length ? 'Plan durdu' : 'Plan kur', () => git('plan')),
      karo('k-hafta', '📊', hp.gun ? `${hp.girdi} / ${hp.gun}` : null, 'Haftam', 'Neler yaptım', () => git('hafta')),
      karo(`k-eve${eveAcik ? ' basildi' : ''}`, '🏠', null, eveAcik ? 'Hoş geldin' : 'Eve geldim',
        eveAcik ? `${M.saatStr(v.eve.zaman + v.ayar.eveDk * 60000)}'de hatırlatırım` : `${v.ayar.eveDk} dk sonra ⏰`,
        () => { if (eveAcik) yudum(`${M.saatStr(v.eve.zaman + v.ayar.eveDk * 60000)}'de hatırlatacağım`); else eveGeldim(); })));
    kok.append(sayfa);
  }

  // =====================================================================
  // BUGÜN
  // =====================================================================
  function bugunCiz(kok) {
    const d = bugun();
    const durdu = M.araMi(v, d);
    const liste = gunListesi(d);
    const biten = liste.filter((x) => x.bitti).length;
    const sayfa = h('div', { class: 'sayfa' });
    sayfa.append(ustBaslik(M.guzelTarih(d), 'Bugün yapacaklarım', { geri: true }));
    if (v.ara) sayfa.append(araSeridi());

    if (liste.length) {
      sayfa.append(h('div', { class: 'ilerleme' },
        h('span', { class: 'cubuk' }, h('i', { style: { width: `${(biten / liste.length) * 100}%` } })),
        h('b', {}, `${biten} / ${liste.length} yapıldı`),
        h('span', { class: 'seri-rozet' }, `🔥 ${M.seri(v, d)}`)));
    }

    const kal = durdu ? [] : M.kalanlar(v);
    kal.forEach((o) => sayfa.append(h('div', { class: 'is kalan', '--renk': planRenk(o) },
      h('div', { class: 'govde', onclick: () => isMenu(o, null) }, h('div', { class: 'ad' }, `${planSimge(o)} ${M.isAdi(v, o)}`), h('div', { class: 'bilgi' }, o.birikti > 1 ? `${o.birikti} gündür yapılmadı · en son ${gunAdi(o.asil)}` : `${gunAdi(o.asil)} kalmıştı`)),
      h('button', { class: 'mini', type: 'button', onclick: () => tasiIste(o, d) }, 'Bugüne al'))));

    if (durdu) sayfa.append(h('div', { class: 'kart bos' }, h('div', { class: 'buyuk' }, v.ara.neden === 'hasta' ? '🤒' : '🏖️'), h('h3', {}, v.ara.neden === 'hasta' ? 'Bugün dinlen, iyileşmene bak' : 'Ara verdin, keyfini çıkar'), h('p', {}, 'Plan hatırlatmaları duruyor. Serin bozulmaz.')));
    liste.forEach((x) => sayfa.append(satir(x)));
    // Bugünden başka güne aktarılanlar: soluk kart, sayılmaz, geri alınabilir
    Object.values(v.ornekler).filter((o) => o.asil === d && o.tarih && o.tarih > d && o.durum === 'bekliyor').forEach((o) =>
      sayfa.append(h('div', { class: 'is2 d-kacirildi', '--renk': planRenk(o) },
        h('div', { class: 'is2-ust' }, h('div', { class: 'govde' }, h('div', { class: 'ad' }, M.isAdi(v, o)), h('div', { class: 'bilgi' }, `→ ${gunAdi(o.tarih)} günü aktarıldı`))),
        h('div', { class: 'sonuc' }, h('span', {}, '➡️ Aktarıldı'), h('button', { type: 'button', class: 'geri-al', onclick: () => degistir(() => { M.tasi(v, o.id, d); }, 'Bugüne geri alındı') }, 'Geri al')))));
    if (!liste.length && !durdu && !kal.length) {
      sayfa.append(h('div', { class: 'kart bos' }, h('div', { class: 'buyuk' }, '🌙'), h('h3', {}, 'Bugün iş yok'),
        h('p', {}, 'Eklemek için alttaki ＋ düğmesine bas.')));
    }
    if (liste.length) sayfa.append(h('p', { class: 'ipucu' }, '💡 Her işin altındaki düğmelerle karar ver. İşin adına dokunursan daha fazla seçenek açılır: kısa yaptım, düzenle, sil.'));
    kok.append(sayfa);
  }

  // ---------- kendi eklediğin işler (notlar) ----------
  function notIsaret(n, d) {
    const k = `${n.id}|${d}`;
    const bitti = v.notBitti[k] === true;
    if (!bitti) sonBiten = k;
    degistir(() => { if (bitti) delete v.notBitti[k]; else v.notBitti[k] = true; }, bitti ? 'İşaret kaldırıldı' : kutlama());
    setTimeout(() => { sonBiten = null; }, 600);
  }

  function notMenu(n, d) {
    const bitti = M.notBittiMi(v, n, d);
    const tekrarli = n.tekrar !== 'yok';
    const liste = h('div', { style: { marginTop: '10px' } },
      bitti
        ? secenek('↩️', 'İşareti kaldır', 'Yanlışlıkla işaretlediysen', () => { tabakaKapat(); notIsaret(n, d); })
        : secenek('✅', 'Yaptım', null, () => { tabakaKapat(); notIsaret(n, d); }),
      secenek('✏️', 'Düzenle', 'Adını, gününü ya da saatini değiştir', () => ekleFormu(n, d)),
      secenek('📅', 'Başka güne taşı', null, () => notGunSec(n, d)),
      tekrarli ? secenek('🗑️', 'Sadece bu günü sil', 'Diğer günler kalır', () => { tabakaKapat(); degistir(() => { n.istisna = [...(n.istisna || []), d]; }, 'Bu günkü silindi'); }) : null,
      secenek('🗑️', tekrarli ? 'Hepsini sil' : 'Sil', null, () => { tabakaKapat(); degistir(() => { v.notlar = v.notlar.filter((x) => x !== n); }, 'Silindi'); }, { style: { color: 'var(--kirmizi)' } }));
    tabaka([h('h2', {}, n.baslik),
      h('p', { class: 'aciklama' }, `${gunAdi(d)}${n.saat ? ` · 🔔 ${n.saat}` : ' · saat yok'}${tekrarli ? ' · ' + TEKRAR_AD[n.tekrar] : ''}`),
      n.aciklama ? h('div', { class: 'rehber' }, n.aciklama) : null, liste]);
  }

  /** Kendi eklediğin işi başka güne taşı. Tekrarlıysa sadece o günkü taşınır. */
  function notTasi(n, d, hedef) {
    if (n.tekrar === 'yok') { n.tarih = hedef; return; }
    n.istisna = [...(n.istisna || []), d];
    v.notlar.push({ ...JSON.parse(JSON.stringify(n)), id: M.kimlik('n'), tarih: hedef, tekrar: 'yok', istisna: [] });
  }
  function notGunSec(n, d) {
    const liste = h('div', { class: 'gun-liste' });
    for (let i = 0; i < 21; i++) {
      const g = M.gunEkle(bugun(), i);
      if (g === d) continue;
      const say = gunListesi(g).length;
      liste.append(secenek(M.KISA[M.haftaGunu(g)], gunAdi(g), say ? `${say} iş var` : 'Boş', () => { tabakaKapat(); degistir(() => notTasi(n, d, g), `${gunAdi(g)} gününe taşındı`); }));
    }
    tabaka([h('h2', {}, 'Hangi güne?'), liste]);
  }

  function haftaRozeti() {
    const p = M.haftaPuani(v, bugun());
    return p.gun ? h('span', { class: 'rozet' }, `📆 Hafta ${p.girdi}/${p.gun}`) : null;
  }

  function eveGeldim() {
    degistir(() => { v.eve = { tarih: bugun(), zaman: Date.now() }; }, `Hoş geldin 🏠 ${v.ayar.eveDk} dakika sonra hatırlatacağım`);
  }

  // ---------- ara ver ----------
  function araSeridi() {
    const a = v.ara;
    const ne = a.neden === 'hasta' ? '🤒 Hastalık arası' : a.neden === 'tatil' ? '🏖️ Tatil arası' : '⏸️ Ara';
    const ne2 = a.bit ? `${kisaTarih(a.bit)} dahil` : 'sen açana kadar';
    return h('div', { class: 'serit mor' }, h('span', { class: 'metin' }, `${ne} · ${ne2}`),
      h('button', { type: 'button', onclick: () => degistir(() => { M.araBitir(v, bugun(), true); }, 'Programa döndün 🌱') }, 'Bitir'));
  }

  function araFormu() {
    let neden = 'hasta', sure = 1, sus = false;
    const nedenler = h('div', { class: 'secimler' });
    const sureler = h('div', { class: 'secimler' });
    const yenile = () => {
      nedenler.replaceChildren(...[['hasta', '🤒 Hastayım'], ['tatil', '🏖️ Tatildeyim'], ['diger', '⏸️ Başka']].map(([k, y]) => h('button', { type: 'button', class: `secim${neden === k ? ' acik' : ''}`, onclick: () => { neden = k; yenile(); } }, y)));
      sureler.replaceChildren(...[[1, '1 gün'], [3, '3 gün'], [7, '1 hafta'], [0, 'Ben açana kadar']].map(([k, y]) => h('button', { type: 'button', class: `secim${sure === k ? ' acik' : ''}`, onclick: () => { sure = k; yenile(); } }, y)));
      dug.classList.toggle('acik', sus);
    };
    const dug = h('button', { type: 'button', class: 'dug', 'aria-label': 'Notları da sustur', onclick: () => { sus = !sus; yenile(); } });
    tabaka([
      h('h2', {}, 'Ara ver'), h('p', { class: 'aciklama' }, 'Plan hatırlatmaları durur, serin bozulmaz. Canlı ders gibi aylık hakların kaybolmaz, bekleyenlerde durur.'),
      h('div', { class: 'alan' }, h('div', { class: 'lbl' }, 'Neden?'), nedenler),
      h('div', { class: 'alan' }, h('div', { class: 'lbl' }, 'Ne kadar?'), sureler),
      h('div', { class: 'anahtar' }, h('span', { class: 'yazi' }, h('b', {}, 'Takvim notlarını da sustur'), h('span', {}, 'Kapalıysa randevu hatırlatmaları gelmeye devam eder')), dug),
      h('button', { class: 'dugme tam', type: 'button', style: { marginTop: '8px' }, onclick: () => {
        tabakaKapat();
        degistir(() => { if (v.ara) { M.araBitir(v, bugun(), true); v.aradanDondu = null; } v.ara = { neden, bas: bugun(), bit: sure ? M.gunEkle(bugun(), sure - 1) : null, notSus: sus }; }, neden === 'hasta' ? 'Geçmiş olsun, dinlen 🤍' : 'Ara verildi');
      } }, 'Ara ver'),
    ]);
    yenile();
  }

  // =====================================================================
  // HAFTA
  // =====================================================================
  function haftaCiz(kok) {
    const b = bugun();
    const bas = M.gunEkle(M.haftaBasi(b), haftaKay * 7);
    const son = M.gunEkle(bas, 6);
    const sayfa = h('div', { class: 'sayfa' });
    sayfa.append(ustBaslik('Haftam', haftaKay === 0 ? 'Bu hafta' : haftaKay === 1 ? 'Gelecek hafta' : haftaKay === -1 ? 'Geçen hafta' : `${kisaTarih(bas)} haftası`, { geri: true }));
    sayfa.append(h('div', { class: 'hafta-nav' },
      h('button', { type: 'button', 'aria-label': 'Önceki hafta', onclick: () => { haftaKay--; ciz(); } }, ikon('sol', 20)),
      h('b', {}, `${kisaTarih(bas)} – ${kisaTarih(son)}`),
      h('button', { type: 'button', 'aria-label': 'Sonraki hafta', onclick: () => { haftaKay++; ciz(); } }, ikon('sag', 20))));

    if (haftaKay === 0) {
      const yil = M.tarihOku(b).getFullYear();
      sayfa.append(h('div', { class: 'ozet-giris' },
        h('button', { type: 'button', class: 'og ay', onclick: () => ayRaporu(b.slice(0, 7)) }, h('span', {}, '📅'), h('b', {}, 'Aylık rapor'), h('small', {}, `${M.AYLAR[M.tarihOku(b).getMonth()]} nasıl gidiyor?`)),
        h('button', { type: 'button', class: 'og yil', onclick: () => hikaye(M.yilOzeti(v, yil, bugun()), 'yil') }, h('span', {}, '✨'), h('b', {}, `${yil} özetim`), h('small', {}, 'Hikâye gibi izle'))));
      const p = M.haftaPuani(v, b);
      sayfa.append(h('div', { class: 'sayilar' },
        h('div', { class: 'sayi' }, h('b', {}, `🔥 ${M.seri(v, b)}`), h('span', {}, 'günlük seri')),
        h('div', { class: 'sayi' }, h('b', {}, `${p.girdi}/${p.gun || 0}`), h('span', {}, 'bu hafta çalıştığın gün'))));
      // haftalık hedefler
      for (const pl of v.planlar.filter((x) => x.aktif)) {
        const kota = M.haftaKota(v, pl, b);
        const kart = h('div', { class: 'kart kota', '--renk': pl.renk },
          h('div', { style: { display: 'flex', alignItems: 'center', gap: '8px', fontWeight: 800 } }, `${pl.simge} ${pl.ad}`, h('span', { class: 'soluk kucuk', style: { marginLeft: 'auto', fontWeight: 600 } }, 'haftalık hedef')),
          kota.map((k) => h('div', { class: 'kota-sira' }, h('span', { class: 'ad' }, k.gorev.ad),
            h('span', { class: 'cubuk' }, h('i', { style: { width: `${Math.min(100, (k.yapilan / Math.max(1, k.hedef)) * 100)}%` } })),
            h('span', { class: 'say' }, `${String(k.yapilan).replace('.', ',')}/${k.hedef}`))));
        for (const g of pl.gorevler.filter((x) => x.aylikSinir)) {
          const s = M.aylikSayac(v, pl, g, b);
          kart.append(h('p', { class: 'soluk kucuk', style: { marginTop: '12px' } }, `🎟️ ${g.ad}: bu ay ${s.kullanilan}/${s.sinir} · ay bitimine ${s.kalanGun} gün`));
        }
        sayfa.append(kart);
      }
    }

    const kart = h('div', { class: 'kart', style: { padding: '6px 14px' } });
    for (let i = 0; i < 7; i++) {
      const d = M.gunEkle(bas, i);
      const isler = M.gunIsleri(v, d).filter((o) => o.durum !== 'birakildi');
      const notSay = M.gunNotlari(v, d).length;
      const ic = h('div', { class: 'isler' });
      if (M.araMi(v, d)) ic.append(h('span', { class: 'dinlenme' }, v.ara && v.ara.neden === 'hasta' ? '🤒 ara' : '⏸️ ara'));
      isler.forEach((o) => {
        const gecti = d < b && o.durum === 'bekliyor';
        ic.append(h('button', { type: 'button', class: `cip${M.bittiMi(o) ? ' bitti' : ''}${o.durum === 'kisa' ? ' kisa' : ''}${o.durum === 'ara' ? ' ara' : ''}${gecti ? ' gecti' : ''}`, '--renk': planRenk(o), onclick: () => isMenu(o, d) },
          M.bittiMi(o) ? '✓ ' : '', M.isAdi(v, o)));
      });
      if (!isler.length && !M.araMi(v, d)) ic.append(h('span', { class: 'dinlenme' }, M.haftaGunu(d) === 6 ? '🌙 dinlenme' : '—'));
      if (notSay) ic.append(h('span', { class: 'etiket' }, `🗒️ ${notSay}`));
      const t = M.tarihOku(d);
      kart.append(h('div', { class: `gun-satir${d === b ? ' bugun' : ''}` }, h('div', { class: 'gun' }, h('b', {}, M.KISA[i]), h('span', {}, t.getDate())), ic));
    }
    sayfa.append(h('div', { class: 'kart-baslik' }, h('h2', {}, 'Günler'), h('span', { class: 'ek' }, 'Bir işe dokun: yaptım, aktar…')), kart);

    const kal = M.kalanlar(v);
    if (kal.length && haftaKay === 0) {
      sayfa.append(h('div', { class: 'kart-baslik' }, h('h2', {}, 'Bekleyenler'), h('span', { class: 'ek' }, `${kal.length} iş`)));
      const k2 = h('div', { class: 'kart', style: { padding: '6px 14px' } });
      kal.forEach((o) => k2.append(h('div', { class: 'not' }, h('span', { class: 'saat sik' }, kisaTarih(o.asil)), h('span', { class: 'ad', onclick: () => isMenu(o, null) }, `${planSimge(o)} ${M.isAdi(v, o)}`),
        h('button', { class: 'dugme sade', type: 'button', style: { minHeight: '38px', padding: '0 12px', fontSize: '14px' }, onclick: () => gunSec(o) }, 'Gün seç'))));
      sayfa.append(k2);
    }
    sayfa.append(h('button', { class: 'dugme sade tam', type: 'button', style: { marginTop: '6px' }, onclick: araFormu }, v.ara ? '⏸️ Arayı düzenle' : '⏸️ Ara ver (hastalık, tatil)'));
    kok.append(sayfa);
  }

  // =====================================================================
  // AYLIK RAPOR ve YIL ÖZETİ (hikâye)
  // =====================================================================
  const fmt = (n) => Number(n).toLocaleString('tr-TR');
  const sureYaz = (dk) => (dk < 60 ? `${dk} dk` : `${Math.floor(dk / 60)} sa${dk % 60 ? ` ${dk % 60} dk` : ''}`);
  const sureBuyuk = (dk) => (dk < 60 ? { n: dk, birim: 'dakika' } : { n: Math.round(dk / 6) / 10, birim: 'saat' });
  const azHareket = () => window.matchMedia && matchMedia('(prefers-reduced-motion: reduce)').matches;

  /** Verilerden bir "iPlan karakteri" çıkar (Spotify'daki dinleyici tipi gibi). */
  function karakter(r) {
    const oran = r.gunSayisi ? r.aktifGun / r.gunSayisi : 0;
    if (r.enUzunSeri >= 14) return ['🏔️', 'Zirve Tırmanıcısı', `${r.enUzunSeri} gün üst üste bırakmadın. Vazgeçmek senin sözlüğünde yok.`];
    if (oran >= 0.8) return ['☀️', 'Her Gün Sahnede', 'Günlerinin neredeyse hepsinde bir şey yaptın. İstikrar senin süper gücün.'];
    if (r.planIs && r.kisa / r.planIs >= 0.15) return ['🌱', 'Az Ama Hiç Bırakmayan', 'Yorgun günlerde bile “kısa da olsa yaparım” dedin. Asıl başarı bu.'];
    if (r.enIyiGun === 5) return ['🌙', 'Hafta Sonu Savaşçısı', 'Herkes dinlenirken sen çalıştın. Cumartesiler senin.'];
    if (r.enIyiGun === 0) return ['🚀', 'Pazartesi Roketi', 'Haftaya hep güçlü başladın. Pazartesi sendromu sana uğramıyor.'];
    if (r.notIs > r.planIs) return ['🗒️', 'Liste Ustası', 'Kendi eklediğin işleri bir bir kapattın. Aklındakini unutmuyorsun.'];
    return ['🧭', 'Kendi Yolunun Kaşifi', 'Kendi ritmini buldun. Yavaş ya da hızlı, hep ileri.'];
  }

  /** Aylık rapor: alttan açılan kart. Oklarla aylar arasında gezilir. */
  function ayRaporu(ay) {
    const kap = h('div', { class: 'rapor' });
    const enEski = (v.olusturma || bugun()).slice(0, 7), buAy = bugun().slice(0, 7);
    const yaz = (a) => {
      const r = M.ayOzeti(v, a, bugun());
      const fark = r.gecen ? r.toplam - r.gecen.toplam : null;
      const kalan = M.gunFarki(bugun(), M.ayAraligi(a)[1]);
      const ok = (yon, ad, acik) => h('button', { type: 'button', class: 'rp-ok', 'aria-label': ad, disabled: !acik, onclick: () => yaz(M.ayEkle(a, yon)) }, ikon(yon < 0 ? 'sol' : 'sag', 20));
      const ust = h('div', { class: 'rp-ust' },
        h('div', { class: 'rp-nav' }, ok(-1, 'Önceki ay', a > enEski), h('div', {}, h('small', {}, 'AYLIK RAPOR'), h('b', {}, `${r.ayAd} ${r.yil}`)), ok(1, 'Sonraki ay', a < buAy)),
        h('div', { class: 'rp-dev' }, h('span', { class: 'rp-sayi' }, fmt(r.toplam)), h('span', {}, 'iş bitirdin')),
        !r.bitti ? h('span', { class: 'rp-cip' }, `⏳ Ay sürüyor · ${kalan} gün var`) :
        fark == null ? h('span', { class: 'rp-cip' }, '✨ İlk ayın') :
          h('span', { class: 'rp-cip' }, fark > 0 ? `↑ ${r.gecen.ayAd}'a göre ${fark} fazla` : fark < 0 ? `↓ ${r.gecen.ayAd}'a göre ${-fark} az` : `= ${r.gecen.ayAd} ile aynı`));
      if (!r.toplam) {
        kap.replaceChildren(ust, h('div', { class: 'kart bos', style: { boxShadow: 'none' } }, h('div', { class: 'buyuk' }, '🌙'), h('h3', {}, 'Bu ay henüz iş yok'), h('p', {}, a === buAy ? 'Bir şey bitirdiğinde burada görünecek.' : 'Bu ayda kayıt bulunamadı.')));
        return;
      }
      const oe = v.planlar.find((p) => p.id === 'oe');
      const canliG = oe && oe.gorevler.find((g) => g.aylikSinir);
      const kutu = (simge, deger, ad) => h('div', { class: 'rp-kutu' }, h('span', {}, simge), h('b', {}, deger), h('small', {}, ad));
      const kutular = h('div', { class: 'rp-kutular' },
        kutu('⏱️', sureYaz(r.dakika), 'odak süresi'),
        kutu('📅', `${r.aktifGun}/${r.gunSayisi}`, 'aktif gün'),
        kutu('🔥', `${r.enUzunSeri} gün`, 'en uzun seri'),
        canliG ? kutu('🎟️', `${r.canli}/${canliG.aylikSinir}`, 'canlı ders') : kutu('🗒️', r.notIs, 'kendi işin'));
      // ısı haritası: ayın günleri
      const [ab, as] = M.ayAraligi(a);
      const max = Math.max(1, ...Object.values(r.gunler).map((x) => x.plan + x.not));
      const harita = h('div', { class: 'rp-harita' }, M.KISA.map((k) => h('span', { class: 'rp-gb' }, k[0])));
      for (let k = 0; k < M.haftaGunu(ab); k++) harita.append(h('span'));
      for (let d = ab; d <= as; d = M.gunEkle(d, 1)) {
        const x = r.gunler[d], n = x ? x.plan + x.not : 0;
        const dis = d > bugun() || d < r.bas;
        harita.append(h('span', { class: `rp-h s${n ? Math.ceil((n / max) * 4) : 0}${dis ? ' dis' : ''}${d === bugun() ? ' bugun' : ''}`, title: `${kisaTarih(d)}: ${n} iş` }, M.tarihOku(d).getDate()));
      }
      const enPlan = Math.max(1, ...r.planlar.map((p) => p.is));
      const planlar = r.planlar.map((p) => h('div', { class: 'rp-plan', '--renk': p.renk },
        h('div', { class: 'rp-plan-ad' }, h('span', {}, `${p.simge} ${p.ad}`), h('small', {}, `${p.is} iş${p.dk ? ' · ' + sureYaz(p.dk) : ''}`)),
        h('span', { class: 'cubuk' }, h('i', { style: { width: `${(p.is / enPlan) * 100}%` } }))));
      const satir = (simge, ad, deger) => h('div', { class: 'rp-satir' }, h('span', { class: 'rp-s-simge' }, simge), h('span', {}, ad), h('b', {}, deger));
      const [ks, ka] = karakter(r);
      const soz = !r.bitti ? `Ay daha bitmedi, ${kalan} gün var. Haritayı doldurmaya devam 💪` : !r.gecen ?'Her şey bir yerden başlar. Bu ay başladın, gerisi gelir ✨'
        : fark > 0 ? `Geçen aydan daha iyi gittin. Yükseliştesin 📈`
          : fark < 0 ? 'Bu ay biraz yavaştı. Sorun değil, yeni ay yeni sayfa 🌱' : 'Aynı tempoyu korudun. İstikrar da bir başarı 💪';
      kap.replaceChildren(...[ust, kutular,
        h('div', { class: 'rp-baslik' }, 'Ayın haritası', h('small', {}, 'koyu = dolu gün')), harita,
        r.planlar.length ? h('div', { class: 'rp-baslik' }, 'Planlara göre') : null, ...planlar,
        h('div', { class: 'rp-baslik' }, 'Öne çıkanlar'),
        h('div', { class: 'rp-satirlar' },
          r.enIyiGun != null ? satir('📆', 'En verimli günün', M.GUNLER[r.enIyiGun]) : null,
          r.enCokIs ? satir('🎵', 'Ayın marşı', `${r.enCokIs.ad} · ${r.enCokIs.sayi}×`) : null,
          r.enDolu ? satir('⚡', 'En dolu gün', `${kisaTarih(r.enDolu.tarih)} · ${r.enDolu.sayi} iş`) : null,
          r.kisa ? satir('🌱', '“Kısa yaptım” dediğin', `${r.kisa} kez`) : null,
          satir(ks, 'Ayın karakteri', ka)),
        h('p', { class: 'rp-soz' }, soz),
        h('button', { class: 'dugme tam rp-izle', type: 'button', onclick: () => hikaye(r, 'ay') }, '▶ Hikâye olarak izle')].filter(Boolean));
    };
    yaz(ay);
    tabaka(kap);
  }

  // ---------- tam ekran hikâye (Spotify Wrapped tarzı) ----------
  let acikHikaye = null;
  function hikayeKapat() { if (!acikHikaye) return false; const x = acikHikaye; acikHikaye = null; x.kapat(); return true; }

  function slaytlar(r, tur) {
    const baslik = tur === 'yil' ? `${r.yil}` : `${r.ayAd} ${r.yil}`;
    const donem = tur === 'yil' ? 'bu yıl' : 'bu ay';
    const ust = (t) => h('div', { class: 'hk-ust' }, t);
    const dev = (n, birim) => h('div', { class: 'hk-dev' }, h('span', { class: 'hk-sayi', 'data-n': n }, fmt(n)), birim ? h('span', { class: 'hk-birim' }, birim) : null);
    const alt = (t) => h('p', { class: 'hk-alt' }, t);
    const emo = (e) => h('div', { class: 'hk-emo' }, e);
    const cubuklar = (deg, etk, vurgu) => {
      const m = Math.max(1, ...deg);
      return h('div', { class: 'hk-cubuklar' }, deg.map((x, k) => h('div', { class: `hk-cubuk${k === vurgu ? ' vurgu' : ''}` },
        h('span', { class: 'hk-c-ic' }, h('i', { style: { height: `${Math.max(4, (x / m) * 100)}%`, animationDelay: `${0.5 + k * 0.06}s` } })), h('small', {}, etk[k]))));
    };
    const L = [];
    const ekle = (renk, icerik) => L.push({ renk, icerik });
    ekle(['#5a4bd8', '#c04bd8'], () => [emo('✨'), ust(`${baslik.toLocaleUpperCase('tr')} ÖZETİN`), h('h1', { class: 'hk-h1' }, `${v.ad || 'Hocam'}, ${donem} neler yaptın, bir bakalım mı?`), alt('Dokun: ileri · Sola dokun: geri · Basılı tut: dur')]);
    ekle(['#e3365f', '#ff9a5c'], () => [ust(`${donem.toLocaleUpperCase('tr')} TOPLAM`), dev(r.toplam), h('div', { class: 'hk-h2' }, 'iş bitirdin'),
      alt(`${r.notIs ? `${r.planIs} tanesi planından, ${r.notIs} tanesi kendi eklediklerin.` : 'Hepsi planından.'}${r.kisa ? ` ${r.kisa} kez “kısa yaptım” dedin ama bırakmadın.` : ''}`)]);
    if (r.dakika) {
      const s = sureBuyuk(r.dakika);
      ekle(['#11865a', '#4fd6a0'], () => [emo('⏱️'), ust('ODAKLANDIĞIN SÜRE'), dev(s.n, s.birim), alt(`Bu, 30 dakikalık ${fmt(Math.round(r.dakika / 30))} ders saati eder 📚`)]);
    }
    const oe = v.planlar.find((p) => p.id === 'oe');
    if (oe && r.oeDk) {
      const s = sureBuyuk(r.oeDk);
      ekle(['#2050d8', '#6fa8ff'], () => [emo('🇬🇧'), ust('İNGİLİZCEYE AYIRDIĞIN'), dev(s.n, s.birim),
        alt(r.canli ? `${r.canli} canlı derse girdin. Konuşma kası böyle gelişir 🗣️` : 'Her dakika kulağına ve diline yatırım 🗣️')]);
    }
    const oran = r.gunSayisi ? Math.round((r.aktifGun / r.gunSayisi) * 100) : 0;
    ekle(['#d98a00', '#ffd166'], () => [emo('📅'), ust('SAHNEDE OLDUĞUN GÜN'), dev(r.aktifGun, `/ ${r.gunSayisi} gün`), alt(`Günlerinin %${oran} kadarında bir şey yaptın.`)]);
    ekle(['#c7362e', '#ff8a4c'], () => [h('div', { class: 'hk-emo alev' }, '🔥'), ust('EN UZUN SERİN'), dev(r.enUzunSeri, 'gün'),
      alt(r.enUzunSeri >= 7 ? 'Bir haftadan uzun, hiç kopmadan. Bu disiplin 💎' : 'Her seri bir gün başlar. Bir sonrakini daha uzun yapalım 💪')]);
    if (r.enIyiGun != null) {
      ekle(['#6d28d9', '#c084fc'], () => [ust('SENİN GÜNÜN'), h('div', { class: 'hk-h1 buyuk' }, M.GUNLER[r.enIyiGun]),
        alt(`En çok iş bitirdiğin gün ${M.GUNLER[r.enIyiGun].toLowerCase()}.`), cubuklar(r.haftaGunleri, M.KISA, r.enIyiGun)]);
    }
    if (tur === 'yil' && r.enIyiAy != null) {
      ekle(['#0b6f88', '#2fd3ee'], () => [ust('EN PARLAK AYIN'), h('div', { class: 'hk-h1 buyuk' }, M.AYLAR[r.enIyiAy]),
        alt(`${fmt(r.aylar[r.enIyiAy])} işle yılın zirvesi.`), cubuklar(r.aylar, M.AYLAR.map((a) => a[0]), r.enIyiAy)]);
    } else if (r.enDolu) {
      ekle(['#0b6f88', '#2fd3ee'], () => [emo('⚡'), ust('EN DOLU GÜNÜN'), h('div', { class: 'hk-h1 buyuk' }, kisaTarih(r.enDolu.tarih)), alt(`O gün tam ${r.enDolu.sayi} iş bitirdin.`)]);
    }
    if (r.enCokIsler.length) {
      ekle(['#121620', '#2c3346'], () => [ust(tur === 'yil' ? 'YILIN LİSTESİ' : 'AYIN LİSTESİ'), h('div', { class: 'hk-h2 sol' }, 'En çok yaptıkların'),
        h('ol', { class: 'hk-liste' }, r.enCokIsler.map((x, k) => h('li', { style: { animationDelay: `${0.4 + k * 0.18}s` } }, h('span', { class: 'hk-no' }, k + 1), h('span', { class: 'hk-ad' }, x.ad), h('b', {}, `${x.sayi}×`))))]);
    }
    const [ks, ka, kd] = karakter(r);
    ekle(['#4b3fd0', '#e3365f'], () => [ust('İPLAN KARAKTERİN'), h('div', { class: 'hk-emo kocaman' }, ks), h('div', { class: 'hk-h1' }, ka), alt(kd)]);
    ekle(['#161a26', '#3a3361'], () => {
      const k = (e, d, a) => h('div', { class: 'hk-k' }, h('span', {}, e), h('b', {}, d), h('small', {}, a));
      return [h('div', { class: 'hk-son' },
        h('div', { class: 'hk-son-bas' }, h('b', {}, `${v.ad || 'Hocam'} · ${baslik}`), h('small', {}, 'iPlan özeti')),
        h('div', { class: 'hk-son-ust' }, h('span', { class: 'hk-emo' }, ks), h('div', {}, h('small', {}, 'Karakterin'), h('b', {}, ka))),
        h('div', { class: 'hk-son-grid' },
          k('✅', fmt(r.toplam), 'iş'), k('⏱️', sureYaz(r.dakika), 'odak'), k('📅', r.aktifGun, 'aktif gün'), k('🔥', r.enUzunSeri, 'en uzun seri'),
          k('📆', r.enIyiGun != null ? M.GUNLER[r.enIyiGun] : '—', 'senin günün'), k('🎵', r.enCokIs ? r.enCokIs.ad : '—', 'en çok'))),
      alt('Saklamak istersen ekran görüntüsü al 📸'),
      h('div', { class: 'hk-dugmeler' },
        h('button', { type: 'button', class: 'hk-dug', 'data-git': 'bas' }, '↺ Baştan'),
        h('button', { type: 'button', class: 'hk-dug acik', 'data-git': 'kapat' }, 'Kapat'))];
    });
    return L;
  }

  function hikaye(r, tur) {
    if (!r || !r.toplam) { yudum('Özet için henüz bitmiş iş yok'); return; }
    tabakaKapat(true); hikayeKapat();
    const L = slaytlar(r, tur);
    let i = 0, basTut = 0;
    const segler = h('div', { class: 'hk-segler' }, L.map(() => h('span', { class: 'hk-seg' }, h('i'))));
    const sahne = h('div', { class: 'hk-sahne' });
    const kok = h('div', { class: 'hikaye', role: 'dialog', 'aria-label': 'Özet hikâyesi' }, sahne, segler,
      h('button', { type: 'button', class: 'hk-kapat', 'aria-label': 'Kapat', 'data-git': 'kapat' }, '✕'));
    const saydir = (el) => el.querySelectorAll('.hk-sayi').forEach((s) => {
      const hedef = Number(s.dataset.n); if (azHareket() || !hedef) return;
      const t0 = performance.now(), kesir = hedef % 1 !== 0;
      const adim = (t) => { const p = Math.min(1, (t - t0) / 1100), e = 1 - Math.pow(1 - p, 3);
        s.textContent = fmt(kesir ? Math.round(hedef * e * 10) / 10 : Math.round(hedef * e)); if (p < 1 && s.isConnected) requestAnimationFrame(adim); };
      requestAnimationFrame(adim);
    });
    const goster = (n) => {
      i = Math.max(0, Math.min(L.length - 1, n));
      [...segler.children].forEach((s, k) => { s.className = `hk-seg${k < i ? ' dolu' : k === i ? ' acik' : ''}`; });
      const yeni = h('i'); segler.children[i].replaceChildren(yeni);
      if (i < L.length - 1) yeni.addEventListener('animationend', () => { if (acikHikaye) goster(i + 1); });
      const s = L[i];
      const el = h('div', { class: 'hk-slayt', style: { background: `linear-gradient(160deg, ${s.renk[0]}, ${s.renk[1]})` } },
        h('span', { class: 'hk-blob b1' }), h('span', { class: 'hk-blob b2' }),
        h('div', { class: 'hk-ic' }, s.icerik().map((c, k) => { c.style.setProperty('--s', k); c.classList.add('hk-y'); return c; })));
      sahne.replaceChildren(el); saydir(el);
    };
    kok.addEventListener('pointerdown', (e) => { if (e.target.closest('button')) return; basTut = Date.now(); kok.classList.add('durdu'); });
    kok.addEventListener('pointerup', (e) => {
      kok.classList.remove('durdu');
      const b = e.target.closest('button');
      if (b) { if (b.dataset.git === 'kapat') hikayeKapat(); else if (b.dataset.git === 'bas') goster(0); return; }
      if (Date.now() - basTut > 300) return; // basılı tutuldu: sadece durdu
      goster(e.clientX < window.innerWidth * 0.3 ? i - 1 : i + 1);
    });
    kok.addEventListener('pointercancel', () => kok.classList.remove('durdu'));
    document.body.append(kok);
    document.body.classList.add('hk-acik');
    requestAnimationFrame(() => kok.classList.add('acik'));
    acikHikaye = { kapat: () => { kok.classList.remove('acik'); document.body.classList.remove('hk-acik'); setTimeout(() => kok.remove(), 250); } };
    goster(0);
  }

  /** Ana sayfadaki duyuru: ayın ilk haftası geçen ayın raporu, 15 Aralık–15 Ocak yıl özeti. */
  function ozetSeridi() {
    const b = bugun(), t = M.tarihOku(b), gun = t.getDate(), ay = t.getMonth();
    const gizle = (k) => (e) => { e.stopPropagation(); degistir(() => { v.ozetGizli = k; }); };
    const serit = (k, sinif, simge, bas, alt, fn) => (v.ozetGizli === k ? null : h('div', { class: `ozet-serit ${sinif}`, role: 'button', tabindex: 0, onclick: fn },
      h('span', { class: 'os-simge' }, simge), h('div', { class: 'os-yazi' }, h('b', {}, bas), h('small', {}, alt)),
      h('button', { type: 'button', class: 'os-kapat', 'aria-label': 'Gizle', onclick: gizle(k) }, '✕')));
    if ((ay === 11 && gun >= 15) || (ay === 0 && gun <= 15)) {
      const yil = ay === 0 ? t.getFullYear() - 1 : t.getFullYear();
      const r = M.yilOzeti(v, yil, b);
      if (r.toplam) return serit(`yil-${yil}`, 'yil', '✨', `${yil} özetin hazır`, 'Yılını hikâye gibi izle →', () => hikaye(M.yilOzeti(v, yil, bugun()), 'yil'));
    }
    if (gun <= 7) {
      const onceki = M.ayEkle(b.slice(0, 7), -1);
      if (v.olusturma && v.olusturma.slice(0, 7) > onceki) return null;
      const r = M.ayOzeti(v, onceki, b);
      if (r.toplam) return serit(`ay-${onceki}`, 'ay', '📅', `${r.ayAd} raporun hazır`, `${r.toplam} iş · ${sureYaz(r.dakika)} · dokun, bak →`, () => ayRaporu(onceki));
    }
    return null;
  }

  // =====================================================================
  // TAKVİM
  // =====================================================================
  /** Ay değişince seçili gün de o aya geçer (bugünün ayıysa bugün). */
  function ayGit(adim) {
    ayKay += adim;
    const t = M.tarihOku(bugun()); t.setDate(1); t.setMonth(t.getMonth() + ayKay);
    secGun = ayKay === 0 ? bugun() : M.tarihStr(t);
    ciz();
  }
  /** Bir tarihin bugünkü aya göre kaç ay ötede olduğu. */
  const ayFarki = (d) => { const a = M.tarihOku(bugun()), x = M.tarihOku(d); return (x.getFullYear() - a.getFullYear()) * 12 + x.getMonth() - a.getMonth(); };
  function takvimCiz(kok) {
    const b = bugun();
    const ilk = M.tarihOku(b); ilk.setDate(1); ilk.setMonth(ilk.getMonth() + ayKay);
    const ayBas = M.tarihStr(ilk);
    if (!secGun) secGun = b;
    const sayfa = h('div', { class: 'sayfa' });
    sayfa.append(ustBaslik('Takvim', `${M.AYLAR[ilk.getMonth()]} ${ilk.getFullYear()}`));
    const kart = h('div', { class: 'kart' });
    kart.append(h('div', { class: 'ay-ust' },
      h('button', { type: 'button', 'aria-label': 'Önceki ay', onclick: () => ayGit(-1) }, ikon('sol', 20)),
      h('b', {}, M.AYLAR[ilk.getMonth()], ayKay !== 0 || secGun !== b ? h('button', { type: 'button', class: 'bugun-don', onclick: () => { ayKay = 0; secGun = b; ciz(); } }, 'Bugün') : null),
      h('button', { type: 'button', 'aria-label': 'Sonraki ay', onclick: () => ayGit(1) }, ikon('sag', 20))));
    const ay = h('div', { class: 'ay' }, ...M.KISA.map((k) => h('div', { class: 'bas' }, k)));
    const basGun = M.haftaBasi(ayBas);
    for (let i = 0; i < 42; i++) {
      const d = M.gunEkle(basGun, i);
      if (i >= 35 && d.slice(0, 7) !== ayBas.slice(0, 7)) break;
      const gl = gunListesi(d);
      const isler = gl.filter((x) => x.tur === 'is'), notVar = gl.some((x) => x.tur === 'not');
      const eksik = d < b && gl.some((x) => x.durum === 'kacirildi' || (x.durum === 'bekliyor' && x.tur === 'is'));
      const noktalar = h('span', { class: 'noktalar' }, ...[...new Set(isler.map((x) => planRenk(x.o)))].slice(0, 3).map((r) => h('i', { '--renk': r })), notVar ? h('i', { '--renk': '#e39a0c' }) : null);
      ay.append(h('button', { type: 'button', class: `g${d.slice(0, 7) !== ayBas.slice(0, 7) ? ' disarida' : ''}${d === b ? ' bugun' : ''}${d === secGun ? ' secili' : ''}${eksik ? ' eksik' : ''}`, onclick: () => { secGun = d; ciz(); } },
        M.tarihOku(d).getDate(), noktalar));
    }
    kart.append(ay);
    sayfa.append(kart);

    // seçili gün
    const liste = gunListesi(secGun);
    sayfa.append(h('div', { class: 'kart-baslik' }, h('h2', {}, `${gunAdi(secGun)}${M.gunFarki(bugun(), secGun) > 1 || M.gunFarki(bugun(), secGun) < -1 ? '' : ' · ' + kisaTarih(secGun)}`), h('span', { class: 'ek' }, liste.length ? `${liste.length} iş` : '')));
    liste.forEach((x) => sayfa.append(satir(x)));
    if (!liste.length) sayfa.append(h('div', { class: 'kart bos' }, h('div', { class: 'buyuk' }, '📭'), h('h3', {}, 'Bu gün boş'), h('p', {}, 'Bu güne eklemek için ＋ düğmesine bas.'),
      h('button', { class: 'dugme ikincil', type: 'button', style: { marginTop: '12px' }, onclick: () => ekleFormu(null, secGun) }, '＋ Bu güne ekle')));
    kok.append(sayfa);
  }

  /** "＋ Ekle" penceresi: 4 basit soru. Düzenlemede de aynısı açılır. */
  function ekleFormu(n, tarih) {
    const yeni = !n;
    const b = bugun();
    const ilkTarih = n ? (n.tekrar === 'yok' ? n.tarih : (tarih || n.tarih)) : (tarih && tarih >= b ? tarih : b);
    let gunSecim = ilkTarih === b ? 'bugun' : ilkTarih === M.gunEkle(b, 1) ? 'yarin' : 'sec';
    const sonraki = () => { const t = new Date(); t.setHours(t.getHours() + 1, 0, 0, 0); return t.getDate() === new Date().getDate() ? M.saatStr(t.getTime()) : '09:00'; };
    let saatVar = n ? !!n.saat : true;
    let tekrar = n ? n.tekrar : 'yok';
    let onceden = M.oncedenTemiz(n && n.onceden);

    const baslik = h('input', { class: 'girdi buyuk-girdi', placeholder: 'Örn: Dişçiye git', value: n ? n.baslik : '', maxlength: 80, enterkeyhint: 'done' });
    const tarihGirdi = h('input', { class: 'girdi', type: 'date', value: ilkTarih, min: b });
    const saatGirdi = saatKutusu((n && n.saat) || sonraki());
    const gunler = h('div', { class: 'secimler' });
    const saatler = h('div', { class: 'secimler' });
    const tekrarlar = h('div', { class: 'secimler' });
    const oncedenler = h('div', { class: 'secimler', style: { marginTop: '10px' } });
    const saatNot = h('p', { class: 'soluk kucuk', style: { margin: '8px 2px 0' } });
    const cip = (secili, yazi, fn) => h('button', { type: 'button', class: `secim${secili ? ' acik' : ''}`, onclick: () => { fn(); yenile(); } }, yazi);
    const yenile = () => {
      gunler.replaceChildren(cip(gunSecim === 'bugun', 'Bugün', () => { gunSecim = 'bugun'; }), cip(gunSecim === 'yarin', 'Yarın', () => { gunSecim = 'yarin'; }),
        cip(gunSecim === 'sec', gunSecim === 'sec' && tarihGirdi.value ? `📅 ${kisaTarih(tarihGirdi.value)}` : '📅 Gün seç', () => { gunSecim = 'sec'; setTimeout(() => { try { tarihGirdi.showPicker(); } catch (e) { tarihGirdi.focus(); } }, 50); }));
      tarihGirdi.classList.toggle('gizli', gunSecim !== 'sec');
      saatler.replaceChildren(cip(saatVar, '🕒 Saat yaz', () => { saatVar = true; }), cip(!saatVar, 'Saat yok', () => { saatVar = false; }));
      saatGirdi.classList.toggle('gizli', !saatVar);
      saatNot.textContent = saatVar ? (onceden.length ? `Bu saatte ve ${onceden.map((m) => M.oncedenYazi(m) + ' önce').join(', ')} bildirim gelir.` : 'Tam bu saatte bildirim gelir. Önceden de haber istersen aşağıdan seç.') : `Saat yoksa ${v.ayar.ogle}'deki günlük hatırlatmada gelir.`;
      const secenek = [...new Set([15, 60, 1440, ...onceden])].sort((a, c) => a - c);
      oncedenler.replaceChildren(...secenek.map((m) => cip(onceden.includes(m), `🔔 ${M.oncedenYazi(m)} önce`, () => { onceden = onceden.includes(m) ? onceden.filter((x) => x !== m) : M.oncedenTemiz([...onceden, m]); })));
      oncedenler.classList.toggle('gizli', !saatVar);
      tekrarlar.replaceChildren(...[['yok', 'Hayır'], ['gun', 'Her gün'], ['hafta', 'Her hafta'], ['ay', 'Her ay']].map(([k, y]) => cip(tekrar === k, y, () => { tekrar = k; })));
    };
    tarihGirdi.addEventListener('change', yenile);
    const alan = (no, ad, ...ic) => h('div', { class: 'alan' }, h('div', { class: 'soru' }, h('i', {}, no), ad), ...ic);

    const kaydetNot = (kapsam) => {
      const ad = baslik.value.trim();
      if (!ad) { baslik.focus(); baslik.classList.add('hata'); yudum('Önce ne yapacağını yaz'); return; }
      const t = gunSecim === 'bugun' ? b : gunSecim === 'yarin' ? M.gunEkle(b, 1) : (tarihGirdi.value || b);
      const veri = { baslik: ad, tarih: t, saat: saatVar ? (saatGirdi.value || '09:00') : null, tekrar, onceden: saatVar && onceden.length ? onceden : undefined };
      // Tekrarlı notun hepsi değişirken gün elle değiştirilmediyse başlangıç günü korunur (geçmiş günler kaybolmaz)
      if (!yeni && kapsam === 'hepsi' && n.tekrar !== 'yok' && t === ilkTarih) veri.tarih = n.tarih;
      // Tek seferlik iş için geçmiş saat: bildirim gelemez, kullanıcıya sor
      if (tekrar === 'yok' && veri.saat && M.saatMs(t, veri.saat) <= Date.now()) {
        saatNot.replaceChildren(h('span', { style: { color: 'var(--kirmizi, #d33)', fontWeight: 700 } }, 'Bu saat geçti, bildirim gelemez. Saati değiştir ya da yarına al. '),
          h('button', { type: 'button', class: 'secim acik', style: { marginTop: '6px' }, onclick: () => { gunSecim = 'yarin'; yenile(); } }, 'Yarına al'));
        saatGirdi.classList.add('hata'); return;
      }
      tabakaKapat();
      degistir(() => {
        if (yeni) v.notlar.push({ id: M.kimlik('n'), ...veri, aciklama: '', istisna: [], hatirlat: true });
        else if (kapsam === 'bu') {
          n.istisna = [...(n.istisna || []), tarih];
          v.notlar.push({ id: M.kimlik('n'), ...veri, aciklama: n.aciklama || '', tekrar: 'yok', istisna: [], hatirlat: true });
        } else Object.assign(n, veri);
      }, yeni ? `Eklendi ✓ ${gunAdi(t)}${veri.saat ? ` ${veri.saat}'de hatırlatacağım ⏰` : t === b && M.saatMs(b, v.ayar.ogle) <= Date.now() ? ' · bugünün hatırlatması geçti, listede duruyor' : ''}` : 'Güncellendi');
      secGun = veri.tarih; ayKay = ayFarki(veri.tarih);
    };
    const tekrarliDuzenleme = !yeni && n.tekrar !== 'yok';
    tabaka([
      h('h2', {}, yeni ? 'Yeni ekle' : 'Düzenle'),
      h('div', { style: { height: '14px' } }),
      alan(1, 'Ne yapacaksın?', baslik),
      alan(2, 'Hangi gün?', gunler, h('div', { style: { marginTop: '8px' } }, tarihGirdi)),
      alan(3, 'Kaçta hatırlatayım?', saatler, h('div', { style: { marginTop: '8px' } }, saatGirdi), oncedenler, saatNot),
      alan(4, 'Tekrar etsin mi?', tekrarlar),
      tekrarliDuzenleme
        ? h('div', { class: 'dugme-sira' }, h('button', { class: 'dugme sade', type: 'button', onclick: () => kaydetNot('bu') }, 'Sadece bu gün'), h('button', { class: 'dugme', type: 'button', onclick: () => kaydetNot('hepsi') }, 'Hepsini değiştir'))
        : h('button', { class: 'dugme tam buyuk-dugme', type: 'button', onclick: () => kaydetNot('hepsi') }, yeni ? 'Kaydet' : 'Güncelle'),
    ]);
    yenile();
    if (yeni) setTimeout(() => baslik.focus(), 320);
  }

  // =====================================================================
  // PLANIM
  // =====================================================================
  function planCiz(kok) {
    const b = bugun();
    const bugunNo = M.haftaGunu(b);
    const sayfa = h('div', { class: 'sayfa' });
    sayfa.append(ustBaslik(null, 'Planım', { geri: true }));
    if (v.ara) sayfa.append(araSeridi());
    if (!v.planlar.length) {
      sayfa.append(h('div', { class: 'kart bos' }, h('div', { class: 'buyuk' }, '🧭'), h('h3', {}, 'İlk planını kur'),
        h('p', {}, 'Spor, kitap, dil, ders… Hangi günler ve kaç dakika olacağını sen seç.'),
        h('button', { class: 'dugme', type: 'button', style: { marginTop: '16px' }, onclick: () => planFormu(null) }, '＋ Plan kur')));
    }
    for (const p of v.planlar) {
      const kota = M.haftaKota(v, p, b);
      const top = kota.reduce((a, k) => a + k.hedef, 0), yap = kota.reduce((a, k) => a + k.yapilan, 0);
      const aylik = p.gorevler.filter((x) => x.aylikSinir).map((g) => { const s = M.aylikSayac(v, p, g, b); return `${g.ad} bu ay ${s.kullanilan} / ${s.sinir}`; });
      const il = M.planIlerleme(p, b);
      const pSeri = M.planSeri(v, p, b);
      sayfa.append(h('div', { class: `plan-buyuk${p.aktif ? '' : ' durdu'}`, '--renk': p.renk },
        h('div', { class: 'pb-ust' }, h('span', { class: 'pb-simge' }, p.simge), h('div', { style: { flex: 1 } }, h('b', {}, p.ad),
          h('small', {}, p.aktif ? `Bu hafta ${String(yap).replace('.', ',')} / ${top}` : 'Durduruldu', ...aylik.map((x) => [h('br'), x]))),
          p.aktif && pSeri ? h('span', { class: 'pb-seri' }, `🔥 ${pSeri}`) : null),
        il ? h('div', { class: 'pb-ilerleme' }, h('div', { class: 'pb-cubuk' }, h('i', { style: { width: `${(il.gun / il.toplam) * 100}%` } })),
          h('small', {}, il.bitti ? `🏁 Bitti · ${il.toplam} gün` : `${il.gun}. gün / ${il.toplam} · ${kisaTarih(p.bitis)} tarihinde biter`)) : null));
      const tablo = h('div', { class: 'hafta-tablo' });
      for (let i = 0; i < 7; i++) {
        const gs = p.gorevler.filter((g) => g.gunler.includes(i));
        tablo.append(h('div', { class: `ht-satir${i === bugunNo ? ' bugun' : ''}` }, h('b', {}, M.GUNLER[i]),
          h('span', {}, gs.length ? gs.map((g) => `${g.ad}${g.dk ? ' · ' + g.dk + ' dk' : ''}${g.saat ? ' · ⏰' + M.gorevSaatleri(g).join(', ') : ''}${g.tekrarDk ? ' 🔁' : ''}`).join(' · ') : 'Dinlenme 😌')));
      }
      sayfa.append(h('div', { class: 'bolum-ad', style: { margin: '18px 4px 8px' } }, 'HAFTALIK PROGRAM'), tablo,
        h('button', { class: 'duzenle-dugme', type: 'button', onclick: () => planFormu(p) }, '✏️ Programı değiştir'));
    }
    if (v.planlar.length) sayfa.append(h('button', { class: 'dugme sade tam', type: 'button', style: { marginTop: '22px' }, onclick: () => planFormu(null) }, '＋ Yeni plan ekle'));
    sayfa.append(h('button', { class: 'dugme sade tam', type: 'button', style: { marginTop: '10px' }, onclick: araFormu }, v.ara ? '⏸️ Arayı düzenle' : '⏸️ Ara ver (hastalık, tatil)'));
    kok.append(sayfa);
  }

  const RENKLER = ['#3b6cf6', '#7c5cff', '#e0559b', '#ef6b3a', '#e3a008', '#1c9a5e', '#0ea5a5', '#64748b'];
  const SIMGELER = ['🇬🇧', '📚', '🏃', '🏋️', '🧘', '📖', '🕌', '✍️', '🎸', '🧮', '💧', '🥗', '😴', '🧹', '💻', '⭐'];

  const SABLONLAR = [
    { ad: 'Kitap okuma', simge: '📚', renk: '#e0559b', gorevler: [{ ad: 'Kitap oku', dk: 20, gunler: [0, 1, 2, 3, 4, 5, 6], saat: '21:30', aciklama: 'Her gün en az 20 sayfa ya da 20 dakika.' }] },
    { ad: 'Spor', simge: '🏃', renk: '#ef6b3a', gorevler: [{ ad: 'Yürüyüş / koşu', dk: 30, gunler: [0, 2, 4], saat: '18:30', aciklama: 'Isınarak başla, yavaşlayarak bitir.' }] },
    { ad: 'Su içme', simge: '💧', renk: '#0ea5a5', gorevler: [{ ad: 'Sabah 2 bardak su', dk: 0, gunler: [0, 1, 2, 3, 4, 5, 6], saat: '08:00' }, { ad: 'Öğleden sonra 2 bardak su', dk: 0, gunler: [0, 1, 2, 3, 4, 5, 6], saat: '15:00' }] },
    { ad: 'Ders çalışma', simge: '📖', renk: '#3b6cf6', gorevler: [{ ad: 'Ders çalış', dk: 45, gunler: [0, 1, 2, 3, 4], saat: '19:00', aciklama: '25 dk çalış, 5 dk mola.' }] },
  ];
  const GUN_HAZIR = [['Her gün', [0, 1, 2, 3, 4, 5, 6]], ['Hafta içi', [0, 1, 2, 3, 4]], ['Hafta sonu', [5, 6]]];
  const DK_HAZIR = [10, 15, 20, 30, 45, 60];

  /** Plan kurma / düzenleme: numaralı sorular, hazır düğmeler, işe saat, plana bitiş tarihi. */
  function planFormu(p, ilk) {
    const yeni = !p;
    const taslak = ilk ? JSON.parse(JSON.stringify(ilk)) : p ? JSON.parse(JSON.stringify(p))
      : { ad: '', simge: '⭐', renk: RENKLER[1], bitis: null, gorevler: [{ ad: '', dk: 20, gunler: [], saat: null, aciklama: '' }] };
    const b = bugun();
    let sureSecim = !taslak.bitis ? 'yok' : 'tarih';
    const ad = h('input', { class: 'girdi buyuk-girdi', placeholder: 'Örn. Sabah sporu', value: taslak.ad, maxlength: 40, oninput: (e) => { taslak.ad = e.target.value; ad.classList.remove('hata'); } });
    const renkler = h('div', { class: 'renkler' });
    const simgeler = h('div', { class: 'simgeler' });
    const gorevKutu = h('div', {});
    const sureKutu = h('div', {});
    const cip = (secili, yazi, fn) => h('button', { type: 'button', class: `secim${secili ? ' acik' : ''}`, onclick: () => { fn(); yenile(); } }, yazi);
    const altSoru = (yazi) => h('div', { class: 'alt-soru' }, yazi);
    const yenile = () => {
      renkler.replaceChildren(...RENKLER.map((r) => h('button', { type: 'button', class: `renk-sec${taslak.renk === r ? ' acik' : ''}`, '--renk': r, 'aria-label': 'Renk', onclick: () => { taslak.renk = r; yenile(); } })));
      simgeler.replaceChildren(...SIMGELER.map((x) => h('button', { type: 'button', class: `simge-sec${taslak.simge === x ? ' acik' : ''}`, onclick: () => { taslak.simge = x; yenile(); } }, x)));
      gorevKutu.replaceChildren(...taslak.gorevler.map((g, i) => {
        const gAd = h('input', { class: 'girdi', placeholder: 'Ne yapacaksın? (örn. 30 dk koşu)', value: g.ad, maxlength: 50, oninput: (e) => { g.ad = e.target.value; } });
        const ayniMi = (a, c) => a.length === c.length && a.every((x) => c.includes(x));
        const gunHazir = h('div', { class: 'secimler' }, ...GUN_HAZIR.map(([y, gs]) => cip(ayniMi(g.gunler, gs), y, () => { g.gunler = [...gs]; })));
        const gunler = h('div', { class: 'gunler' }, ...M.KISA.map((k, j) => cip(g.gunler.includes(j), k, () => { g.gunler = g.gunler.includes(j) ? g.gunler.filter((x) => x !== j) : [...g.gunler, j].sort(); })));
        const dkOzel = h('input', { class: 'girdi dk-ozel', type: 'text', inputmode: 'numeric', maxlength: 3, placeholder: 'başka', value: g.dk && !DK_HAZIR.includes(g.dk) ? g.dk : '', oninput: (e) => { e.target.value = e.target.value.replace(/\D/g, ''); g.dk = +e.target.value || 0; } });
        dkOzel.addEventListener('change', yenile);
        const dkler = h('div', { class: 'secimler' }, ...DK_HAZIR.map((d) => cip(g.dk === d, `${d} dk`, () => { g.dk = d; })), dkOzel);
        const saat = saatKutusu(g.saat || '08:00', (d) => { g.saat = d; }, { canli: true });
        const saatler = h('div', { class: 'secimler' }, cip(!g.saat, 'Saat yok', () => { g.saat = null; g.ekSaatler = []; g.tekrarDk = 0; }), cip(!!g.saat, '🕒 Saat yaz', () => { g.saat = g.saat || '08:00'; }));
        g.ekSaatler = g.ekSaatler || [];
        const ekSaatKutu = h('div', {}, ...g.ekSaatler.map((es, j) => h('div', { class: 'ek-saat' },
          saatKutusu(es, (d) => { g.ekSaatler[j] = d; }, { canli: true }),
          h('button', { type: 'button', class: 'sil', 'aria-label': 'Bu saati sil', onclick: () => { g.ekSaatler.splice(j, 1); yenile(); } }, ikon('sil', 18)))),
          g.ekSaatler.length < 5 ? h('button', { type: 'button', class: 'dugme ikincil', style: { marginTop: '8px' }, onclick: () => {
            const [a, b] = (g.ekSaatler[g.ekSaatler.length - 1] || g.saat).split(':');
            g.ekSaatler.push(`${String(Math.min(+a + 1, 23)).padStart(2, '0')}:${b}`); yenile(); } }, '＋ Bir saat daha') : null);
        const tekrarlar = h('div', { class: 'secimler' }, ...[[0, 'Hayır'], [30, '30 dk sonra'], [60, '1 saat sonra'], [120, '2 saat sonra']]
          .map(([dk, y]) => cip((+g.tekrarDk || 0) === dk, y, () => { g.tekrarDk = dk; })));
        const acik = h('textarea', { class: 'girdi', placeholder: 'Nasıl yapacaksın? (isteğe bağlı)', maxlength: 300, oninput: (e) => { g.aciklama = e.target.value; } }, g.aciklama || '');
        const sinir = h('input', { class: 'girdi', type: 'number', min: 1, max: 60, placeholder: 'Yok', value: g.aylikSinir || '', oninput: (e) => { g.aylikSinir = +e.target.value || undefined; } });
        const kisaDug = h('button', { type: 'button', class: `dug${g.kisalmaz ? ' acik' : ''}`, onclick: () => { g.kisalmaz = !g.kisalmaz; yenile(); } });
        return h('div', { class: 'gorev-kutu' },
          h('div', { class: 'ust-sira' }, h('span', { class: 'is-no' }, i + 1), gAd,
            taslak.gorevler.length > 1 ? h('button', { type: 'button', class: 'sil', 'aria-label': 'İşi sil', onclick: () => { taslak.gorevler.splice(i, 1); yenile(); } }, ikon('sil', 18)) : null),
          altSoru('Hangi günler?'), gunHazir, h('div', { style: { height: '8px' } }), gunler,
          altSoru('Kaç dakika?'), dkler,
          altSoru('Kaçta hatırlatayım?'), saatler, g.saat ? h('div', { style: { marginTop: '8px' } }, saat, ekSaatKutu) : null,
          h('p', { class: 'soluk kucuk', style: { margin: '6px 2px 0' } }, g.saat ? 'O günlerde bu saatlerde bildirim gelir. Önceden haber istersen daha erken bir saat ekle.' : `Saat yoksa ${v.ayar.ogle}'deki günlük hatırlatmada gelir.`),
          g.saat ? altSoru('Yapmazsam tekrar hatırlatsın mı?') : null, g.saat ? tekrarlar : null,
          g.saat && g.tekrarDk > 0 ? h('p', { class: 'soluk kucuk', style: { margin: '6px 2px 0' } }, 'Son saatten sonra en çok 3 kez tekrar gelir. "Yaptım" deyince susar.') : null,
          h('details', { class: 'ayrinti' }, h('summary', {}, 'Ayrıntılar'),
            h('div', { style: { marginTop: '10px' } }, acik,
              h('div', { class: 'alan', style: { marginTop: '12px' } }, h('label', {}, 'Aylık sınır (örn. ayda 12 canlı ders)'), sinir),
              h('div', { class: 'anahtar' }, h('span', { class: 'yazi' }, h('b', {}, 'Kısaltılamaz'), h('span', {}, '"Kısa yaptım (5 dk)" seçeneği çıkmasın')), kisaDug))));
      }));
      const bas = yeni ? b : p.baslangic;
      const tarihGirdi = h('input', { class: 'girdi', type: 'date', min: b, value: taslak.bitis || M.gunEkle(bas, 29), onchange: (e) => { taslak.bitis = e.target.value || null; yenile(); } });
      const gunSay = (n) => M.gunEkle(bas, n - 1);
      sureKutu.replaceChildren(
        h('div', { class: 'secimler' },
          cip(sureSecim === 'yok', 'Süresiz', () => { sureSecim = 'yok'; taslak.bitis = null; }),
          ...[30, 60, 90].map((n) => cip(sureSecim === 'tarih' && taslak.bitis === gunSay(n), `${n} gün`, () => { sureSecim = 'tarih'; taslak.bitis = gunSay(n); })),
          cip(sureSecim === 'tarih' && ![30, 60, 90].some((n) => taslak.bitis === gunSay(n)), '📅 Tarih seç', () => { sureSecim = 'tarih'; taslak.bitis = taslak.bitis || gunSay(30); setTimeout(() => { try { tarihGirdi.showPicker(); } catch (e) { tarihGirdi.focus(); } }, 60); })),
        ...(sureSecim === 'tarih' ? [h('div', { style: { marginTop: '8px' } }, tarihGirdi)] : []),
        h('p', { class: 'soluk kucuk', style: { margin: '6px 2px 0' } }, taslak.bitis ? `${kisaTarih(taslak.bitis)} günü biter (${M.gunFarki(bas, taslak.bitis) + 1} gün). Planım'da ilerlemeni görürsün.` : 'Sen durdurana kadar devam eder.'));
    };
    yenile();
    const kaydetPlan = () => {
      taslak.ad = ad.value.trim();
      const eksik = taslak.gorevler.find((g) => g.ad.trim() && !g.gunler.length);
      taslak.gorevler = taslak.gorevler.filter((g) => g.ad.trim() && g.gunler.length).map((g) => ({ ...g, ad: g.ad.trim() }));
      if (!taslak.ad) { ad.focus(); ad.classList.add('hata'); yudum('Önce planına bir ad ver'); return; }
      if (eksik) { yudum(`"${eksik.ad.trim()}" için gün seç`); return; }
      if (!taslak.gorevler.length) { yudum('En az bir iş yaz ve gün seç'); return; }
      tabakaKapat();
      let kurulan = null;
      degistir(() => { if (yeni) kurulan = M.planEkle(v, taslak, b); else M.planGuncelle(v, p.id, taslak, b); }, yeni ? `${taslak.simge} ${taslak.ad} planı hazır!` : 'Plan güncellendi');
      if (kurulan && !M.gunIsleri(v, b).some((o) => o.planId === kurulan.id)) setTimeout(() => bugunSor(kurulan), 350);
    };
    const soru = (no, yazi, ...ic) => h('div', { class: 'alan' }, h('div', { class: 'soru' }, h('i', {}, no), yazi), ...ic);
    tabaka([
      h('h2', {}, yeni ? 'Yeni plan' : 'Planı düzenle'),
      yeni && !ilk ? h('div', { class: 'sablonlar' }, h('div', { class: 'alt-soru', style: { marginTop: 0 } }, 'Hazır planla başla'),
        h('div', { class: 'sablon-sira' }, ...SABLONLAR.map((x) => h('button', { type: 'button', class: 'sablon', '--renk': x.renk, onclick: () => planFormu(null, x) }, h('span', {}, x.simge), x.ad)))) : null,
      h('div', { style: { height: '10px' } }),
      soru(1, 'Planın adı ne?', ad, h('div', { class: 'alt-soru' }, 'Simge'), simgeler, h('div', { class: 'alt-soru' }, 'Renk'), renkler),
      soru(2, 'Neler yapacaksın?', gorevKutu,
        h('button', { class: 'dugme ikincil tam', type: 'button', onclick: () => { taslak.gorevler.push({ ad: '', dk: 20, gunler: [], saat: null, aciklama: '' }); yenile(); } }, '＋ Bir iş daha ekle')),
      soru(3, 'Ne kadar sürsün?', sureKutu),
      h('button', { class: 'dugme tam buyuk-dugme', type: 'button', onclick: kaydetPlan }, yeni ? 'Planı kur' : 'Kaydet'),
      !yeni ? h('div', { class: 'dugme-sira' },
        h('button', { class: 'dugme sade', type: 'button', onclick: () => { tabakaKapat(); degistir(() => { if (p.aktif) M.planDurdur(v, p, bugun()); else M.planBaslat(v, p, bugun()); }, p.aktif ? 'Plan durduruldu' : 'Plan yeniden başladı'); } }, p.aktif ? '⏸️ Durdur' : '▶️ Başlat'),
        h('button', { class: 'dugme tehlike', type: 'button', onclick: () => planSil(p) }, 'Sil')) : null,
    ]);
  }
  /** Yeni planın bugün işi yoksa: bugün de başlayalım mı? */
  function bugunSor(p) {
    const ilkGun = (() => { for (let i = 1; i <= 7; i++) { const d = M.gunEkle(bugun(), i); if (M.gunIsleri(v, d).some((o) => o.planId === p.id)) return d; } return null; })();
    tabaka([
      h('h2', {}, `${p.simge} Bugün de başlayalım mı?`),
      h('p', { class: 'aciklama' }, `Bugün bu planın günü değil.${ilkGun ? ` İlk günü ${gunAdi(ilkGun)}.` : ''} İstersen bugün de yaparsın, bugünün listesine eklerim.`),
      h('button', { class: 'dugme tam', type: 'button', onclick: () => { tabakaKapat(); degistir(() => M.bugunBaslat(v, p.id, bugun()), 'Bugünün listesine eklendi ☀️'); } }, 'Evet, bugün başlayalım'),
      h('button', { class: 'dugme sade tam', type: 'button', style: { marginTop: '10px' }, onclick: () => tabakaKapat() }, ilkGun ? `Hayır, ${gunAdi(ilkGun)} başlasın` : 'Hayır'),
    ]);
  }

  function planSil(p) {
    tabaka([h('h2', {}, `${p.ad} silinsin mi?`), h('p', { class: 'aciklama' }, 'Planın ve geçmiş işaretlerin silinir. Hemen ardından "Geri al" ile geri getirebilirsin.'),
      h('button', { class: 'dugme tehlike tam', type: 'button', onclick: () => { tabakaKapat(); degistir(() => { v.planlar = v.planlar.filter((x) => x.id !== p.id); for (const k of Object.keys(v.ornekler)) if (v.ornekler[k].planId === p.id) delete v.ornekler[k]; }, 'Plan silindi'); } }, 'Evet, sil'),
      h('button', { class: 'dugme sade tam', type: 'button', style: { marginTop: '10px' }, onclick: () => tabakaKapat() }, 'Vazgeç')]);
  }

  // =====================================================================
  // AYARLAR
  // =====================================================================
  function ayarlarCiz(kok) {
    const sayfa = h('div', { class: 'sayfa' });
    sayfa.append(ustBaslik('Ayarlar', 'iPlan ve sen', { geri: true, cark: false }));

    const panel = h('div', {});
    const yenilePanel = () => panel.replaceChildren(izinPaneli(yenilePanel));
    yenilePanel();
    window.iplanIzinYenile = yenilePanel;
    sayfa.append(h('div', { class: 'kart-baslik' }, h('h2', {}, 'Bildirimler')), h('div', { class: 'kart' }, panel));

    const saatSatiri = (simge, ad, alt, anahtar) => h('div', { class: 'satir' }, h('span', { class: 'ikon' }, simge), h('span', { class: 'yazi' }, h('b', {}, ad), h('span', {}, alt)),
      saatKutusu(v.ayar[anahtar], (d) => { if (d !== v.ayar[anahtar]) degistir(() => { v.ayar[anahtar] = d; }, 'Saat kaydedildi', false); }, { kucuk: true }));
    const sayiSecim = (degerler, anahtar, ek) => h('div', { class: 'secimler' }, ...degerler.map((d) => h('button', { type: 'button', class: `secim${v.ayar[anahtar] === d ? ' acik' : ''}`, onclick: () => degistir(() => { v.ayar[anahtar] = d; }) }, `${d}${ek}`)));
    const ozetDug = h('button', { type: 'button', class: `dug${v.ayar.ozet ? ' acik' : ''}`, onclick: () => degistir(() => { v.ayar.ozet = !v.ayar.ozet; }) });
    sayfa.append(h('div', { class: 'kart-baslik' }, h('h2', {}, 'Hatırlatma saatleri')),
      h('div', { class: 'kart' },
        saatSatiri('☀️', 'Gün içi', 'Günün işleri ve notları', 'ogle'),
        saatSatiri('🌙', 'Akşam', '"Yaptın mı?" sorusu', 'aksam'),
        h('div', { class: 'satir', style: { display: 'block' } }, h('div', { class: 'yazi', style: { marginBottom: '10px' } }, h('b', {}, '🏠 Eve geldim'), h('span', {}, ' · kaç dakika sonra hatırlatayım?')), sayiSecim([15, 30, 45, 60], 'eveDk', ' dk')),
        h('div', { class: 'satir', style: { display: 'block' } }, h('div', { class: 'yazi', style: { marginBottom: '10px' } }, h('b', {}, '📦 Günlük iş sınırı'), h('span', {}, ' · bir güne en fazla kaç iş')), sayiSecim([2, 3, 4, 5], 'gunlukSinir', ' iş')),
        h('div', { class: 'anahtar', style: { borderTop: '1px solid var(--cizgi)' } }, h('span', { class: 'yazi' }, h('b', {}, '📊 Pazar akşamı haftalık özet'), h('span', {}, 'Saat 20:00\'de')), ozetDug)));

    const adGirdi = h('input', { class: 'girdi', value: v.ad, maxlength: 30, placeholder: 'Adın', onchange: (e) => degistir(() => { v.ad = e.target.value.trim(); }, 'Kaydedildi', false) });
    sayfa.append(h('div', { class: 'kart-baslik' }, h('h2', {}, 'Genel')),
      h('div', { class: 'kart' },
        h('div', { class: 'alan', style: { marginBottom: '6px' } }, h('label', {}, 'Adın'), adGirdi),
        h('button', { class: 'satir', type: 'button', onclick: araFormu }, h('span', { class: 'ikon' }, '⏸️'), h('span', { class: 'yazi' }, h('b', {}, 'Ara ver'), h('span', {}, v.ara ? 'Şu an ara veriyorsun' : 'Hastalık, tatil')), ikon('sag', 18)),
        h('button', { class: 'satir', type: 'button', onclick: yedekAl }, h('span', { class: 'ikon' }, '💾'), h('span', { class: 'yazi' }, h('b', {}, 'Yedek al'), h('span', {}, 'Telefon değişirse verilerin kaybolmasın')), ikon('sag', 18)),
        h('label', { class: 'satir', style: { cursor: 'pointer' } }, h('span', { class: 'ikon' }, '📥'), h('span', { class: 'yazi' }, h('b', {}, 'Yedeği geri yükle'), h('span', {}, 'Daha önce aldığın yedek dosyasını seç')), ikon('sag', 18),
          h('input', { type: 'file', accept: 'application/json,.json,*/*', class: 'gizli', onchange: yedekYukle }))));

    const kod = K.surumKodu();
    sayfa.append(h('div', { class: 'kart-baslik' }, h('h2', {}, 'Uygulama')),
      h('div', { class: 'kart' },
        h('div', { class: 'satir' }, h('span', { class: 'ikon' }, '📱'), h('span', { class: 'yazi' }, h('b', {}, 'iPlan'), h('span', {}, K.telefon ? `Sürüm 1.${kod}${K.arayuzSurumu() ? ' · ' + K.arayuzSurumu().slice(0, 6) : ''}${yapi.oe ? ' · Open English' : ''}` : 'Tarayıcı önizlemesi')),
          yeniSurum ? h('button', { class: 'dugme', type: 'button', style: { minHeight: '40px', padding: '0 14px' }, onclick: indir }, 'Güncelle') : h('span', { class: 'durum iyi' }, 'Güncel')),
        h('div', { class: 'satir', style: { cursor: 'pointer' }, onclick: sorunBildir }, h('span', { class: 'ikon' }, '💬'), h('span', { class: 'yazi' }, h('b', {}, 'Sorun bildir'), h('span', {}, 'WhatsApp\'ta hazır mesaj açılır, kime göndereceğini sen seçersin'))),
        h('p', { class: 'soluk kucuk', style: { marginTop: '8px' } }, 'Verilerin bu telefonda durur. Yalnız Verki\'ye sorduğunda, cevap için planlarının özeti yapay zekâ servisine gider.')));
    kok.append(sayfa);
  }

  function sorunBildir() {
    const metin = `iPlan sorunu: (buraya ne olduğunu yaz)\n\n— Sürüm 1.${K.surumKodu()}${K.arayuzSurumu() ? ' · ekran ' + K.arayuzSurumu().slice(0, 6) : ''}${yapi.oe ? ' · OE' : ''} · ${bugun()}`;
    K.disAc('https://wa.me/?text=' + encodeURIComponent(metin));
  }
  function yedekAl() {
    K.paylas(`iplan-yedek-${bugun()}.json`, JSON.stringify(v, null, 1));
    degistir(() => { v.sonYedek = bugun(); }, 'Yedek hazır. Kendine WhatsApp\'tan ya da Drive\'a gönder.', false);
  }
  function yedekYukle(e, dogrudan) {
    const f = e.target.files && e.target.files[0];
    if (!f) { if (dogrudan) veriOkunamadi(); return; }
    f.text().then((s) => {
      let y;
      try { y = JSON.parse(s); } catch (x) { yudum('Bu dosya bir iPlan yedeği değil'); return; }
      if (!y || !Array.isArray(y.planlar) || !y.ayar) { yudum('Bu dosya bir iPlan yedeği değil'); if (dogrudan) veriOkunamadi(); return; }
      const yukle = () => {
        const eski = v;
        try {
          const bos = M.yeniVeri(bugun());
          v = { ...bos, ...y, ayar: { ...bos.ayar, ...y.ayar }, kurulum: true };
          for (const g of [M.oeBol, M.uniteGunEkle, M.unitePazar, M.gunDonumu]) g(v, bugun());
        } catch (x) { console.error(x); v = eski; yudum('Yedek açılamadı, verilerine dokunmadım'); return false; }
        return true;
      };
      if (dogrudan) { if (yukle()) { kaydet(); tazele(); yudum('Yedek yüklendi ✓'); } else veriOkunamadi(); return; }
      tabaka([h('h2', {}, 'Yedek yüklensin mi?'), h('p', { class: 'aciklama' }, `${y.planlar.length} plan ve ${(y.notlar || []).length} not var. Şu anki verilerin yerine geçer.`),
        h('button', { class: 'dugme tam', type: 'button', onclick: () => { tabakaKapat(); const once = JSON.stringify(v); if (yukle()) degistirSonra(once, 'Yedek yüklendi'); } }, 'Evet, yükle'),
        h('button', { class: 'dugme sade tam', type: 'button', style: { marginTop: '10px' }, onclick: () => tabakaKapat() }, 'Vazgeç')]);
    });
    e.target.value = '';
  }

  // =====================================================================
  // VERKİ (yapay zekâ asistanı)
  // =====================================================================
  const VERKI_ADRES = 'https://gdvkpezwxlyhlueihiqv.supabase.co/functions/v1/iplan-verki';
  const VERKI_ANAHTAR = 'sb_publishable_BR84w6rXInIsB82M6psoWg_GlTH8dGi';
  const VERKI_ORNEK = ['Yarın saat 3\'te dişçi randevum var', 'Bugün ne yapmam lazım?', 'Jenny\'yi cumartesiye al, 10 dakika olsun', '2 gün hastayım, ara ver'];
  let verkiBekliyor = false;
  let verkiTaslak = '';

  /** Verki'ye gönderilen özet: son 3 gün, önümüzdeki 2 hafta, bekleyenler, plan. */
  function verkiOzeti() {
    const d = bugun();
    const gunler = [];
    for (let i = -3; i <= 14; i++) {
      const g = M.gunEkle(d, i);
      const isler = gunListesi(g).map((x) => ({
        id: x.anahtar, ad: x.tur === 'is' ? M.isAdi(v, x.o) : x.n.baslik, tur: x.tur === 'is' ? 'plan işi' : 'hatırlatma',
        saat: x.saat || undefined, durum: x.durum, onceden: x.tur === 'not' ? x.n.onceden : undefined, // tekrar bilgisi hatirlatmalar'da bir kez durur
      }));
      if (isler.length || i === 0) gunler.push({ tarih: g, gun: M.GUNLER[M.haftaGunu(g)], ...(i === 0 ? { bugun: true } : {}), isler });
    }
    const hp = M.haftaPuani(v, d);
    return {
      hitap: hitap(),
      bugun: d, bugunGun: M.GUNLER[M.haftaGunu(d)], saat: M.saatStr(Date.now()),
      gunler,
      bekleyenler: M.kalanlar(v).map((o) => ({ id: o.id, ad: M.isAdi(v, o), aslindaTarih: o.asil })),
      planlar: v.planlar.map((pl) => ({ id: pl.id, ad: pl.ad, simge: pl.simge, aktif: pl.aktif, baslangic: pl.baslangic, bitis: pl.bitis || undefined, gorevler: pl.gorevler.map((g) => ({ id: g.id, ad: g.ad, dk: g.dk, saat: g.saat || undefined, ekSaatler: g.ekSaatler, tekrarDk: g.tekrarDk, gunler: (g.gunler || []).map((i) => GUN_KISA[i]) })) })),
      ayarlar: { ogle: v.ayar.ogle, aksam: v.ayar.aksam, eveDk: v.ayar.eveDk, gunlukSinir: v.ayar.gunlukSinir, ozet: v.ayar.ozet ? 'acik' : 'kapali' },
      eveGeldiBugun: !!(v.eve && v.eve.tarih === d),
      hatirlatmalar: v.notlar.filter((n) => n.tekrar !== 'yok' || n.tarih >= M.gunEkle(d, 15)).slice(0, 40).map((n) => ({ id: n.id, ad: n.baslik, ilkTarih: n.tarih, saat: n.saat || undefined, tekrar: n.tekrar, onceden: n.onceden })),
      ekran,
      seri: M.seri(v, d), buHafta: { yapilanGun: hp.girdi, isGunu: hp.gun },
      ara: v.ara ? { neden: v.ara.neden, bitis: v.ara.bit } : null,
    };
  }

  // Hitap kurulumda yazılan addan; Open English sürümünde ad boşsa ya da Hoca'nın kendisiyse "Hocam"
  const hitap = () => { const ad = (v.ad || '').trim(); return yapi.oe && (!ad || /mehmetnur/i.test(ad)) ? 'Hocam' : ad; };
  /** Verki'nin önerdiği eylemdeki işi bulur. */
  function verkiBul(id) {
    for (let i = -14; i <= 40; i++) {
      const x = gunListesi(M.gunEkle(bugun(), i)).find((y) => y.anahtar === id);
      if (x) return x;
    }
    const o = M.ornek(v, id);
    return o && o.tarih == null ? { tur: 'is', o, d: bugun(), durum: o.durum, anahtar: o.id } : null;
  }
  const GUN_KISA = ['Pzt', 'Sal', 'Çar', 'Per', 'Cum', 'Cmt', 'Paz'];
  const TARIH_RE = /^\d{4}-\d{2}-\d{2}$/, SAAT_RE = /^([01]\d|2[0-3]):[0-5]\d$/;
  /** "n123|2026-12-05" ya da "n123" → hatırlatma ve günü. */
  function notBul(id) {
    const [nid, gun] = String(id || '').split('|');
    const n = v.notlar.find((x) => x.id === nid);
    return n ? { n, gun: TARIH_RE.test(gun || '') ? gun : null } : null;
  }
  /** Plan id'si ya da adıyla (yeni kurulanlar için) plan bulur. */
  function planBul(id, yeniler) {
    const k = String(id || '').trim().toLocaleLowerCase('tr');
    return M.plan(v, id) || yeniler[k] || v.planlar.find((p) => p.ad.toLocaleLowerCase('tr') === k) || (v.planlar.length === 1 && !k ? v.planlar[0] : null);
  }
  /** Silme/durdurma gibi geri dönüşü zor işlerde tahmin yok: plan açıkça bulunmalı. */
  function planBulKesin(id, yeniler) {
    const k = String(id || '').trim().toLocaleLowerCase('tr');
    if (!k) return null;
    return M.plan(v, id) || yeniler[k] || v.planlar.find((p) => p.ad.toLocaleLowerCase('tr') === k) || null;
  }
  const isAd = (x) => (x.tur === 'is' ? M.isAdi(v, x.o) : x.n.baslik);

  /** Verki'nin istediği tek bir işlemi uygular; yapılanı anlatan kısa satır döndürür (yapamazsa null). */
  function verkiUygula(e, yeniler) {
    switch (e.tur) {
      case 'ekle': {
        if (!e.baslik || !TARIH_RE.test(e.tarih)) return null;
        const saat = SAAT_RE.test(e.saat) ? e.saat : null;
        const tekrar = ['gun', 'hafta', 'ay'].includes(e.tekrar) ? e.tekrar : 'yok';
        const onceden = saat ? M.oncedenTemiz(e.onceden) : [];
        // Aynı gün aynı adla tek seferlik kayıt varsa ikinci randevu açma: erken saati önceden haber olarak ekle
        const ayni = tekrar === 'yok' && v.notlar.find((x) => x.tekrar === 'yok' && x.tarih === e.tarih && x.baslik.toLocaleLowerCase('tr') === e.baslik.toLocaleLowerCase('tr'));
        if (ayni) {
          if (saat && ayni.saat && saat < ayni.saat) onceden.push((M.saatMs(e.tarih, ayni.saat) - M.saatMs(e.tarih, saat)) / 60000);
          const eski = M.oncedenTemiz(ayni.onceden);
          ayni.onceden = M.oncedenTemiz([...eski, ...(ayni.saat ? onceden : [])]);
          if (!ayni.onceden.length) delete ayni.onceden;
          const yeniEk = (ayni.onceden || []).filter((m) => !eski.includes(m));
          return ['🔔', yeniEk.length ? `${ayni.baslik}: ayrıca ${yeniEk.map((m) => M.oncedenYazi(m) + ' önce').join(', ')} haber vereceğim (yeni kayıt açmadım)` : `${ayni.baslik} zaten var, ikinci kez eklemedim`];
        }
        v.notlar.push({ id: M.kimlik('n'), baslik: e.baslik, tarih: e.tarih, saat, tekrar, ...(onceden.length ? { onceden } : {}), aciklama: '', istisna: [], hatirlat: true });
        return ['➕', `${e.baslik} · ${gunAdi(e.tarih)}${saat ? ' ' + saat : ''}${tekrar !== 'yok' ? ' · ' + TEKRAR_AD[tekrar] : ''}${onceden.length ? ' · 🔔 ' + onceden.map((m) => M.oncedenYazi(m) + ' önce').join(', ') : ''}`];
      }
      case 'notDegistir': {
        const b = notBul(e.id); if (!b) return null;
        const n = b.n;
        if (e.baslik) n.baslik = e.baslik;
        if (TARIH_RE.test(e.tarih)) n.tarih = e.tarih;
        if (e.saat === 'yok') n.saat = null; else if (SAAT_RE.test(e.saat)) n.saat = e.saat;
        if (['yok', 'gun', 'hafta', 'ay'].includes(e.tekrar)) n.tekrar = e.tekrar;
        if (Array.isArray(e.onceden) && e.onceden.length) { const o = e.onceden.includes(0) ? [] : M.oncedenTemiz(e.onceden); if (o.length) n.onceden = o; else delete n.onceden; }
        if (!n.saat) delete n.onceden;
        return ['✏️', `${n.baslik} · ${gunAdi(n.tarih)}${n.saat ? ' ' + n.saat : ''}${n.tekrar !== 'yok' ? ' · ' + TEKRAR_AD[n.tekrar] : ''}${n.onceden ? ' · 🔔 ' + n.onceden.map((m) => M.oncedenYazi(m) + ' önce').join(', ') : ''}`];
      }
      case 'sil': {
        const b = notBul(e.id);
        if (b) {
          if (e.kapsam === 'sadeceBuGun' && b.n.tekrar !== 'yok') {
            if (!b.gun) return null; // hangi gün belli değilse bütün tekrarları silme
            b.n.istisna = [...(b.n.istisna || []), b.gun]; return ['🗑️', `${b.n.baslik} · sadece ${gunAdi(b.gun)}`];
          }
          v.notlar = v.notlar.filter((x) => x !== b.n);
          for (const k of Object.keys(v.notBitti)) if (k.startsWith(b.n.id + '|')) delete v.notBitti[k];
          return ['🗑️', `${b.n.baslik} silindi`];
        }
        const x = verkiBul(e.id); if (!x || x.tur !== 'is') return null;
        M.birak(v, x.o.id);
        return ['🗑️', `${isAd(x)} · ${gunAdi(x.d)} bırakıldı`];
      }
      case 'aktar': {
        if (!TARIH_RE.test(e.hedef)) return null;
        const x = verkiBul(e.id); if (!x) return null;
        if (x.tur === 'is') M.tasi(v, x.o.id, e.hedef); else notTasi(x.n, x.d, e.hedef);
        return ['➡️', `${isAd(x)} → ${gunAdi(e.hedef)}`];
      }
      case 'isaretle': {
        const x = verkiBul(e.id); if (!x || !['yapildi', 'kisa', 'yapilmadi', 'bekliyor'].includes(e.durum)) return null;
        if (x.tur === 'is') M.isaretle(v, x.o.id, e.durum, bugun());
        else { const k = `${x.n.id}|${x.d}`; if (e.durum === 'bekliyor') delete v.notBitti[k]; else v.notBitti[k] = e.durum === 'yapilmadi' ? 'atla' : true; }
        return [{ yapildi: '✅', kisa: '🌤️', yapilmadi: '✕', bekliyor: '↩️' }[e.durum], `${isAd(x)} · ${{ yapildi: 'yapıldı', kisa: 'kısa yapıldı', yapilmadi: 'yapılmadı', bekliyor: 'işaret kaldırıldı' }[e.durum]}`];
      }
      case 'plan': {
        if (e.islem === 'yeni') {
          if (!e.ad) return null;
          const p = M.planEkle(v, { ad: e.ad.slice(0, 40), simge: [...(e.simge || '⭐')].slice(0, 2).join(''), renk: RENKLER[v.planlar.length % RENKLER.length], bitis: TARIH_RE.test(e.bitis) && e.bitis >= bugun() ? e.bitis : null, gorevler: [] }, bugun());
          yeniler[e.ad.toLocaleLowerCase('tr')] = p;
          return ['⭐', `Yeni plan: ${p.simge} ${p.ad}${p.bitis ? ' · ' + kisaTarih(p.bitis) + ' tarihine kadar' : ''}`];
        }
        const p = (e.islem === 'sil' || e.islem === 'durdur' ? planBulKesin : planBul)(e.planId, yeniler); if (!p) return null;
        if (e.islem === 'sil') {
          v.planlar = v.planlar.filter((x) => x.id !== p.id);
          for (const k of Object.keys(v.ornekler)) if (v.ornekler[k].planId === p.id) delete v.ornekler[k];
          return ['🗑️', `${p.ad} planı silindi`];
        }
        if (e.islem === 'durdur') { M.planDurdur(v, p, bugun()); return ['⏸️', `${p.ad} durduruldu`]; }
        if (e.islem === 'baslat') { M.planBaslat(v, p, bugun()); return ['▶️', `${p.ad} yeniden başladı`]; }
        if (e.islem === 'bugunBaslat') { const n = M.bugunBaslat(v, p.id, bugun()); return n ? ['☀️', `${p.ad}: ${n} iş bugüne eklendi`] : null; }
        if (e.islem === 'adDegistir' || e.bitis) {
          if (e.ad && e.islem === 'adDegistir') p.ad = e.ad.slice(0, 40);
          if (e.simge && e.islem === 'adDegistir') p.simge = [...e.simge].slice(0, 2).join('');
          if (e.bitis === 'yok') p.bitis = null; else if (TARIH_RE.test(e.bitis)) p.bitis = e.bitis;
          return ['✏️', `${p.simge} ${p.ad}${p.bitis ? ' · ' + kisaTarih(p.bitis) + ' tarihine kadar' : ' · süresiz'}`];
        }
        return null;
      }
      case 'planGorev': {
        const p = planBul(e.planId, yeniler); if (!p) return null;
        const taslak = JSON.parse(JSON.stringify(p));
        const gunler = (e.gunler || []).map((g) => GUN_KISA.indexOf(g)).filter((i) => i >= 0);
        const gunYazi = (gs) => gs.map((i) => GUN_KISA[i]).join(', ');
        if (e.islem === 'ekle') {
          if (!e.ad || !gunler.length) return null;
          const saat = SAAT_RE.test(e.saat) ? e.saat : null;
          taslak.gorevler.push({ ad: e.ad, dk: e.dk || 15, gunler, saat, aciklama: '', ekSaatler: (e.ekSaatler || []).filter((x) => SAAT_RE.test(x)), tekrarDk: [30, 60, 120].includes(e.tekrarDk) ? e.tekrarDk : 0 });
          M.planGuncelle(v, p.id, taslak, bugun());
          return ['📋', `${p.ad}: ${e.ad} eklendi · ${gunYazi(gunler)} · ${e.dk || 15} dk${saat ? ' · ⏰' + saat : ''}`];
        }
        const g = taslak.gorevler.find((x) => x.id === e.gorevId) || taslak.gorevler.find((x) => x.ad.toLocaleLowerCase('tr') === String(e.gorevId || e.ad).toLocaleLowerCase('tr'));
        if (!g) return null;
        if (e.islem === 'sil') {
          if (taslak.gorevler.length < 2) { taslak.gorevler = []; } else taslak.gorevler = taslak.gorevler.filter((x) => x !== g);
          M.planGuncelle(v, p.id, taslak, bugun());
          return ['🗑️', `${p.ad}: ${g.ad} programdan çıkarıldı`];
        }
        if (e.ad) g.ad = e.ad;
        if (e.dk > 0) g.dk = e.dk;
        if (gunler.length) g.gunler = gunler;
        if (e.saat === 'yok') g.saat = null; else if (SAAT_RE.test(e.saat)) g.saat = e.saat;
        if (Array.isArray(e.ekSaatler) && e.ekSaatler.length) g.ekSaatler = e.ekSaatler.includes('yok') ? [] : e.ekSaatler.filter((x) => SAAT_RE.test(x));
        if (e.tekrarDk === -1) g.tekrarDk = 0; else if ([30, 60, 120].includes(e.tekrarDk)) g.tekrarDk = e.tekrarDk;
        M.planGuncelle(v, p.id, taslak, bugun());
        const g2 = M.gorev(v, p.id, g.id) || g;
        return ['📋', `${p.ad}: ${g2.ad} · ${gunYazi(g2.gunler)} · ${g2.dk} dk${g2.saat ? ' · ⏰' + M.gorevSaatleri(g2).join(', ') : ''}${g2.tekrarDk ? ' · 🔁 yapmazsan ' + M.oncedenYazi(g2.tekrarDk) + ' sonra tekrar' : ''}`];
      }
      case 'ara': {
        if (e.islem === 'bitir') { if (!v.ara) return null; M.araBitir(v, bugun(), true); return ['▶️', 'Ara bitti, programa dönüldü']; }
        const bas = TARIH_RE.test(e.bas) ? e.bas : bugun();
        const bit = TARIH_RE.test(e.bit) && e.bit >= bas ? e.bit : null;
        const neden = ['hasta', 'tatil'].includes(e.neden) ? e.neden : 'diger';
        if (v.ara) { M.araBitir(v, bugun(), true); v.aradanDondu = null; }
        v.ara = { neden, bas, bit, notSus: false };
        return ['⏸️', `${neden === 'hasta' ? 'Hastalık arası' : neden === 'tatil' ? 'Tatil arası' : 'Ara'} · ${gunAdi(bas)}${bit ? ' – ' + gunAdi(bit) : ''}`];
      }
      case 'ayar': {
        const d = String(e.deger || '').trim();
        if ((e.anahtar === 'ogle' || e.anahtar === 'aksam') && SAAT_RE.test(d)) { v.ayar[e.anahtar] = d; return ['⚙️', `${e.anahtar === 'ogle' ? 'Gün içi' : 'Akşam'} hatırlatma: ${d}`]; }
        if (e.anahtar === 'eveDk') { const n = parseInt(d, 10); if (n >= 5 && n <= 180) { v.ayar.eveDk = n; return ['⚙️', `Eve geldim: ${n} dk sonra`]; } }
        if (e.anahtar === 'gunlukSinir') { const n = parseInt(d, 10); if (n >= 1 && n <= 10) { v.ayar.gunlukSinir = n; return ['⚙️', `Günlük sınır: ${n} iş`]; } }
        if (e.anahtar === 'ozet') { const ac = !/kapa|hay|false|0/i.test(d); v.ayar.ozet = ac; return ['⚙️', `Pazar akşamı haftalık özet ${ac ? 'açık' : 'kapalı'}`]; }
        return null;
      }
      case 'eveGeldim': v.eve = { tarih: bugun(), zaman: Date.now() }; return ['🏠', `Hoş geldin · ${v.ayar.eveDk} dk sonra hatırlatacağım`];
      default: return null;
    }
  }
  // Verki'nin değiştirdiği kayıtlar: yalnız bunlar geri alınır, araya giren elle değişikliklere dokunulmaz.
  const FARK_LISTE = ['notlar', 'planlar'], FARK_NESNE = ['ornekler', 'notBitti'], FARK_ALAN = ['ayar', 'ara', 'aralar', 'eve', 'aradanDondu'];
  const js = (x) => (x === undefined ? undefined : JSON.stringify(x));
  function verkiFark(once, sonra) {
    const f = {};
    const ekle = (yer, k, a, b) => { if (js(a) !== js(b)) (f[yer] = f[yer] || {})[k] = [js(a), js(b)]; };
    for (const yer of FARK_LISTE) {
      const a = new Map((once[yer] || []).map((x) => [x.id, x])), b = new Map((sonra[yer] || []).map((x) => [x.id, x]));
      for (const k of new Set([...a.keys(), ...b.keys()])) ekle(yer, k, a.get(k), b.get(k));
    }
    for (const yer of FARK_NESNE) {
      const a = once[yer] || {}, b = sonra[yer] || {};
      for (const k of new Set([...Object.keys(a), ...Object.keys(b)])) ekle(yer, k, a[k], b[k]);
    }
    for (const yer of FARK_ALAN) ekle('alan', yer, once[yer], sonra[yer]);
    return Object.keys(f).length ? f : null;
  }
  /** Verki'nin o mesajda yaptıklarını geri alır (sohbet kalır). Sonradan elle değiştirilen kayda dokunmaz. */
  function verkiGeriAl(i) {
    const m = (v.verki || [])[i];
    if (!m || !m.fark) return;
    let atlanan = 0;
    const dene = (simdi, [eski, yeni], koy) => { if (js(simdi) !== yeni) { atlanan++; return; } koy(eski === undefined ? undefined : JSON.parse(eski)); };
    for (const yer of FARK_LISTE) for (const [k, ey] of Object.entries(m.fark[yer] || {})) {
      const liste = v[yer]; const idx = liste.findIndex((x) => x.id === k);
      dene(idx >= 0 ? liste[idx] : undefined, ey, (eski) => { if (eski === undefined) liste.splice(idx, 1); else if (idx >= 0) liste[idx] = eski; else liste.push(eski); });
    }
    for (const yer of FARK_NESNE) for (const [k, ey] of Object.entries(m.fark[yer] || {})) {
      const o = v[yer]; dene(o[k], ey, (eski) => { if (eski === undefined) delete o[k]; else o[k] = eski; });
    }
    for (const [k, ey] of Object.entries(m.fark.alan || {})) dene(v[k], ey, (eski) => { v[k] = eski === undefined ? null : eski; });
    m.geriAlindi = true; delete m.fark;
    kaydet(); ciz(); yudum(atlanan ? `Geri alındı · sonradan değiştirdiğin ${atlanan} şeye dokunmadım` : 'Geri alındı');
  }
  const TUR_AD = { ekle: 'ekleme', notDegistir: 'değiştirme', sil: 'silme', aktar: 'taşıma', isaretle: 'işaretleme', planGorev: 'plan işi', plan: 'plan', ara: 'ara verme', ayar: 'ayar', eveGeldim: 'eve geldim' };

  function verkiAlta() { setTimeout(() => window.scrollTo({ top: document.body.scrollHeight, behavior: 'smooth' }), 30); }

  async function verkiGonder(metin) {
    metin = String(metin || '').trim();
    if (!metin || verkiBekliyor) return;
    if (sesDinliyor) { sesDinliyor = false; K.sesDurdur(); }
    sesYokSay = true;
    duzeltSira++;
    if (!v.cihaz) v.cihaz = Array.from({ length: 20 }, () => 'abcdefghijklmnopqrstuvwxyz0123456789'[Math.floor(Math.random() * 36)]).join('');
    v.verki = [...(v.verki || []), { rol: 'kullanici', metin }].slice(-40);
    verkiTaslak = ''; verkiBekliyor = true;
    kaydet(); ciz(); verkiAlta();
    const gecmis = v.verki.filter((m) => !m.hata).slice(-10).map((m) => ({ rol: m.rol, metin: m.metin }));
    let cevap;
    try {
      const r = await fetch(VERKI_ADRES, {
        method: 'POST', headers: { 'content-type': 'application/json', apikey: VERKI_ANAHTAR },
        body: JSON.stringify({ cihaz: v.cihaz, mesajlar: gecmis, ozet: verkiOzeti() }),
        signal: AbortSignal.timeout ? AbortSignal.timeout(30000) : undefined,
      });
      const j = await r.json().catch(() => ({}));
      if (r.ok && j.cevap) cevap = { rol: 'verki', metin: j.cevap, islemler: Array.isArray(j.eylemler) ? j.eylemler : [], kalan: j.kalan };
      else if (r.status === 429) cevap = { rol: 'verki', hata: true, metin: `Bugünlük soru hakkın doldu${hitap() ? ' ' + hitap() : ''}. Yarın yine konuşalım 🦉` };
      else if (r.status === 503 && j && j.hata === 'yogun') cevap = { rol: 'verki', hata: true, metin: 'Verki bugün çok yoğun, senin hakkın bitmedi. Biraz sonra ya da yarın tekrar dener misin? 🦉' };
      else if (r.status === 404) cevap = { rol: 'verki', hata: true, metin: 'Ben henüz tam kurulmadım. Çok yakında buradayım 🦉' };
      else cevap = { rol: 'verki', hata: true, metin: 'Şu an cevap veremedim. Birazdan tekrar dener misin?' };
    } catch (e) {
      cevap = { rol: 'verki', hata: true, metin: 'İnternete bağlanamadım. Bağlantını kontrol edip tekrar dener misin?' };
    }
    verkiBekliyor = false;
    let hedefEkran = null;
    if (cevap.islemler && cevap.islemler.length) {
      const once = JSON.parse(JSON.stringify({ ...v, verki: [] }));
      const yeniler = {};
      const yapilan = [], yapilamayan = [];
      // Sıra: önce yeni planlar kurulur, sonra işleri eklenir, sonra "bugün başlat", silmeler en son.
      const sira = (e) => (e.tur === 'plan' && e.islem === 'yeni' ? 0 : e.tur === 'plan' && e.islem === 'bugunBaslat' ? 2 : e.tur === 'sil' || (e.tur === 'plan' && e.islem === 'sil') ? 3 : 1);
      cevap.islemler = cevap.islemler.map((e, i) => [e, i]).sort((a, b) => sira(a[0]) - sira(b[0]) || a[1] - b[1]).map((x) => x[0]);
      for (const e of cevap.islemler) {
        if (e.tur === 'git') { if (['ana', 'bugun', 'takvim', 'plan', 'hafta', 'ayarlar', 'verki'].includes(e.ekran)) hedefEkran = e.ekran; continue; }
        let y = null;
        try { y = verkiUygula(e, yeniler); } catch (err) { console.error(err); }
        if (y) yapilan.push(y);
        else { const ad = e.baslik || e.ad || ''; yapilamayan.push(['⚠️', `Yapılamadı: ${TUR_AD[e.tur] || e.tur}${ad ? ' · ' + String(ad).slice(0, 40) : ''}`]); }
      }
      if (yapilan.length) {
        cevap.yapilan = [...yapilan, ...yapilamayan]; cevap.fark = verkiFark(once, v);
      } else if (!hedefEkran && cevap.islemler.some((e) => e.tur !== 'git')) cevap.metin += '\n(Bunu uygulamada bulamadım, bir daha söyler misin?)';
    }
    delete cevap.islemler;
    v.verki = [...v.verki, cevap].slice(-40);
    kaydet();
    if (hedefEkran && hedefEkran !== 'verki') { git(hedefEkran); yudum('🦉 ' + cevap.metin.split('\n')[0].slice(0, 60)); return; }
    if (ekran === 'verki') { ciz(); verkiAlta(); }
    else yudum('🦉 Verki cevap verdi');
    if (cevap.fark) { const n = cevap.yapilan.filter((y) => y[0] !== '⚠️').length; yudum(`✓ ${n > 1 ? n + ' değişiklik yapıldı' : 'Yapıldı'}`, () => verkiGeriAl(v.verki.length - 1)); }
  }

  // ---------- ses: söylenen yazı kutuya düşer, gönderme kullanıcıda ----------
  let sesDinliyor = false;
  let sesTaban = '';
  const verkiKutu = () => document.querySelector('.verki-girdi');
  function sesGoster() {
    const b = document.querySelector('.verki-mik');
    if (b) { b.classList.toggle('dinliyor', sesDinliyor); b.textContent = sesDinliyor ? '⏹' : '🎤'; b.setAttribute('aria-label', sesDinliyor ? 'Dinlemeyi durdur' : 'Sesli söyle'); }
    const k = verkiKutu();
    if (k) { k.placeholder = sesDinliyor ? 'Dinliyorum… konuş, bitince ⏹ bas' : 'Verki\'ye yaz…'; k.readOnly = sesDinliyor; } // dinlerken elle yazılan silinmesin
  }
  function verkiSesle() {
    if (!K.sesVar) { yudum('Sesli konuşma için uygulamanın yeni sürümü gerekiyor'); return; }
    if (sesDinliyor) { K.sesDurdur(); if (!K.sesCanli) { sesDinliyor = false; sesGoster(); } return; }
    sesTaban = (verkiKutu() ? verkiKutu().value : verkiTaslak).trim();
    sesYokSay = false;
    sesDinliyor = true; sesGoster();
    try { K.sesIpucu(JSON.stringify(sesIpuclari())); } catch (e) { /* eski sürüm */ }
    K.sesBaslat();
  }
  /** Tanıyıcıya ve düzelticiye ipucu: plandaki iş adları, yakın günlerin hatırlatmaları, ad. */
  function sesIpuclari() {
    const k = new Set(['Verki']);
    if (v.ad) k.add(v.ad);
    for (const p of v.planlar) for (const g of p.gorevler) k.add(g.ad);
    for (let i = -2; i <= 14; i++) for (const n of M.gunNotlari(v, M.gunEkle(bugun(), i))) k.add(n.baslik);
    return [...k].map((x) => String(x).replace(/[^\p{L}\p{N} '’-]/gu, '').trim()).filter(Boolean).slice(0, 50);
  }
  let duzeltSira = 0;
  let sesYokSay = false; // Gönder'e basıldıktan sonra geç gelen ses yazısı kutuya geri düşmesin
  /** Durdurunca: yeni söylenen kısmı yapay zekâya düzelttir, kutuda göster; beğenmezse geri al. */
  async function sesDuzelt() {
    const ham = verkiTaslak;
    const yeni = ham.slice(sesTaban.length).trim();
    if (!yeni || document.hidden) return; // uygulamadan çıkınca düzeltmeye gönderme
    const sira = ++duzeltSira;
    const k = verkiKutu(); if (k) k.classList.add('duzeltiyor');
    let duz = '';
    try {
      if (!v.cihaz) v.cihaz = Array.from({ length: 20 }, () => 'abcdefghijklmnopqrstuvwxyz0123456789'[Math.floor(Math.random() * 36)]).join('');
      const r = await fetch(VERKI_ADRES, { method: 'POST', headers: { 'content-type': 'application/json', apikey: VERKI_ANAHTAR },
        body: JSON.stringify({ cihaz: v.cihaz, duzelt: yeni, ipuclari: sesIpuclari() }), signal: AbortSignal.timeout ? AbortSignal.timeout(12000) : undefined });
      if (r.ok) duz = String((await r.json()).metin || '').trim();
    } catch (e) { /* internet yoksa ham yazı kalır */ }
    const k2 = verkiKutu(); if (k2) k2.classList.remove('duzeltiyor');
    if (sira !== duzeltSira || verkiTaslak !== ham || !duz || duz === yeni) return; // bu arada değiştirdiyse dokunma
    const sonuc = [sesTaban, duz].filter(Boolean).join(' ');
    window.iplanSesAra(duz);
    yudum('✨ Düzelttim, kontrol et', () => { verkiTaslak = ham; const k3 = verkiKutu(); if (k3) { k3.value = ham; k3.dispatchEvent(new Event('boyut')); } });
    return sonuc;
  }
  /** Konuşurken gelen yazı (canlı). */
  window.iplanSesAra = (metin) => {
    if (sesYokSay) return;
    verkiTaslak = [sesTaban, String(metin || '').trim()].filter(Boolean).join(' ');
    const k = verkiKutu();
    if (k) { k.value = verkiTaslak; k.dispatchEvent(new Event('boyut')); }
  };
  window.iplanSesDurum = () => { sesDinliyor = true; sesGoster(); };
  window.iplanSesBitti = (hata) => {
    sesDinliyor = false; sesGoster();
    if (hata === 'izin') yudum('Mikrofon izni verilmedi. Ayarlar\'dan izin verebilirsin');
    else if (hata === 'yok') yudum('Bu telefonda ses tanıma bulunamadı');
    else if (/^hata(1|2|4|11)$/.test(hata || '')) yudum('İnternet yok ya da zayıf, sesini yazıya çeviremedim');
    else if (hata === 'hata3') yudum('Mikrofon açılamadı. Başka bir uygulama kullanıyor olabilir');
    else if (/^hata(8|10)$/.test(hata || '')) yudum('Ses tanıma meşgul, biraz bekleyip tekrar dene');
    else if (hata) yudum('Sesini tam alamadım, tekrar dener misin?');
    else if (!sesYokSay && verkiTaslak.slice(sesTaban.length).trim()) sesDuzelt();
  };
  /** Eski sürüm (Google penceresi): yazı kutuya düşer, gönderilmez. */
  window.iplanSes = (metin) => {
    if (ekran !== 'verki') { ekran = 'verki'; ciz(); }
    if (metin) window.iplanSesAra(metin);
    window.iplanSesBitti(metin ? null : 'hata');
  };

  function verkiCiz(kok) {
    const sayfa = h('div', { class: 'sayfa verki-sayfa' });
    sayfa.append(ustBaslik('Yapay zekâ yardımcın', 'Verki 🦉', { geri: true, cark: false }));
    const mesajlar = v.verki || [];
    if (!mesajlar.length) {
      sayfa.append(h('div', { class: 'verki-giris' },
        h('div', { class: 'verki-yuz' }, '🦉'),
        h('b', {}, `Merhaba${hitap() ? ' ' + hitap() : ''}, ben Verki.`),
        h('p', {}, 'Bana yazarak ya da 🎤 ile söyle: ekleyeyim, düzelteyim, sileyim, taşıyayım, planını ya da ayarları değiştireyim. Dediğini hemen yaparım; beğenmezsen ↩️ Geri al.'),
        h('div', { class: 'verki-ornekler' }, ...VERKI_ORNEK.map((o) => h('button', { type: 'button', onclick: () => verkiGonder(o) }, o)))));
    }
    if (!v.verkiGizlilik) sayfa.append(h('div', { class: 'serit mor' }, h('span', { class: 'ikon' }, '🔒'),
      h('span', { class: 'metin' }, 'Cevap verebilmem için yazdıkların ve planlarının özeti yapay zekâ servisine (Google Gemini, yoğunsa Mistral) gider. Başka bir yerde saklanmaz.'),
      h('button', { type: 'button', onclick: () => degistir(() => { v.verkiGizlilik = true; }) }, 'Anladım')));
    const akis = h('div', { class: 'verki-akis' });
    for (const m of mesajlar) {
      if (m.rol === 'kullanici') { akis.append(h('div', { class: 'balon ben' }, m.metin)); continue; }
      const b = h('div', { class: `balon o${m.hata ? ' hata' : ''}` }, h('span', { class: 'balon-yuz' }, '🦉'), h('div', {}, m.metin));
      akis.append(b);
      if (m.yapilan && m.yapilan.length) {
        const i = mesajlar.indexOf(m);
        const kart = h('div', { class: `onay-kart${m.geriAlindi ? ' geri-alindi' : ''}` },
          ...m.yapilan.map(([simge, yazi]) => h('div', { class: 'onay-satir' }, h('span', { class: 'onay-simge' }, simge), h('div', {}, h('b', {}, yazi)))),
          m.geriAlindi ? h('div', { class: 'onay-not' }, '↩️ Geri alındı')
            : m.fark ? h('button', { type: 'button', class: 'verki-geri', onclick: () => verkiGeriAl(i) }, '↩️ Geri al') : null);
        akis.append(kart);
      }
    }
    if (verkiBekliyor) akis.append(h('div', { class: 'balon o yaziyor' }, h('span', { class: 'balon-yuz' }, '🦉'), h('div', {}, h('i'), h('i'), h('i'))));
    sayfa.append(akis);
    if (mesajlar.length) sayfa.append(h('button', { type: 'button', class: 'verki-temizle', onclick: () => degistir(() => { v.verki = []; }, 'Sohbet temizlendi') }, 'Sohbeti temizle'));

    const girdi = h('textarea', { class: 'verki-girdi', rows: 1, placeholder: 'Verki\'ye yaz…', enterkeyhint: 'send' });
    girdi.value = verkiTaslak;
    const boyutla = () => { girdi.style.height = 'auto'; girdi.style.height = Math.min(girdi.scrollHeight, 120) + 'px'; };
    girdi.addEventListener('input', () => { verkiTaslak = girdi.value; boyutla(); });
    girdi.addEventListener('boyut', boyutla);
    girdi.addEventListener('keydown', (e) => { if (e.key === 'Enter' && !e.shiftKey) { e.preventDefault(); verkiGonder(girdi.value); } });
    const cubuk = h('div', { class: 'verki-cubuk' },
      h('button', { type: 'button', class: 'verki-mik', 'aria-label': 'Sesli söyle', onclick: verkiSesle }, '🎤'),
      girdi,
      h('button', { type: 'button', class: 'verki-gonder', 'aria-label': 'Gönder', disabled: verkiBekliyor, onclick: () => verkiGonder(girdi.value) }, ikon('sag', 22, { kalin: 2.6 })));
    kok.append(sayfa, cubuk);
    setTimeout(() => { boyutla(); sesGoster(); }, 0);
  }

  function indir() { K.disAc(INDIR + (yapi.oe ? 'iplan-oe.apk' : 'iplan.apk')); }

  // =====================================================================
  // ana çizim
  // =====================================================================
  function menuCiz() {
    const menu = document.getElementById('menu');
    menu.classList.toggle('gizli', !v.kurulum || ekran === 'verki');
    menu.firstChild.replaceChildren(
      h('button', { type: 'button', class: ekran !== 'takvim' ? 'acik' : '', onclick: () => (ekran === 'ana' ? window.scrollTo({ top: 0, behavior: 'smooth' }) : git('ana')) }, h('span', { class: 'kap' }, ikon('ev', 24)), 'Ana sayfa'),
      h('button', { type: 'button', class: 'arti', 'aria-label': 'Yeni ekle', onclick: () => ekleFormu(null, ekran === 'takvim' && secGun >= bugun() ? secGun : bugun()) }, ikon('arti', 30, { kalin: 2.6 })),
      h('button', { type: 'button', class: ekran === 'takvim' ? 'acik' : '', onclick: () => { secGun = secGun || bugun(); git('takvim'); } }, h('span', { class: 'kap' }, ikon('takvim', 24)), 'Takvim'));
  }

  function ciz() {
    const kok = document.getElementById('kok');
    const y = window.scrollY;
    kok.replaceChildren();
    if (!v.kurulum) kurulumCiz(kok);
    else ({ ana: anaCiz, bugun: bugunCiz, hafta: haftaCiz, takvim: takvimCiz, plan: planCiz, ayarlar: ayarlarCiz, verki: verkiCiz }[ekran] || anaCiz)(kok);
    menuCiz();
    window.scrollTo(0, y);
  }

  /** Uygulama açılınca ya da öne gelince: bildirimden basılanları uygula, günü çevir, hatırlatmaları yenile. */
  /** Verki sohbeti kalıcı değil: açılışta ve uzun aradan dönüşte silinir. */
  function sohbetiTemizle() {
    if (v && v.verki && v.verki.length) { v.verki = []; verkiTaslak = ''; }
  }
  let arkaZaman = 0;
  // Gece yarısı geçince ve "sıradaki iş" için: dakikada bir bak (açık pencere varken dokunma)
  let sonGun = null;
  setInterval(() => {
    if (!v || document.hidden || acikTabaka) return;
    if (sonGun && sonGun !== bugun()) { sonGun = bugun(); tazele(); return; }
    sonGun = bugun();
    if (ekran === 'ana') ciz();
  }, 60000);
  document.addEventListener('visibilitychange', () => { if (document.hidden) arkaZaman = Date.now(); });
  function tazele() {
    if (arkaZaman && Date.now() - arkaZaman > 10 * 60000 && !verkiBekliyor) sohbetiTemizle();
    arkaZaman = 0;
    const olaylar = K.olaylariAl();
    if (olaylar.length) { M.olaylariUygula(v, olaylar); document.getElementById('yudum').classList.remove('acik'); } // eski geri al artık güvenli değil
    M.gunDonumu(v, bugun());
    const bir = v.sonBirakilan; if (bir) delete v.sonBirakilan;
    ciz();
    sonraKaydet();
    if (bir) yudum(`${bir} eski iş 14 günü geçtiği için listeden kaldırıldı`);
    if (window.iplanIzinYenile) try { window.iplanIzinYenile(); } catch (e) { /* ekran değişti */ }
  }
  window.iplanDondu = tazele;
  /** Geri tuşu: açık bir pencere varsa onu kapat, yoksa uygulamayı arka plana al. */
  window.iplanGeri = () => { if (hikayeKapat()) return true; if (acikTabaka) { tabakaKapat(); return true; } if (v && v.kurulum && ekran !== 'ana') { git('ana'); return true; } return false; };
  window.iplanAc = (e) => { if (e && v.kurulum) { ekran = { planlar: 'plan' }[e] || e; ciz(); } };
  /** Telefon yeni tasarımı indirince çağırır: pencere açık değilse hemen, açıksa kapanınca yenilenir. */
  window.iplanYeniArayuz = () => { if (acikTabaka) { yenidenYukle = true; return 'bekle'; } location.reload(); return 'tamam'; };

  function surumDenetle() {
    if (!K.telefon) return;
    fetch(SITE + 'surum.json?t=' + Date.now()).then((r) => r.json()).then((j) => {
      if (j && j.kod > K.surumKodu()) { yeniSurum = j; ciz(); }
    }).catch(() => {});
  }

  async function basla() {
    const params = new URLSearchParams(location.search);
    try { const r = await fetch('yapi.json'); if (r.ok) yapi = await r.json(); } catch (e) { /* önizleme */ }
    if (params.has('oe')) yapi.oe = params.get('oe') !== '0';
    const coz = (t) => { try { const x = t ? JSON.parse(t) : null; return x && x.ayar && Array.isArray(x.planlar) ? x : null; } catch (e) { return null; } };
    const ham = K.veriHam ? K.veriHam() : '';
    v = coz(ham);
    let kurtarildi = false, okunamadi = false;
    if (!v && ham) { // dosya var ama bozuk: önceki kopyaya dön
      v = coz(K.veriOnceki ? K.veriOnceki() : '');
      if (v) kurtarildi = true; else okunamadi = true;
    }
    if (!v) {
      v = M.yeniVeri(bugun());
      if (yapi.oe) v.planlar.push(M.oePlani(bugun()));
    }
    if (okunamadi) kayitKilit = true;
    const tema = params.get('tema'); if (tema) document.documentElement.dataset.tema = tema;
    if (params.has('demo')) { demoVeri(); kayitKilit = true; } // önizleme verisi gerçek kaydın üstüne yazılmasın
    for (const g of [M.oeBol, M.uniteGunEkle, M.unitePazar]) { try { g(v, bugun()); } catch (e) { console.error(e); } }
    sohbetiTemizle(); // her açılışta Verki temiz başlar
    try { kacanSayi = K.kacanlar ? K.kacanlar() : 0; } catch (e) { kacanSayi = 0; }
    tazele();
    surumDenetle();
    if (kurtarildi) yudum('Veri dosyan bozulmuştu. Bir önceki hâline döndürdüm ✓');
    if (okunamadi) veriOkunamadi();
    if (params.has('demo')) { // önizleme: ?ac=rapor | ?ac=ozet
      const ac = params.get('ac');
      if (ac === 'rapor') ayRaporu(bugun().slice(0, 7));
      if (ac === 'ozet') hikaye(M.yilOzeti(v, M.tarihOku(bugun()).getFullYear(), bugun()), 'yil');
    }
    if (K.acildi) K.acildi(); // yeni indirilen ekran sorunsuz açıldı
  }

  // Veri dosyası bozuk ve önceki kopya da yoksa: üzerine yazmadan kullanıcıya sor
  function veriOkunamadi() {
    tabaka([h('h2', {}, 'Verilerin okunamadı'),
      h('p', { class: 'aciklama' }, 'Telefondaki iPlan dosyası bozulmuş. Silmedim, kenarda duruyor. Elinde bir yedek dosyası varsa onu yükle. Yoksa sıfırdan başlayabilirsin.'),
      h('label', { class: 'dugme tam', style: { cursor: 'pointer' } }, 'Yedek dosyası yükle',
        h('input', { type: 'file', accept: 'application/json,.json,*/*', class: 'gizli', onchange: (e) => { kayitKilit = false; tabakaKapat(true); yedekYukle(e, true); } })),
      h('button', { class: 'dugme sade tam', type: 'button', style: { marginTop: '10px' }, onclick: () => { kayitKilit = false; tabakaKapat(); tazele(); } }, 'Sıfırdan başla')]);
  }

  // Önizleme için örnek veri (?demo): ekranlar dolu görünsün
  function demoVeri() {
    const b = bugun();
    v = M.yeniVeri(b); v.ad = 'Mehmetnur'; v.kurulum = true; v.olusturma = M.gunEkle(b, -30);
    const p = M.oePlani(M.gunEkle(b, -30)); v.planlar.push(p);
    for (let i = 1; i <= 20; i++) { const d = M.gunEkle(b, -i); if (i === 9) continue; for (const o of M.gunIsleri(v, d)) M.isaretle(v, o.id, i === 4 ? 'kisa' : 'yapildi', d); }
    v.sonKontrol = M.gunEkle(b, -1);
    const dun = M.gunEkle(b, -1); const dunIs = M.gunIsleri(v, dun)[0]; if (dunIs) M.isaretle(v, dunIs.id, 'bekliyor', dun), (v.ornekler[dunIs.id].tarih = null);
    v.notlar.push({ id: 'n1', baslik: 'Özgür Hoca\'yı ara', tarih: b, saat: '16:00', tekrar: 'yok', istisna: [] });
    v.notlar.push({ id: 'n2', baslik: 'Annemlere uğra', tarih: b, saat: null, tekrar: 'yok', istisna: [] });
    v.notlar.push({ id: 'n3', baslik: 'Su iç 💧', tarih: M.gunEkle(b, -10), saat: '10:00', tekrar: 'gun', istisna: [] });
    v.notlar.push({ id: 'n4', baslik: 'Dişçi randevusu', tarih: M.gunEkle(b, 3), saat: '15:30', tekrar: 'yok', istisna: [] });
    const ek = M.planEkle(v, { ad: 'Kitap okuma', simge: '📚', renk: '#e0559b', baslangic: M.gunEkle(b, -30), gorevler: [{ ad: '20 sayfa kitap', dk: 25, gunler: [0, 1, 2, 3, 4, 5] }] }, b);
    for (let i = 1; i <= 12; i++) { const d = M.gunEkle(b, -i); for (const o of M.gunIsleri(v, d)) if (o.planId === ek.id && i !== 2) M.isaretle(v, o.id, 'yapildi', d); }
    const bugunIs = M.gunIsleri(v, b).find((o) => o.planId === ek.id); if (bugunIs) M.isaretle(v, bugunIs.id, 'yapildi', b);
    const e = new URLSearchParams(location.search).get('ekran'); if (e) ekran = e;
    if (new URLSearchParams(location.search).has('kurulum')) { v.kurulum = false; kurulumAdim = +new URLSearchParams(location.search).get('kurulum') || 0; v.planlar = [M.oePlani(b)]; }
  }

  document.addEventListener('visibilitychange', () => { if (!document.hidden && v) tazele(); });
  document.addEventListener('keydown', (e) => { if (e.key === 'Escape' && !hikayeKapat()) tabakaKapat(); });
  basla();
})();
