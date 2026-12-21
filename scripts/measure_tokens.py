#!/usr/bin/env python3
"""Uppskattar hur många tokens Plugin Hubs granskningsbot räknar för pluginets källkod.

Boten räknar källkoden utan kommentarer; resurser, tester och README räknas inte.
Gränsen för automatisk granskning är 200 000 tokens. Vårt mål är högst 180 000 (D45).

Körs före varje release (se docs/PROCESS.md). Bara Pythons standardbibliotek; skriptet
ligger utanför src/main och påverkar varken bygget eller pluginet.

    python scripts/measure_tokens.py                 # arbetskatalogen
    python scripts/measure_tokens.py --ref main      # en commit, gren eller tagg
    python scripts/measure_tokens.py --base main     # jämför arbetskatalogen med main
    python scripts/measure_tokens.py --top 40 --fail-over 180000

Metod: kommentarer tas bort (strängar lämnas orörda). Resten delas i lexem: varje del av ett
identifierarnamn (camelCase, versaler, siffror) är en token plus en per nio tecken utöver det
första, tal en per tre siffror, varje skiljetecken en token och varje radbrytning med indrag en
token. Summan delas med CALIBRATION.

Kalibrering (december 2026): botens siffra för 1.3.0 (dc57e97, "208k") ger CALIBRATION.
Samma metod mot sju andra plugins som boten mätt hamnar inom -2 % av botens siffra
(on-rate 201k, runealytics 223k och 205k, clue-helper 203k, creators-kit 261k,
reimagined-world-map 203k), utom shortest-path (208k) där den ger 12 % för lite.
Räkna därför med ungefär ±2 % för den här kodbasen; skillnader mellan två versioner av
samma kod är säkrare än den absoluta siffran.
"""

import argparse
import os
import re
import subprocess
import sys

SOURCE_ROOT = 'src/main/java'
PACKAGE_ROOT = 'src/main/java/com/gielinorgoals'
LIMIT = 200_000
GOAL = 180_000

# Lexem i dc57e97 (1.3.0) delat med botens 208 000.
CALIBRATION = 1.2235

_LEXEME = re.compile(r'[A-Za-z_$][A-Za-z0-9_$]*|\d+|\s+|[^\w\s]+', re.S)
_NAME_PART = re.compile(r'[A-Z]+(?![a-z])|[A-Z]?[a-z]+|\d+|_+|\$')


def strip_comments(source):
    """Tar bort // och /* */ men inte innehåll i strängar och tecken."""
    out = []
    i = 0
    n = len(source)
    while i < n:
        c = source[i]
        if c == '/' and source.startswith('//', i):
            end = source.find('\n', i)
            i = n if end < 0 else end
        elif c == '/' and source.startswith('/*', i):
            end = source.find('*/', i + 2)
            i = n if end < 0 else end + 2
        elif c == '"' and source.startswith('"""', i):
            end = source.find('"""', i + 3)
            end = n if end < 0 else end + 3
            out.append(source[i:end])
            i = end
        elif c == '"' or c == "'":
            j = i + 1
            while j < n and source[j] != c and source[j] != '\n':
                j += 2 if source[j] == '\\' else 1
            out.append(source[i:j + 1])
            i = j + 1
        else:
            out.append(c)
            i += 1
    return ''.join(out)


def lexemes(code):
    """Råa lexem i kod utan kommentarer (före kalibrering)."""
    count = 0
    for match in _LEXEME.finditer(code):
        text = match.group()
        first = text[0]
        if first.isspace():
            if '\n' in text:
                count += 1
        elif first.isalpha() or first in '_$':
            for part in _NAME_PART.findall(text):
                count += 1 + (len(part) - 1) // 9
        elif first.isdigit():
            count += (len(text) + 2) // 3
        else:
            count += len(text)
    return count


def estimate(source):
    return lexemes(strip_comments(source)) / CALIBRATION


def _git(args):
    return subprocess.run(['git'] + args, check=True, capture_output=True).stdout


