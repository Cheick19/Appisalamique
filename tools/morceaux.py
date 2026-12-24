"""Découpe les textes à apprendre en morceaux : "parts" = [[mots arabes, mots de la phonétique], ...].

Les textes ne sont pas modifiés. Lancer depuis la racine ; --voir affiche le résultat.
"""
import json
import re
import sys
import unicodedata

PATH = 'app/src/main/assets/textes.json'

# Découpage à la main quand la ponctuation de l'arabe et de la phonétique ne se correspondent pas.
# Chaque ligne donne le début d'un nouveau morceau : en arabe, sans voyelles, puis en phonétique.
MANUAL = {
    'qunut': ['ونخنع لك|wa nakhnaʿu', 'اللهم اياك|Allâhumma iyyâka', 'واليك نسعى|wa ilayka', 'نرجو|narjû', 'ان عذابك|inna'],
    'tashahhud': ['السلام عليك|As-salâmu ʿalayka', 'السلام علينا|As-salâmu ʿalaynâ', 'اشهد|Ash-hadu', 'واشهد|wa ash-hadu'],
    'salat_nabi': ['كما صليت|kamâ sallayta', 'وبارك|wa bârik', 'كما باركت|kamâ bârakta', 'انك|innaka'],
    'baqara_fin': [
        'كل|Kullun', 'لا نفرق|Lâ nufarriqu', 'وقالوا|Wa qâlû', 'لا يكلف|Lâ yukallifu', 'لها|Lahâ', 'ربنا لا|Rabbanâ lâ',
        'ربنا ولا تحمل|Rabbanâ wa lâ tahmil', 'ربنا ولا|Rabbanâ wa lâ tuhammilnâ', 'واعف|Waʿfu', 'انت مولىنا|Anta',
    ],
    'bika_matin': ['وبك نحيا|wa bika nahyâ'],
    'bika_soir': ['وبك نحيا|wa bika nahyâ'],
    'bismillah_protege': ['شيء|shay\'un', 'وهو|wa huwa'],
    'afiya': [
        'اللهم اني اسالك العفو|Allâhumma innî as\'aluka l-ʿafwa', 'اللهم استر|Allâhumma stur', 'اللهم احفظني|Allâhumma hfadhnî',
        'وعن يميني|wa ʿan yamînî', 'واعوذ|wa aʿûdhu',
    ],
    'iftar': ['وثبت|wa thabata'],
    'reveil': ['بعد|baʿda'],
    'safa_dhikr': ['له الملك|lahu l-mulku', 'لا اله الا الله وحده، انجز|Lâ ilâha illa llâhu wahdah,', 'ونصر|wa nasara'],
    'retour': ['صدق|Sadaqa', 'ونصر|wa nasara'],
    'rabbana_atina': ['وفي|wa fi', 'وقنا|wa qinâ'],
    'rabbi_ghfir': ['انك|innaka'],
    'q_tuzigh': ['وهب|wa hab', 'انك|innaka'],
    'q_amanna': ['وقنا|wa qinâ'],
    'q_thabbit': ['واسرافنا|wa isrâfanâ'],
    'q_zalamna': ['وان|wa in'],
    'q_kahf': ['وهيئ|wa hayyi\''],
    'q_sadri': ['ويسر|wa yassir', 'واحلل|wa hlul'],
    'q_hamazat': ['واعوذ|wa aʿûdhu'],
    'q_famille': ['واجعلنا|wa jʿalnâ'],
    'q_ikhwan': ['ولا|wa lâ', 'ربنا انك|rabbanâ innaka'],
    'karb': ['لا اله الا الله رب العرش|Lâ ilâha illa llâhu rabbu l-ʿarshi', 'لا اله الا الله رب السموات،|Lâ ilâha illa llâhu rabbu s-samâwâti'],
    'rahmataka': ['فلا|fa-lâ', 'واصلح|wa aslih', 'لا اله|lâ ilâha'],
    'halal': ['واغنني|wa aghninî'],
}


def bare(word):
    word = ''.join(c for c in word if unicodedata.category(c) != 'Mn' and c != '\u0640')
    return re.sub('[أإآٱ]', 'ا', word)


def manual(words, starts, key):
    """Longueur des morceaux de [words] qui commencent à chacun des [starts]."""
    out, at = [], 0
    for start in starts:
        start = start.split()
        i = next(i for i in range(at + 1, len(words)) if [key(w) for w in words[i:i + len(start)]] == start)
        out.append(i - at)
        at = i
    return out + [len(words) - at]


def counts(text, ends, mark=None):
    """Nombre de mots de chaque morceau ; [mark] est un signe isolé, rattaché au morceau qui précède."""
    out, n = [], 0
    for word in text.split():
        if word in (mark or []) and n == 0 and out:
            out[-1] += 1
            continue
        n += 1
        if re.search(ends, word):
            out.append(n)
            n = 0
    return out + ([n] if n else [])


def parts(t):
    arabic, phonetic = t['arabic'].split(), t['phonetic'].split()
    if t['id'] in MANUAL:
        starts = [m.split('|') for m in MANUAL[t['id']]]
        a = manual(arabic, [x for x, _ in starts], bare)
        return [list(c) for c in zip(a, manual(phonetic, [y for _, y in starts], str))]
    if 'surah' in t:
        a, p = counts(t['arabic'], '\u06dd'), counts(t['phonetic'], r'\.$')
    else:
        a, p = counts(t['arabic'], '[،.\u06d6-\u06dc\u06dd]$', '\u06dd'), counts(t['phonetic'], '[,.]$')
    if len(a) != len(p):
        if len(arabic) > 8:
            print('À découper à la main :', t['id'], a, p)
        return []
    out = []
    for x, y in zip(a, p):
        # Les tout petits morceaux se rejoignent, sauf entre deux versets.
        if out and 'surah' not in t and (x < 4 or out[-1][0] < 4) and out[-1][0] + x <= 9:
            out[-1][0] += x
            out[-1][1] += y
        else:
            out.append([x, y])
    return out


raw = open(PATH, encoding='utf8').read()
texts = json.loads(raw)
for t in texts:
    t.pop('parts', None)
    cut = parts(t)
    if len(cut) < 2:
        continue
    assert all(a > 0 and p > 0 for a, p in cut), t['id']
    assert [sum(c) for c in zip(*cut)] == [len(t['arabic'].split()), len(t['phonetic'].split())], t['id']
    t['parts'] = cut
    if '--voir' in sys.argv:
        print('#', t['id'])
        arabic, phonetic = t['arabic'].split(), t['phonetic'].split()
        for a, p in cut:
            print('  ', ' '.join(arabic[:a]), '|', ' '.join(phonetic[:p]))
            arabic, phonetic = arabic[a:], phonetic[p:]
text = json.dumps(texts, ensure_ascii=False, indent=2)
text = re.sub(r'\[\s*(\d+),\s*(\d+)\s*\]', r'[\1, \2]', text)
open(PATH, 'w', encoding='utf8').write(text + ('\n' if raw.endswith('\n') else ''))
