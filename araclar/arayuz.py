"""Ekran dosyalarının listesini ve parmak izini (sürüm) arayuz.json'a yazar.
Telefon bu dosyaya bakıp yeni tasarım var mı anlar. Kullanım: python3 araclar/arayuz.py web"""
import hashlib, json, os, sys

kok = sys.argv[1]
HARIC_DOSYA = {'surum.json', 'arayuz.json', 'yapi.json', 'kopru.txt'}
HARIC_KLASOR = {'tasarim', 'kararli', 'sayfa'}  # sayfa: gizlilik politikası gibi düz sayfalar, telefona inmez
dosyalar = []
for yer, klasorler, adlar in os.walk(kok):
    klasorler[:] = sorted(k for k in klasorler if k not in HARIC_KLASOR)
    for ad in adlar:
        yol = os.path.relpath(os.path.join(yer, ad), kok).replace(os.sep, '/')
        if yol not in HARIC_DOSYA:
            dosyalar.append(yol)
dosyalar.sort()
iz = hashlib.sha256()
for d in dosyalar:
    iz.update(d.encode())
    with open(os.path.join(kok, d), 'rb') as f:
        iz.update(f.read())
kopru = int(open(os.path.join(kok, 'kopru.txt')).read().strip())
with open(os.path.join(kok, 'arayuz.json'), 'w') as f:
    json.dump({'surum': iz.hexdigest()[:16], 'kopru': kopru, 'dosyalar': dosyalar}, f)
print('arayuz.json:', iz.hexdigest()[:16], len(dosyalar), 'dosya')
