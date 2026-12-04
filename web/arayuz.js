/* iPlan ekranları: Kurulum, Bugün, Hafta, Takvim, Planlar, Ayarlar. */
(() => {
  'use strict';
  const K = window.Kopru;
  const SITE = 'https://matmehmed47-cmyk.github.io/iplan/';
  const INDIR = 'https://github.com/matmehmed47-cmyk/iplan/releases/download/android/';

  let v = null;                // bütün veri
  let ekran = 'bugun';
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
  function kaydet() {
    K.veriYaz(JSON.stringify(v));
    try { K.alarmlariKur(JSON.stringify(M.alarmlar(v, Date.now()))); } catch (e) { console.error(e); }
  }
  let yudumZaman = null;
  function yudum(mesaj, geriAl) {
    const y = document.getElementById('yudum');
    y.querySelector('span').textContent = mesaj;
    const b = y.querySelector('button');
    b.classList.toggle('gizli', !geriAl);
    b.onclick = () => { y.classList.remove('acik'); if (geriAl) geriAl(); };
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

  // ---------- alt tabaka (sheet) ----------
  let acikTabaka = null;
  function tabaka(icerik) {
    tabakaKapat(true);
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

  function isSatiri(o, gun) {
    const g = M.gorev(v, o.planId, o.gorevId) || {};
    const bitti = M.bittiMi(o);
    const tasindi = o.asil !== o.tarih && o.tarih;
    const satir = h('div', { class: `is${bitti ? ' bitti' : ''}${o.durum === 'kisa' ? ' kisa' : ''}${sonBiten === o.id ? ' yeni-bitti' : ''}`, '--renk': planRenk(o) },
      h('button', { class: 'tik', type: 'button', 'aria-label': bitti ? 'Geri al' : 'Yaptım', onclick: (e) => { e.stopPropagation(); hizliIsaret(o); } }, ikon('tik', 18, { kalin: 3 })),
      h('div', { class: 'govde', onclick: () => isMenu(o, gun) },
        h('div', { class: 'ad' }, M.isAdi(v, o)),
        h('div', { class: 'bilgi' }, `${planSimge(o)} ${(M.plan(v, o.planId) || {}).ad || ''}`, g.dk ? ` · ${g.dk} dk` : '',
          o.durum === 'kisa' ? h('span', { class: 'etiket sari' }, 'kısa') : null,
          tasindi ? h('span', { class: 'etiket mor' }, `${kisaTarih(o.asil)}'den`) : null)),
      h('button', { class: 'daha', type: 'button', 'aria-label': 'Seçenekler', onclick: () => isMenu(o, gun) }, ikon('daha', 20)));
    return satir;
  }

  function hizliIsaret(o) {
    const bitti = M.bittiMi(o);
    if (!bitti) sonBiten = o.id;
    degistir(() => M.isaretle(v, o.id, bitti ? 'bekliyor' : 'yapildi', bugun()), bitti ? 'İşaret kaldırıldı' : kutlama());
    setTimeout(() => { sonBiten = null; }, 600);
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
    return !(d.izin && d.tamAlarm);
  }

  const MARKA_REHBER = {
    tecno: { ad: 'Tecno', adimlar: ['Aşağıdaki "Otomatik başlatma" düğmesine bas.', 'Listede iPlan\'ı bul ve anahtarını aç.', 'Telefon Yöneticisi (Phone Master) açılırsa: Uygulama başlatma yönetimi → iPlan → "Otomatik başlat", "İkincil başlatma" ve "Arka planda çalış" açık olsun.', 'Son olarak son uygulamalar ekranında iPlan\'ı aşağı çekip kilitle (🔒).'] },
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
          h('div', { class: 'ozellik' }, h('span', { class: 'ikon' }, '📅'), h('div', {}, h('b', {}, 'Takvim'), h('span', {}, 'Bir gün seç, notunu yaz, istediğin saatte bildirim gelsin.'))),
          h('div', { class: 'ozellik' }, h('span', { class: 'ikon' }, '✅'), h('div', {}, h('b', {}, 'Planlar'), h('span', {}, 'Haftalık programın. Yaptıkça işaretle, kaçırdığını başka güne aktar.'))),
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
        h('p', { class: 'soluk kucuk' }, 'Pazar dinlenme günü. Günleri ve süreleri istediğin zaman "Planlar" bölümünden değiştirebilirsin.'));
      } else {
        icerik.append(
          h('div', { class: 'ozellik' }, h('span', { class: 'ikon' }, '✍️'), h('div', {}, h('b', {}, 'Kendi planını kur'), h('span', {}, 'Spor, kitap, ders… "Planlar" bölümünden bir plan yap; günlerini ve süresini sen seç.'))),
          h('div', { class: 'ozellik' }, h('span', { class: 'ikon' }, '📅'), h('div', {}, h('b', {}, 'Ya da sadece takvimi kullan'), h('span', {}, 'Randevularını ve yapacaklarını yaz, saatinde hatırlatayım.'))));
      }
      sayfa.append(
        h('h1', {}, oe ? 'Open English planın hazır 🇬🇧' : 'Her şey hazır ✨'),
        h('p', { class: 'giris' }, oe ? 'Konuştuğumuz program bu. Her gün 12:30\'da hatırlatır, akşam 21:00\'de "Yaptın mı?" diye sorar.' : 'Hatırlatmalar her gün 12:30\'da ve akşam 21:00\'de gelir. Saatleri Ayarlar\'dan değiştirebilirsin.'),
        icerik, adimlar,
        h('button', { class: 'dugme tam', type: 'button', onclick: () => { v.kurulum = true; ekran = oe ? 'bugun' : 'planlar'; kaydet(); ciz(); } }, oe ? 'Hadi başlayalım' : 'Uygulamaya geç'));
    }
    kok.append(sayfa);
  }

  // =====================================================================
  // BUGÜN
  // =====================================================================
  function selam() {
    const s = new Date().getHours();
    const z = s < 5 ? 'İyi geceler' : s < 12 ? 'Günaydın' : s < 18 ? 'İyi günler' : 'İyi akşamlar';
    return v.ad ? `${z}, ${v.ad}` : z;
  }

  function bugunCiz(kok) {
    const d = bugun();
    const durdu = M.araMi(v, d);
    const isler = M.gunIsleri(v, d).filter((o) => o.durum !== 'birakildi' && o.durum !== 'ara');
    const biten = isler.filter(M.bittiMi).length;
    const notlar = M.gunNotlari(v, d);
    const seri = M.seri(v, d);
    const sayfa = h('div', { class: 'sayfa' });

    sayfa.append(h('header', { class: 'ust' }, h('div', {}, h('div', { class: 'tarih' }, M.guzelTarih(d)), h('h1', {}, selam()))));

    if (bildirimSorunu()) sayfa.append(h('div', { class: 'serit sari' }, h('span', { class: 'ikon' }, '🔕'), h('span', { class: 'metin' }, 'Bildirimler kapalı, hatırlatma alamazsın.'), h('button', { type: 'button', onclick: () => { ekran = 'ayarlar'; ciz(); } }, 'Aç')));
    if (yeniSurum) sayfa.append(h('div', { class: 'serit mor' }, h('span', { class: 'ikon' }, '✨'), h('span', { class: 'metin' }, 'iPlan\'ın yeni sürümü hazır.'), h('button', { type: 'button', onclick: indir }, 'İndir')));
    if (v.aradanDondu) sayfa.append(h('div', { class: 'serit yesil' }, h('span', { class: 'ikon' }, '🌱'), h('span', { class: 'metin' }, `Tekrar hoş geldin! ${v.aradanDondu.neden === 'hasta' ? 'Geçmiş olsun. ' : ''}Programa kaldığın yerden devam.`), h('button', { type: 'button', onclick: () => { degistir(() => { v.aradanDondu = null; }); } }, 'Tamam')));
    if (v.ara) sayfa.append(araSeridi());

    // günün özeti
    if (isler.length && !durdu) {
      const oran = isler.length ? biten / isler.length : 0;
      const metin = biten === isler.length ? 'Bugünkü her şey tamam. Gurur duy! 🎉' : biten ? `${isler.length - biten} iş kaldı, az kaldı.` : 'Hadi, ilkini bitirelim.';
      sayfa.append(h('div', { class: 'gun-ozet' },
        h('div', { class: 'halka' }, halka(oran), h('b', {}, `${biten}/${isler.length}`)),
        h('div', {}, h('h2', {}, biten === isler.length ? 'Gün tamam!' : 'Bugünün işleri'), h('p', {}, metin),
          h('div', { class: 'rozetler' }, h('span', { class: 'rozet' }, `🔥 ${seri} gün seri`), haftaRozeti()))));
    }

    // işler
    if (durdu) {
      sayfa.append(h('div', { class: 'kart bos' }, h('div', { class: 'buyuk' }, v.ara.neden === 'hasta' ? '🤒' : '🏖️'), h('h3', {}, v.ara.neden === 'hasta' ? 'Bugün dinlen, iyileşmene bak' : 'Ara verdin, keyfini çıkar'), h('p', {}, 'Plan hatırlatmaları duruyor. Serin bozulmaz.')));
    } else if (isler.length) {
      sayfa.append(h('div', { class: 'kart-baslik' }, h('h2', {}, 'Planım'), h('span', { class: 'ek' }, `${biten}/${isler.length}`)));
      isler.sort((a, b) => M.bittiMi(a) - M.bittiMi(b)).forEach((o) => sayfa.append(isSatiri(o, d)));
      if (isler.some((o) => !M.bittiMi(o)) && !(v.eve && v.eve.tarih === d)) {
        sayfa.append(h('button', { class: 'eve', type: 'button', onclick: eveGeldim },
          h('span', { class: 'simge' }, '🏠'), h('span', {}, h('b', {}, 'Eve geldim'), h('span', {}, `${v.ayar.eveDk} dakika sonra hatırlatayım`))));
      } else if (v.eve && v.eve.tarih === d && isler.some((o) => !M.bittiMi(o))) {
        sayfa.append(h('div', { class: 'serit mor' }, h('span', { class: 'ikon' }, '🏠'), h('span', { class: 'metin' }, `Hoş geldin! ${M.saatStr(v.eve.zaman + v.ayar.eveDk * 60000)}'de hatırlatacağım.`)));
      }
    } else {
      const hepsiBos = !v.planlar.some((p) => p.aktif);
      sayfa.append(h('div', { class: 'kart bos' }, h('div', { class: 'buyuk' }, hepsiBos ? '🗒️' : '🌙'),
        h('h3', {}, hepsiBos ? 'Henüz bir planın yok' : 'Bugün dinlenme günü'),
        h('p', {}, hepsiBos ? 'Planlar bölümünden ilk planını kurabilirsin.' : 'Planında bugün iş yok. Dinlen, yarın devam.'),
        hepsiBos ? h('button', { class: 'dugme ikincil', type: 'button', style: { marginTop: '14px' }, onclick: () => { ekran = 'planlar'; ciz(); planFormu(null); } }, 'Plan kur') : null));
    }

    // kalanlar
    const kal = M.kalanlar(v);
    if (kal.length && !durdu) {
      sayfa.append(h('div', { class: 'kart-baslik' }, h('h2', {}, 'Bekleyenler'), h('span', { class: 'ek' }, 'Önceki günlerden')));
      const kart = h('div', { class: 'kart', style: { padding: '8px 14px' } });
      kal.forEach((o) => kart.append(h('div', { class: 'not', '--renk': planRenk(o) },
        h('span', { class: 'saat sik' }, kisaTarih(o.asil)),
        h('span', { class: 'ad', onclick: () => isMenu(o, null) }, `${planSimge(o)} ${M.isAdi(v, o)}`),
        h('button', { class: 'dugme ikincil', type: 'button', style: { minHeight: '38px', padding: '0 12px', fontSize: '14px' }, onclick: () => tasiIste(o, d) }, 'Bugüne'))));
      sayfa.append(kart);
    }

    // notlar
    sayfa.append(h('div', { class: 'kart-baslik' }, h('h2', {}, 'Notlarım'), h('button', { class: 'ek', type: 'button', style: { color: 'var(--marka)' }, onclick: () => notFormu(null, d) }, '+ Not ekle')));
    if (notlar.length) {
      const kart = h('div', { class: 'kart', style: { padding: '6px 14px' } });
      notlar.forEach((n) => kart.append(notSatiri(n, d)));
      sayfa.append(kart);
    } else {
      sayfa.append(h('p', { class: 'soluk kucuk', style: { margin: '0 4px' } }, 'Bugün için not yok. Randevu, arama, alışveriş… ne varsa ekle, saatinde hatırlatayım.'));
    }
    kok.append(sayfa);
  }

  function haftaRozeti() {
    const p = M.haftaPuani(v, bugun());
    return p.gun ? h('span', { class: 'rozet' }, `📆 Hafta ${p.girdi}/${p.gun}`) : null;
  }

  function notSatiri(n, d) {
    const bitti = M.notBittiMi(v, n, d);
    return h('div', { class: `not${bitti ? ' bitti' : ''}` },
      h('span', { class: `saat${n.saat ? '' : ' sik'}` }, n.saat || 'gün içi'),
      h('span', { class: 'ad', onclick: () => notFormu(n, d) }, n.baslik, n.tekrar !== 'yok' ? h('span', { class: 'etiket', style: { marginLeft: '6px' } }, { gun: 'her gün', hafta: 'her hafta', ay: 'her ay' }[n.tekrar]) : null),
      h('button', { class: 'tikk', type: 'button', 'aria-label': 'Tamam', onclick: () => degistir(() => { const k = `${n.id}|${d}`; if (v.notBitti[k]) delete v.notBitti[k]; else v.notBitti[k] = true; }, bitti ? null : 'Not tamamlandı ✓') }, ikon('tik', 14, { kalin: 3 })));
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
      h('button', { type: 'button', onclick: () => degistir(() => { v.ara = null; v.aradanDondu = { neden: a.neden, tarih: bugun() }; }, 'Programa döndün 🌱') }, 'Bitir'));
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
        degistir(() => { v.ara = { neden, bas: bugun(), bit: sure ? M.gunEkle(bugun(), sure - 1) : null, notSus: sus }; }, neden === 'hasta' ? 'Geçmiş olsun, dinlen 🤍' : 'Ara verildi');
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
    sayfa.append(h('header', { class: 'ust' }, h('div', {}, h('div', { class: 'tarih' }, 'Haftam'), h('h1', {}, haftaKay === 0 ? 'Bu hafta' : haftaKay === 1 ? 'Gelecek hafta' : haftaKay === -1 ? 'Geçen hafta' : `${kisaTarih(bas)} haftası`))));
    sayfa.append(h('div', { class: 'hafta-nav' },
      h('button', { type: 'button', 'aria-label': 'Önceki hafta', onclick: () => { haftaKay--; ciz(); } }, ikon('sol', 20)),
      h('b', {}, `${kisaTarih(bas)} – ${kisaTarih(son)}`),
      h('button', { type: 'button', 'aria-label': 'Sonraki hafta', onclick: () => { haftaKay++; ciz(); } }, ikon('sag', 20))));

    if (haftaKay === 0) {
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
  // TAKVİM
  // =====================================================================
  function takvimCiz(kok) {
    const b = bugun();
    const ilk = M.tarihOku(b); ilk.setDate(1); ilk.setMonth(ilk.getMonth() + ayKay);
    const ayBas = M.tarihStr(ilk);
    if (!secGun) secGun = b;
    const sayfa = h('div', { class: 'sayfa' });
    sayfa.append(h('header', { class: 'ust' }, h('div', {}, h('div', { class: 'tarih' }, 'Takvim'), h('h1', {}, `${M.AYLAR[ilk.getMonth()]} ${ilk.getFullYear()}`)),
      h('button', { class: 'dugme', type: 'button', style: { minHeight: '44px', padding: '0 16px' }, onclick: () => notFormu(null, secGun) }, ikon('arti', 18), 'Not')));
    const kart = h('div', { class: 'kart' });
    kart.append(h('div', { class: 'ay-ust' },
      h('button', { type: 'button', 'aria-label': 'Önceki ay', onclick: () => { ayKay--; ciz(); } }, ikon('sol', 20)),
      h('b', {}, M.AYLAR[ilk.getMonth()]),
      h('button', { type: 'button', 'aria-label': 'Sonraki ay', onclick: () => { ayKay++; ciz(); } }, ikon('sag', 20))));
    const ay = h('div', { class: 'ay' }, ...M.KISA.map((k) => h('div', { class: 'bas' }, k)));
    const basGun = M.haftaBasi(ayBas);
    for (let i = 0; i < 42; i++) {
      const d = M.gunEkle(basGun, i);
      if (i >= 35 && d.slice(0, 7) !== ayBas.slice(0, 7)) break;
      const isler = M.gunIsleri(v, d).filter((o) => o.durum !== 'birakildi' && o.durum !== 'ara');
      const notlar = M.gunNotlari(v, d);
      const noktalar = h('span', { class: 'noktalar' }, ...[...new Set(isler.map(planRenk))].slice(0, 3).map((r) => h('i', { '--renk': r })), notlar.length ? h('i', { '--renk': '#e39a0c' }) : null);
      ay.append(h('button', { type: 'button', class: `g${d.slice(0, 7) !== ayBas.slice(0, 7) ? ' disarida' : ''}${d === b ? ' bugun' : ''}${d === secGun ? ' secili' : ''}`, onclick: () => { secGun = d; ciz(); } },
        M.tarihOku(d).getDate(), noktalar));
    }
    kart.append(ay);
    sayfa.append(kart);

    // seçili gün
    const isler = M.gunIsleri(v, secGun).filter((o) => o.durum !== 'birakildi');
    const notlar = M.gunNotlari(v, secGun);
    sayfa.append(h('div', { class: 'kart-baslik' }, h('h2', {}, gunAdi(secGun)), h('button', { class: 'ek', type: 'button', style: { color: 'var(--marka)' }, onclick: () => notFormu(null, secGun) }, '+ Not ekle')));
    if (notlar.length) { const k = h('div', { class: 'kart', style: { padding: '6px 14px' } }); notlar.forEach((n) => k.append(notSatiri(n, secGun))); sayfa.append(k); }
    isler.forEach((o) => sayfa.append(isSatiri(o, secGun)));
    if (!notlar.length && !isler.length) sayfa.append(h('div', { class: 'kart bos' }, h('div', { class: 'buyuk' }, '📭'), h('h3', {}, 'Bu gün boş'), h('p', {}, 'Dokun ve bir not ekle.'), h('button', { class: 'dugme ikincil', type: 'button', style: { marginTop: '12px' }, onclick: () => notFormu(null, secGun) }, '+ Not ekle')));
    kok.append(sayfa);
  }

  function notFormu(n, tarih) {
    const yeni = !n;
    const baslik = h('input', { class: 'girdi', placeholder: 'Örn. Dişçi randevusu', value: n ? n.baslik : '', maxlength: 80 });
    const gun = h('input', { class: 'girdi', type: 'date', value: n ? n.tarih : (tarih || bugun()) });
    const saatAcik = { v: n ? !!n.saat : true };
    const saat = h('input', { class: 'girdi', type: 'time', value: (n && n.saat) || '09:00' });
    const aciklama = h('textarea', { class: 'girdi', placeholder: 'Ek bilgi (isteğe bağlı)', maxlength: 300 }, n ? n.aciklama || '' : '');
    let tekrar = n ? n.tekrar : 'yok';
    const tekrarlar = h('div', { class: 'secimler' });
    const saatDug = h('button', { type: 'button', class: 'dug' });
    const saatKutu = h('div', { class: 'alan' }, saat);
    const yenile = () => {
      tekrarlar.replaceChildren(...[['yok', 'Bir kere'], ['gun', 'Her gün'], ['hafta', 'Her hafta'], ['ay', 'Her ay']].map(([k, y]) => h('button', { type: 'button', class: `secim${tekrar === k ? ' acik' : ''}`, onclick: () => { tekrar = k; yenile(); } }, y)));
      saatDug.classList.toggle('acik', saatAcik.v); saatKutu.classList.toggle('gizli', !saatAcik.v);
    };
    saatDug.onclick = () => { saatAcik.v = !saatAcik.v; yenile(); };
    const kaydetNot = (kapsam) => {
      const veri = { baslik: baslik.value.trim(), tarih: gun.value || bugun(), saat: saatAcik.v ? saat.value : null, tekrar, aciklama: aciklama.value.trim() };
      if (!veri.baslik) { baslik.focus(); baslik.style.borderColor = 'var(--kirmizi)'; return; }
      tabakaKapat();
      degistir(() => {
        if (yeni) v.notlar.push({ id: M.kimlik('n'), ...veri, istisna: [], hatirlat: true });
        else if (kapsam === 'bu') {
          n.istisna = [...(n.istisna || []), tarih];
          v.notlar.push({ id: M.kimlik('n'), ...veri, tekrar: 'yok', tarih: veri.tarih, istisna: [], hatirlat: true });
        } else Object.assign(n, veri);
      }, yeni ? (veri.saat ? `Not eklendi · ${veri.saat}'de hatırlatacağım ⏰` : 'Not eklendi · 12:30\'da hatırlatacağım') : 'Not güncellendi');
      secGun = veri.tarih;
    };
    const tekrarliDuzenleme = !yeni && n.tekrar !== 'yok';
    tabaka([
      h('h2', {}, yeni ? 'Yeni not' : 'Notu düzenle'),
      h('p', { class: 'aciklama' }, 'Saat seçersen o saatte, seçmezsen 12:30\'daki toplu hatırlatmada gelir.'),
      h('div', { class: 'alan' }, h('label', {}, 'Ne yapacaksın?'), baslik),
      h('div', { class: 'alan' }, h('label', {}, 'Hangi gün?'), gun),
      h('div', { class: 'anahtar' }, h('span', { class: 'yazi' }, h('b', {}, 'Belli bir saatte hatırlat'), h('span', {}, 'Bildirim tam o saatte gelir')), saatDug),
      saatKutu,
      h('div', { class: 'alan' }, h('div', { class: 'lbl' }, 'Tekrar'), tekrarlar),
      h('div', { class: 'alan' }, aciklama),
      tekrarliDuzenleme
        ? h('div', { class: 'dugme-sira' }, h('button', { class: 'dugme sade', type: 'button', onclick: () => kaydetNot('bu') }, 'Sadece bu gün'), h('button', { class: 'dugme', type: 'button', onclick: () => kaydetNot('hepsi') }, 'Hepsini değiştir'))
        : h('button', { class: 'dugme tam', type: 'button', onclick: () => kaydetNot('hepsi') }, yeni ? 'Kaydet' : 'Güncelle'),
      !yeni ? h('div', { class: 'dugme-sira' },
        n.tekrar !== 'yok' ? h('button', { class: 'dugme tehlike', type: 'button', onclick: () => { tabakaKapat(); degistir(() => { n.istisna = [...(n.istisna || []), tarih]; }, 'Bu günkü silindi'); } }, 'Sadece bugünü sil') : null,
        h('button', { class: 'dugme tehlike', type: 'button', onclick: () => { tabakaKapat(); degistir(() => { v.notlar = v.notlar.filter((x) => x !== n); }, 'Not silindi'); } }, n.tekrar !== 'yok' ? 'Hepsini sil' : 'Notu sil')) : null,
    ]);
    yenile();
    if (yeni) setTimeout(() => baslik.focus(), 300);
  }

  // =====================================================================
  // PLANLAR
  // =====================================================================
  function planlarCiz(kok) {
    const b = bugun();
    const sayfa = h('div', { class: 'sayfa' });
    sayfa.append(h('header', { class: 'ust' }, h('div', {}, h('div', { class: 'tarih' }, 'Planlarım'), h('h1', {}, 'Programların')),
      h('button', { class: 'dugme', type: 'button', style: { minHeight: '44px', padding: '0 16px' }, onclick: () => planFormu(null) }, ikon('arti', 18), 'Plan')));
    if (!v.planlar.length) {
      sayfa.append(h('div', { class: 'kart bos' }, h('div', { class: 'buyuk' }, '🧭'), h('h3', {}, 'İlk planını kur'),
        h('p', {}, 'Ne yapmak istiyorsun? Spor, kitap, dil, ders… Hangi günler ve kaç dakika olacağını sen seç.'),
        h('button', { class: 'dugme', type: 'button', style: { marginTop: '16px' }, onclick: () => planFormu(null) }, '+ Yeni plan')));
    }
    for (const p of v.planlar) {
      const kota = M.haftaKota(v, p, b);
      const top = kota.reduce((a, k) => a + k.hedef, 0), yap = kota.reduce((a, k) => a + k.yapilan, 0);
      const kart = h('div', { class: `kart plan-kart${p.aktif ? '' : ' durdu'}`, '--renk': p.renk, onclick: () => planFormu(p) },
        h('div', { class: 'bas' }, h('span', { class: 'simge' }, p.simge),
          h('div', { style: { flex: 1 } }, h('h3', {}, p.ad), h('div', { class: 'alt' }, p.aktif ? `Bu hafta ${String(yap).replace('.', ',')}/${top} · ${p.gorevler.length} görev` : 'Durduruldu')),
          ikon('sag', 20)),
        h('div', { class: 'kota' }, kota.map((k) => h('div', { class: 'kota-sira' }, h('span', { class: 'ad' }, k.gorev.ad),
          h('span', { class: 'soluk kucuk' }, k.gorev.gunler.map((x) => M.KISA[x]).join(' ')),
          h('span', { class: 'cubuk', style: { width: '24%' } }, h('i', { style: { width: `${Math.min(100, (k.yapilan / Math.max(1, k.hedef)) * 100)}%` } }))))));
      for (const g of p.gorevler.filter((x) => x.aylikSinir)) {
        const s = M.aylikSayac(v, p, g, b);
        kart.append(h('div', { class: 'sayac' }, h('b', {}, `${s.kullanilan}/${s.sinir}`), h('span', {}, `${g.ad.toLowerCase()} bu ay yapıldı`, h('br'), h('span', { class: 'soluk' }, `${s.sinir - s.kullanilan} hakkın var · ay bitimine ${s.kalanGun} gün`))));
      }
      sayfa.append(kart);
    }
    sayfa.append(h('p', { class: 'soluk kucuk', style: { margin: '6px 4px 0' } }, '💡 Yakında: Verki ile konuşarak plan kurabileceksin.'));
    kok.append(sayfa);
  }

  const RENKLER = ['#3b6cf6', '#7c5cff', '#e0559b', '#ef6b3a', '#e3a008', '#1c9a5e', '#0ea5a5', '#64748b'];
  const SIMGELER = ['🇬🇧', '📚', '🏃', '🏋️', '🧘', '📖', '🕌', '✍️', '🎸', '🧮', '💧', '🥗', '😴', '🧹', '💻', '⭐'];

  function planFormu(p) {
    const yeni = !p;
    const taslak = p ? JSON.parse(JSON.stringify(p)) : { ad: '', simge: '⭐', renk: RENKLER[1], gorevler: [{ ad: '', dk: 20, gunler: [0, 2, 4], aciklama: '' }] };
    const ad = h('input', { class: 'girdi', placeholder: 'Örn. Sabah sporu', value: taslak.ad, maxlength: 40 });
    const renkler = h('div', { class: 'renkler' });
    const simgeler = h('div', { class: 'simgeler' });
    const gorevKutu = h('div', {});
    const yenile = () => {
      renkler.replaceChildren(...RENKLER.map((r) => h('button', { type: 'button', class: `renk-sec${taslak.renk === r ? ' acik' : ''}`, '--renk': r, 'aria-label': 'Renk', onclick: () => { taslak.renk = r; yenile(); } })));
      simgeler.replaceChildren(...SIMGELER.map((s) => h('button', { type: 'button', class: `simge-sec${taslak.simge === s ? ' acik' : ''}`, onclick: () => { taslak.simge = s; yenile(); } }, s)));
      gorevKutu.replaceChildren(...taslak.gorevler.map((g, i) => {
        const gAd = h('input', { class: 'girdi', placeholder: 'Görev (örn. 30 dk koşu)', value: g.ad, maxlength: 50, oninput: (e) => { g.ad = e.target.value; } });
        const dk = h('input', { class: 'girdi', type: 'number', min: 1, max: 600, value: g.dk || '', style: { width: '90px', flex: 'none' }, oninput: (e) => { g.dk = +e.target.value; } });
        const gunler = h('div', { class: 'gunler' }, ...M.KISA.map((k, j) => h('button', { type: 'button', class: `secim${g.gunler.includes(j) ? ' acik' : ''}`, onclick: () => { g.gunler = g.gunler.includes(j) ? g.gunler.filter((x) => x !== j) : [...g.gunler, j]; yenile(); } }, k)));
        const acik = h('textarea', { class: 'girdi', placeholder: 'Nasıl yapacaksın? (isteğe bağlı)', maxlength: 300, oninput: (e) => { g.aciklama = e.target.value; } }, g.aciklama || '');
        const sinir = h('input', { class: 'girdi', type: 'number', min: 1, max: 60, placeholder: 'Yok', value: g.aylikSinir || '', oninput: (e) => { g.aylikSinir = +e.target.value || undefined; } });
        const kisaDug = h('button', { type: 'button', class: `dug${g.kisalmaz ? ' acik' : ''}`, onclick: () => { g.kisalmaz = !g.kisalmaz; yenile(); } });
        return h('div', { class: 'gorev-kutu' },
          h('div', { class: 'ust-sira' }, gAd, dk, h('span', { class: 'soluk kucuk' }, 'dk'),
            taslak.gorevler.length > 1 ? h('button', { type: 'button', class: 'sil', 'aria-label': 'Görevi sil', onclick: () => { taslak.gorevler.splice(i, 1); yenile(); } }, ikon('sil', 18)) : null),
          gunler,
          h('details', { class: 'ayrinti' }, h('summary', {}, 'Ayrıntılar'),
            h('div', { style: { marginTop: '10px' } }, acik,
              h('div', { class: 'alan', style: { marginTop: '12px' } }, h('label', {}, 'Aylık sınır (örn. ayda 12 canlı ders)'), sinir),
              h('div', { class: 'anahtar' }, h('span', { class: 'yazi' }, h('b', {}, 'Kısaltılamaz'), h('span', {}, '"Kısa yaptım (5 dk)" seçeneği çıkmasın')), kisaDug))));
      }));
    };
    yenile();
    const kaydetPlan = () => {
      taslak.ad = ad.value.trim();
      taslak.gorevler = taslak.gorevler.filter((g) => g.ad.trim() && g.gunler.length).map((g) => ({ ...g, ad: g.ad.trim() }));
      if (!taslak.ad) { ad.focus(); ad.style.borderColor = 'var(--kirmizi)'; return; }
      if (!taslak.gorevler.length) { yudum('En az bir görev yaz ve gün seç'); return; }
      tabakaKapat();
      degistir(() => { if (yeni) M.planEkle(v, taslak, bugun()); else M.planGuncelle(v, p.id, taslak, bugun()); }, yeni ? `${taslak.simge} ${taslak.ad} planı hazır!` : 'Plan güncellendi');
    };
    tabaka([
      h('h2', {}, yeni ? 'Yeni plan' : 'Planı düzenle'),
      h('p', { class: 'aciklama' }, 'Her görev için günleri seç. Haftalık hedefin, seçtiğin gün sayısı kadar olur.'),
      h('div', { class: 'alan' }, h('label', {}, 'Planın adı'), ad),
      h('div', { class: 'alan' }, h('div', { class: 'lbl' }, 'Simge'), simgeler),
      h('div', { class: 'alan' }, h('div', { class: 'lbl' }, 'Renk'), renkler),
      h('div', { class: 'alan' }, h('div', { class: 'lbl' }, 'Görevler'), gorevKutu,
        h('button', { class: 'dugme ikincil tam', type: 'button', onclick: () => { taslak.gorevler.push({ ad: '', dk: 20, gunler: [], aciklama: '' }); yenile(); } }, '+ Görev ekle')),
      h('button', { class: 'dugme tam', type: 'button', onclick: kaydetPlan }, yeni ? 'Planı kur' : 'Kaydet'),
      !yeni ? h('div', { class: 'dugme-sira' },
        h('button', { class: 'dugme sade', type: 'button', onclick: () => { tabakaKapat(); degistir(() => { p.aktif = !p.aktif; if (p.aktif) p.baslangic = bugun() > p.baslangic ? p.baslangic : bugun(); }, p.aktif ? 'Plan durduruldu' : 'Plan yeniden başladı'); } }, p.aktif ? '⏸️ Durdur' : '▶️ Başlat'),
        h('button', { class: 'dugme tehlike', type: 'button', onclick: () => planSil(p) }, 'Sil')) : null,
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
    sayfa.append(h('header', { class: 'ust' }, h('div', {}, h('div', { class: 'tarih' }, 'Ayarlar'), h('h1', {}, 'iPlan ve sen'))));

    const panel = h('div', {});
    const yenilePanel = () => panel.replaceChildren(izinPaneli(yenilePanel));
    yenilePanel();
    window.iplanIzinYenile = yenilePanel;
    sayfa.append(h('div', { class: 'kart-baslik' }, h('h2', {}, 'Bildirimler')), h('div', { class: 'kart' }, panel));

    const saatSatiri = (simge, ad, alt, anahtar) => h('div', { class: 'satir' }, h('span', { class: 'ikon' }, simge), h('span', { class: 'yazi' }, h('b', {}, ad), h('span', {}, alt)),
      h('input', { type: 'time', value: v.ayar[anahtar], onchange: (e) => { if (e.target.value) degistir(() => { v.ayar[anahtar] = e.target.value; }, 'Saat kaydedildi', false); } }));
    const sayiSecim = (degerler, anahtar, ek) => h('div', { class: 'secimler' }, ...degerler.map((d) => h('button', { type: 'button', class: `secim${v.ayar[anahtar] === d ? ' acik' : ''}`, onclick: () => degistir(() => { v.ayar[anahtar] = d; }) }, `${d}${ek}`)));
    const ozetDug = h('button', { type: 'button', class: `dug${v.ayar.ozet ? ' acik' : ''}`, onclick: () => degistir(() => { v.ayar.ozet = !v.ayar.ozet; }) });
    sayfa.append(h('div', { class: 'kart-baslik' }, h('h2', {}, 'Hatırlatma saatleri')),
      h('div', { class: 'kart' },
        saatSatiri('☀️', 'Gün içi', 'Günün işleri ve notları', 'ogle'),
        saatSatiri('🌙', 'Akşam', '"Yaptın mı?" sorusu', 'aksam'),
        h('div', { class: 'satir', style: { display: 'block' } }, h('div', { class: 'yazi', style: { marginBottom: '10px' } }, h('b', {}, '🏠 Eve geldim'), h('span', {}, ' · kaç dakika sonra hatırlatayım?')), sayiSecim([15, 30, 45, 60], 'eveDk', ' dk')),
        h('div', { class: 'satir', style: { display: 'block' } }, h('div', { class: 'yazi', style: { marginBottom: '10px' } }, h('b', {}, '📦 Günlük iş sınırı'), h('span', {}, ' · bir güne en fazla kaç iş')), sayiSecim([1, 2, 3, 4], 'gunlukSinir', ' iş')),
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
        h('div', { class: 'satir' }, h('span', { class: 'ikon' }, '📱'), h('span', { class: 'yazi' }, h('b', {}, 'iPlan'), h('span', {}, K.telefon ? `Sürüm 1.${kod}${yapi.oe ? ' · Open English' : ''}` : 'Tarayıcı önizlemesi')),
          yeniSurum ? h('button', { class: 'dugme', type: 'button', style: { minHeight: '40px', padding: '0 14px' }, onclick: indir }, 'Güncelle') : h('span', { class: 'durum iyi' }, 'Güncel')),
        h('p', { class: 'soluk kucuk', style: { marginTop: '8px' } }, 'Verilerin sadece bu telefonda durur. Kimseyle paylaşılmaz.')));
    kok.append(sayfa);
  }

  function yedekAl() {
    K.paylas(`iplan-yedek-${bugun()}.json`, JSON.stringify(v, null, 1));
    degistir(() => { v.sonYedek = bugun(); }, 'Yedek hazır. Kendine WhatsApp\'tan ya da Drive\'a gönder.', false);
  }
  function yedekYukle(e) {
    const f = e.target.files && e.target.files[0];
    if (!f) return;
    f.text().then((s) => {
      let y;
      try { y = JSON.parse(s); } catch (x) { yudum('Bu dosya bir iPlan yedeği değil'); return; }
      if (!y || !Array.isArray(y.planlar) || !y.ayar) { yudum('Bu dosya bir iPlan yedeği değil'); return; }
      tabaka([h('h2', {}, 'Yedek yüklensin mi?'), h('p', { class: 'aciklama' }, `${y.planlar.length} plan ve ${(y.notlar || []).length} not var. Şu anki verilerin yerine geçer.`),
        h('button', { class: 'dugme tam', type: 'button', onclick: () => { tabakaKapat(); degistir(() => { v = { ...M.yeniVeri(bugun()), ...y, kurulum: true }; M.gunDonumu(v, bugun()); }, 'Yedek yüklendi'); } }, 'Evet, yükle'),
        h('button', { class: 'dugme sade tam', type: 'button', style: { marginTop: '10px' }, onclick: () => tabakaKapat() }, 'Vazgeç')]);
    });
    e.target.value = '';
  }

  function indir() { K.disAc(INDIR + (yapi.oe ? 'iplan-oe.apk' : 'iplan.apk')); }

  // =====================================================================
  // ana çizim
  // =====================================================================
  const SEKMELER = [['bugun', 'Bugün'], ['hafta', 'Hafta'], ['takvim', 'Takvim'], ['planlar', 'Planlar'], ['ayarlar', 'Ayarlar']];
  const SEKME_IKON = { bugun: 'bugun', hafta: 'hafta', takvim: 'takvim', planlar: 'plan', ayarlar: 'ayar' };
  function menuCiz() {
    const menu = document.getElementById('menu');
    menu.classList.toggle('gizli', !v.kurulum);
    const sorun = bildirimSorunu() || !!yeniSurum;
    menu.firstChild.replaceChildren(...SEKMELER.map(([k, ad]) => h('button', { type: 'button', class: ekran === k ? 'acik' : '', onclick: () => { if (ekran === k) { window.scrollTo({ top: 0, behavior: 'smooth' }); return; } ekran = k; if (k === 'hafta') haftaKay = 0; window.scrollTo(0, 0); ciz(); } },
      h('span', { class: 'kap' }, ikon(SEKME_IKON[k], 24), k === 'ayarlar' && sorun ? h('i', { class: 'nokta' }) : null), ad)));
  }

  function ciz() {
    const kok = document.getElementById('kok');
    const y = window.scrollY;
    kok.replaceChildren();
    if (!v.kurulum) kurulumCiz(kok);
    else ({ bugun: bugunCiz, hafta: haftaCiz, takvim: takvimCiz, planlar: planlarCiz, ayarlar: ayarlarCiz }[ekran] || bugunCiz)(kok);
    menuCiz();
    window.scrollTo(0, y);
  }

  /** Uygulama açılınca ya da öne gelince: bildirimden basılanları uygula, günü çevir, hatırlatmaları yenile. */
  function tazele() {
    const olaylar = K.olaylariAl();
    if (olaylar.length) M.olaylariUygula(v, olaylar);
    M.gunDonumu(v, bugun());
    kaydet();
    ciz();
    if (window.iplanIzinYenile) try { window.iplanIzinYenile(); } catch (e) { /* ekran değişti */ }
  }
  window.iplanDondu = tazele;
  /** Geri tuşu: açık bir pencere varsa onu kapat, yoksa uygulamayı arka plana al. */
  window.iplanGeri = () => { if (acikTabaka) { tabakaKapat(); return true; } if (v && v.kurulum && ekran !== 'bugun') { ekran = 'bugun'; ciz(); return true; } return false; };
  window.iplanAc = (e) => { if (e && v.kurulum) { ekran = e; ciz(); } };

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
    v = K.veriOku();
    if (!v || !v.ayar) {
      v = M.yeniVeri(bugun());
      if (yapi.oe) v.planlar.push(M.oePlani(bugun()));
    }
    const tema = params.get('tema'); if (tema) document.documentElement.dataset.tema = tema;
    if (params.has('demo')) demoVeri();
    tazele();
    surumDenetle();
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
  document.addEventListener('keydown', (e) => { if (e.key === 'Escape') tabakaKapat(); });
  basla();
})();