def read_sources(ref):
    """Ger {sökväg: källkod} för alla .java under src/main/java, i arbetskatalogen eller en ref."""
    files = {}
    if ref is None:
        for directory, _, names in os.walk(SOURCE_ROOT):
            for name in names:
                if name.endswith('.java'):
                    path = os.path.join(directory, name).replace(os.sep, '/')
                    with open(path, encoding='utf-8') as f:
                        files[path] = f.read()
    else:
        listing = _git(['ls-tree', '-r', '--name-only', ref, '--', SOURCE_ROOT]).decode('utf-8')
        for path in listing.splitlines():
            if path.endswith('.java'):
                files[path] = _git(['show', '%s:%s' % (ref, path)]).decode('utf-8')
    return files


def package_of(path):
    if not path.startswith(PACKAGE_ROOT + '/'):
        return '(annat)'
    rest = path[len(PACKAGE_ROOT) + 1:]
    return rest.split('/')[0] if '/' in rest else '(rot)'


def measure(ref):
    return {path: estimate(source) for path, source in read_sources(ref).items()}


def by_package(sizes):
    packages = {}
    for path, size in sizes.items():
        key = package_of(path)
        packages[key] = packages.get(key, 0) + size
    return packages


def short(path):
    return path[len(PACKAGE_ROOT) + 1:] if path.startswith(PACKAGE_ROOT + '/') else path


def fmt(value):
    return format(round(value), ',').replace(',', ' ')


def fmt_delta(value):
    sign = '+' if value > 0 else ('-' if value < 0 else '+-')
    return sign + fmt(abs(value))


def print_table(title, rows, base_rows):
    print('\n### ' + title + '\n')
    if base_rows is None:
        print('| | Tokens |\n|---|---:|')
        for name, size in rows:
            print('| %s | %s |' % (name, fmt(size)))
    else:
        print('| | Före | Efter | Skillnad |\n|---|---:|---:|---:|')
        for name, size in rows:
            before = base_rows.get(name, 0)
            print('| %s | %s | %s | %s |' % (name, fmt(before), fmt(size), fmt_delta(size - before)))


def main():
    parser = argparse.ArgumentParser(description='Uppskattar Plugin Hubs tokenräkning för src/main/java.')
    parser.add_argument('--ref', help='git-ref att mäta (standard: arbetskatalogen)')
    parser.add_argument('--base', help='git-ref att jämföra med')
    parser.add_argument('--top', type=int, default=25, help='antal filer i fillistan (standard 25)')
    parser.add_argument('--fail-over', type=int, help='avsluta med kod 1 om summan är över värdet')
    args = parser.parse_args()
    sys.stdout.reconfigure(encoding='utf-8')

    root = _git(['rev-parse', '--show-toplevel']).decode('utf-8').strip()
    os.chdir(root)

    sizes = measure(args.ref)
    base = measure(args.base) if args.base else None
    total = sum(sizes.values())

    label = args.ref or 'arbetskatalogen'
    print('## Tokens i %s (uppskattning, ±2 %%)\n' % label)
    if base is not None:
        base_total = sum(base.values())
        print('**%s** tokens (%s: %s, %s)' % (fmt(total), args.base, fmt(base_total),
                                              fmt_delta(total - base_total)))
    else:
        print('**%s** tokens' % fmt(total))
    print('\nGräns %s, mål %s: %s till gränsen, %s till målet.' % (
        fmt(LIMIT), fmt(GOAL), fmt_delta(LIMIT - total), fmt_delta(GOAL - total)))

    packages = sorted(by_package(sizes).items(), key=lambda kv: -kv[1])
    print_table('Per paket', packages, by_package(base) if base is not None else None)

    files = sorted(sizes.items(), key=lambda kv: -kv[1])[:args.top]
    print_table('Största filerna (topp %d)' % args.top, [(short(p), s) for p, s in files],
                {short(p): s for p, s in base.items()} if base is not None else None)

    if args.fail_over is not None and total > args.fail_over:
        print('\nÖver %s.' % fmt(args.fail_over))
        return 1
    return 0


if __name__ == '__main__':
    sys.exit(main())
