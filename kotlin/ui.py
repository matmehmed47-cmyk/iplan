#!/usr/bin/env python3
"""Ekrandaki öğeyi yazısına göre bulur: python3 ui.py u.xml "Kaydet" -> "x y" (yoksa çıkış 1)."""
import re, sys, xml.etree.ElementTree as ET
dosya, aranan = sys.argv[1], sys.argv[2]
tam = len(sys.argv) > 3 and sys.argv[3] == "tam"
try:
    kok = ET.parse(dosya).getroot()
except Exception:
    sys.exit(1)
for n in kok.iter("node"):
    for k in ("text", "content-desc", "hint"):
        t = n.get(k) or ""
        if (t == aranan) if tam else (aranan in t):
            m = re.findall(r"\d+", n.get("bounds", ""))
            if len(m) == 4:
                x1, y1, x2, y2 = map(int, m)
                if x2 > x1 and y2 > y1:
                    print((x1 + x2) // 2, (y1 + y2) // 2); sys.exit(0)
sys.exit(1)
