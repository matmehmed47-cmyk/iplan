/* Telefonla konuşan köprü. Telefonda Android'in kendi parçalarını, tarayıcıda (önizleme) basit yedeklerini kullanır. */
window.Kopru = (() => {
  const A = window.Android;
  const json = (s, yedek) => { try { return s ? JSON.parse(s) : yedek; } catch (e) { return yedek; } };
  if (A) {
    return {
      telefon: true,
      veriOku: () => json(A.veriOku(), null),
      veriHam: () => String(A.veriOku() || ''),
      veriOnceki: () => (typeof A.veriOnceki === 'function' ? String(A.veriOnceki() || '') : ''),
      veriYaz: (s) => A.veriYaz(s),
      olaylariAl: () => json(A.olaylariAl(), []),
      kacanlar: () => (typeof A.kacanlar === 'function' ? Number(A.kacanlar()) || 0 : 0),
      acildi: () => { if (typeof A.acildi === 'function') A.acildi(); },
      alarmlariKur: (s) => A.alarmlariKur(s),
      durum: () => json(A.bildirimDurum(), {}),
      bildirimIste: () => A.bildirimIste(),
      bildirimAyarAc: () => A.bildirimAyarAc(),
      tamAlarmAc: () => A.tamAlarmAc(),
      pilAc: () => A.pilAc(),
      otoBaslatAc: () => A.otoBaslatAc(),
      uygulamaAyarAc: () => A.uygulamaAyarAc(),
      deneme: () => A.denemeBildirim(),
      paylas: (ad, metin) => A.paylas(ad, metin),
      surumKodu: () => Number(A.surumKodu()) || 0,
      disAc: (u) => A.disAc(u),
      arayuzSurumu: () => (typeof A.arayuzSurumu === 'function' ? String(A.arayuzSurumu() || '') : ''),
      sesVar: typeof A.sesBaslat === 'function',
      sesBaslat: () => A.sesBaslat(),
      sesCanli: typeof A.sesDurdur === 'function',
      sesIpucu: (j) => (typeof A.sesIpucu === 'function' ? A.sesIpucu(j) : null),
      sesDurdur: () => (typeof A.sesDurdur === 'function' ? A.sesDurdur() : null),
    };
  }
  const ANAHTAR = 'iplan-veri';
  return {
    telefon: false,
    veriOku: () => { try { return json(localStorage.getItem(ANAHTAR), null); } catch (e) { return null; } },
    veriHam: () => { try { return localStorage.getItem(ANAHTAR) || ''; } catch (e) { return ''; } },
    veriOnceki: () => { try { return localStorage.getItem(ANAHTAR + '-onceki') || ''; } catch (e) { return ''; } },
    veriYaz: (s) => { try { const e = localStorage.getItem(ANAHTAR); if (e) { try { JSON.parse(e); localStorage.setItem(ANAHTAR + '-onceki', e); } catch (x) { /* bozuk */ } } localStorage.setItem(ANAHTAR, s); } catch (e) { /* gizli pencere */ } },
    olaylariAl: () => [],
    alarmlariKur: (s) => { window.sonAlarmlar = json(s, []); },
    durum: () => ({ web: true, izin: true, tamAlarm: true, pil: true, marka: 'tarayıcı' }),
    bildirimIste: () => {}, bildirimAyarAc: () => {}, tamAlarmAc: () => {}, pilAc: () => {}, otoBaslatAc: () => false, uygulamaAyarAc: () => {},
    deneme: () => {},
    paylas: (ad, metin) => {
      const a = document.createElement('a');
      a.href = URL.createObjectURL(new Blob([metin], { type: 'application/json' }));
      a.download = ad; document.body.appendChild(a); a.click(); a.remove();
    },
    surumKodu: () => 0,
    disAc: (u) => window.open(u, '_blank'),
    arayuzSurumu: () => '',
    sesVar: false,
    sesBaslat: () => false,
    sesCanli: false,
    sesIpucu: () => {},
    sesDurdur: () => {},
  };
})();
