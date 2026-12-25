#!/usr/bin/env python3
"""Comprueba que cada idioma tiene todas las frases, con los mismos huecos, y que el código no usa ninguna sin traducir."""
import pathlib, re, sys
main = pathlib.Path(__file__).parent / 'app/src/main'
read = lambda f: f.read_text(encoding='utf-8').splitlines()
es, bad = read(main / 'assets/idiomas/es.txt'), []
holes = lambda s: sorted(re.findall(r'\{\d\}', s))
for f in sorted((main / 'assets/idiomas').glob('*.txt')):
    t = read(f)
    if len(t) != len(es): bad.append(f'{f.name}: {len(t)} frases, deberían ser {len(es)}'); continue
    for n, (a, b) in enumerate(zip(es, t), 1):
        if not b.strip() or holes(a) != holes(b) or a.count(r'\n') != b.count(r'\n'): bad.append(f'{f.name}, línea {n}: {b!r}')
for f in (main / 'java').rglob('*.java'):
    for k in re.findall(r'T\.r\("((?:[^"\\]|\\.)*)"', f.read_text(encoding='utf-8')):
        if k not in es: bad.append(f'{f.name}: sin traducir: {k}')
print('\n'.join(bad) or f'Idiomas correctos: {len(es)} frases'); sys.exit(bool(bad))
