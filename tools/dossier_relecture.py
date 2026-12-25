"""Fabrique le dossier de relecture à partir des textes réellement affichés par l'application.

    python3 tools/dossier_relecture.py SORTIE     écrit deux PDF : le dossier complet et les questions seules

Les numéros (A1, D42…) suivent l'ordre des fichiers : garder le PDF envoyé pour lire les réponses du relecteur.
"""
import html, json, re, subprocess, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / 'app/src/main/assets'
VERSION = re.search(r'versionName = "([^"]+)"', (ROOT / 'app/build.gradle.kts').read_text()).group(1)
load = lambda name: json.loads((ASSETS / name).read_text())
STRINGS = {n: t.replace("\\'", "'").replace('\\n', '\n').replace('&amp;', '&') for n, t in
           re.findall(r'<string name="([^"]+)">(.*?)</string>', (ROOT / 'app/src/main/res/values/strings.xml').read_text(), re.S)}
TEXTS = {t['id']: t for t in load('textes.json')}
DRAWINGS = load('dessins.json')
SURAHS = {s['id']: s for s in load('coran/sourates.json')}
FRENCH = load('coran/traduction.json')['surahs']
QURAN = {}
for row in (ASSETS / 'coran/texte.txt').read_text().splitlines():
    part = row.split('|')
    if len(part) == 3:
        s, v = int(part[0]), int(part[1])
        # Comme dans l'application : la basmala d'ouverture est affichée à part.
        QURAN[s, v] = ' '.join(part[2].split()[4:]) if v == 1 and s not in (1, 9) else part[2]

RANKS = {'OBLIGATORY': 'Obligatoire', 'SUNNA': 'Sunna', 'RECOMMENDED': 'Recommandé'}
COLORS = {'body': '#2b3a8c', 'accent': '#a86a00', 'water': '#2f86c9', 'light': '#dde1fb', 'ground': '#c9cbd6'}


def esc(text): return html.escape(text or '').replace('\n', '<br>')


def drawing(names):
    out = ''
    for name in names:
        out += '<svg viewBox="0 0 160 100">'
        for p in DRAWINGS[name]:
            c = COLORS[p['c']]
            style = f'fill="none" stroke="{c}" stroke-width="{p["w"]}" stroke-linecap="round" stroke-linejoin="round"' if 'w' in p else f'fill="{c}"'
            out += f'<path d="{p["d"]}" {style}/>'
        out += '</svg>'
    return f'<div class="art">{out}</div>'


def verse(ref):
    surah, span = ref.split(':')
    ends = [int(x) for x in span.split('-')]
    numbers = range(ends[0], ends[-1] + 1)
    arabic = ' '.join(f'{QURAN[int(surah), n]} ﴿{str(n).translate(str.maketrans("0123456789", "٠١٢٣٤٥٦٧٨٩"))}﴾' for n in numbers)
    cells = [FRENCH[int(surah) - 1][n - 1] for n in numbers]
    french = ' '.join(re.sub(r'\[\d+\]', '', c[0] if isinstance(c, list) else c) for c in cells)
    return f'<div class="verse"><p class="ar">{arabic}</p><p>{esc(french)}</p><p class="src">Coran, {esc(SURAHS[int(surah)]["name"])} {ref}</p></div>'


class Part:
    def __init__(self, letter, title, intro):
        self.letter, self.title, self.intro, self.body, self.count, self.codes = letter, title, intro, '', 0, {}
        self.lesson = ''

    def head(self, title, summary=''):
        self.lesson = title
        self.body += f'<h3>{esc(title)}</h3>' + (f'<p class="sum">{esc(summary)}</p>' if summary else '')
        self.pending = title

    def item(self, title, text='', source=None, rank=None, extra='', art=()):
        self.count += 1
        code = f'{self.letter}{self.count}'
        for key in (title, (title, self.lesson)): self.codes.setdefault(key, code)
        if getattr(self, 'pending', None): self.codes.setdefault(self.pending, code); self.pending = None
        tag = f'<span class="rank">{RANKS[rank]}</span>' if rank else ''
        src = f'<p class="src">Source : {esc(source)}</p>' if source else ''
        body = f'<p>{esc(text)}</p>' if text else ''
        self.body += (f'<div class="item" id="{code}">{drawing(art) if art else ""}<div class="top"><b class="code">{code}</b><b class="t">{esc(title)}</b>{tag}'
                      f'<span class="tick"><i></i>Juste<i></i>À corriger</span></div>{body}{extra}{src}<div class="line">Remarque :</div></div>')


def guide(part, file):
    data = load(file)
    for lesson in data['lessons']:
        part.head((lesson['section'] + ' : ' if lesson.get('section') else '') + lesson['title'], lesson['summary'])
        part.lesson = lesson['title']
        for s in lesson['steps']:
            extra = verse(s['verse']) if s.get('verse') else ''
            if s.get('recite'):
                extra += '<p class="see">Textes récités : ' + ', '.join(f'{esc(TEXTS[r]["title"])} ({TEXT_CODES[r]})' for r in s['recite']) + '</p>'
            if s.get('counter'):
                extra += f'<p class="see">Compteur : {s["counter"]["total"]} {esc(s["counter"]["unit"].lower())}</p>'
            part.item(s['title'], s.get('body', ''), s.get('source'), s.get('rank'), extra, s.get('images', ()))
        if lesson.get('note'): part.item('Note de fin', lesson['note'])
    part.body += '<p class="sum">Ouvrages cités : ' + ' ; '.join(map(esc, data['sources'])) + '</p>'


# B d'abord : les autres parties renvoient à ses numéros.
B = Part('B', 'Textes à réciter', "Texte arabe, phonétique et sens. Merci de regarder l'écriture, les voyelles, la phonétique et la traduction. "
         "Les phonétiques, et les traductions hors Coran, ont été faites pour l'application.")
TEXT_CODES = {}
for t in TEXTS.values():
    extra = f'<p class="ar">{esc(t["arabic"])}</p><p><em>{esc(t["phonetic"])}</em></p><p>{esc(t["meaning"])}</p>'
    if t.get('footnotes'): extra += f'<p class="foot">{esc(t["footnotes"])}</p>'
    if t.get('note'): extra += f'<p class="see">Note affichée : {esc(t["note"])}</p>'
    B.item(t['title'], '', t['source'], None, extra)
    TEXT_CODES[t['id']] = f'B{B.count}'

A = Part('A', 'Apprendre à prier', "Guide malikite : ablutions, grand lavage, tayammum, prière et oublis. Les dessins sont ceux de l'application.")
guide(A, 'guide_malikite.json')

C = Part('C', 'Invocations du matin, du soir et du coucher', "Ordre, nombre de répétitions et sources. Les textes complets sont dans la partie B. « Version courte » : proposé aux débutants.")
for group in load('invocations.json')['sets']:
    C.head(group['title'], group['summary'])
    for i in group['items']:
        t = TEXTS[i['recite']]
        C.item(t['title'], i.get('hint', ''), i.get('source') or t['source'], None,
               f'<p class="see">{i["repeat"]} fois · texte {TEXT_CODES[i["recite"]]}' + (' · version courte' if i.get('essential') else '') + '</p>')

D = Part('D', "Parcours « Apprendre l'islam »", '63 leçons courtes et leurs questions. Les hadiths sont traduits ou résumés par nous. Dans les quiz, la bonne réponse est en gras.')
course = load('parcours.json')
for m in course['modules']:
    D.body += f'<h2 class="mod">{esc(m["title"])}</h2>'
    for lesson in m['lessons']:
        D.head(lesson['title'], lesson['summary'])
        for s in lesson['steps']:
            extra = verse(s['verse']) if s.get('verse') else ''
            if s.get('recite'):
                names = s['recite'] if isinstance(s['recite'], list) else [s['recite']]
                extra += '<p class="see">Textes récités : ' + ', '.join(f'{esc(TEXTS[r]["title"])} ({TEXT_CODES[r]})' for r in names) + '</p>'
            D.item(s['title'], s.get('body', ''), s.get('source'), None, extra)
        quiz = ''
        for q in lesson['quiz']:
            options = ' / '.join(f'<b>{esc(o)}</b>' if n == q['answer'] else esc(o) for n, o in enumerate(q['options']))
            quiz += f'<p>{esc(q["question"])}<br>{options}<br><span class="src">{esc(q["why"])}</span></p>'
        D.item('Quiz de la leçon', extra=quiz)

E = Part('E', "Les 99 noms d'Allah", "Sens, conseil du jour et texte cité. « Sens seulement » : le texte cité porte le sens du nom, sans le citer mot pour mot.")
for n in load('noms.json')['names']:
    ref = []
    if n.get('verse'): ref.append(f'Coran {n["verse"]}')
    if n.get('source'): ref.append(n['source'])
    if not n['exact']: ref.append('sens seulement')
    E.item(n['name'], n['meaning'], ' ; '.join(ref), None, f'<p class="ar name">{n["arabic"]}</p><p>À vivre : {esc(n["live"])}</p>')

F = Part('F', 'Programme quotidien', "Actes proposés sur l'accueil, avec la source affichée et le moment où ils apparaissent.")
for title, source, when in [
    ('act_fast_ramadan', 'src_fast_ramadan', 'Pendant le Ramadan'), ('act_tarawih', 'src_tarawih', 'Pendant le Ramadan'),
    ('act_qadr', 'src_qadr', 'Chaque soir à partir du 20 Ramadan'), ('act_zakat_fitr', 'src_zakat_fitr', "Du 28 Ramadan au jour de l'Aïd"),
    ('act_eid', 'src_eid', '1 chawwal et 10 dhou al-hijja'), ('act_morning_adhkar', 'src_adhkar', 'Tous les jours, sauf nouveau musulman'),
    ('act_evening_adhkar', 'src_adhkar', 'Tous les jours, sauf nouveau musulman'), ('act_duha', 'src_duha', 'Tous les jours, pour qui pratique régulièrement'),
    ('act_ghusl', 'src_ghusl', 'Vendredi'), ('act_salat_nabi', 'src_salat_nabi', 'Vendredi'), ('act_kahf', 'src_kahf', 'Vendredi, sauf nouveau musulman'),
    ('act_fast_arafah', 'src_fast_arafah', '9 dhou al-hijja'), ('act_fast_ashura', 'src_fast_ashura', '9 et 10 mouharram'),
    ('act_fast_white', 'src_fast_white', '13, 14 et 15 du mois, jamais le 13 dhou al-hijja'), ('act_fast_weekly', 'src_fast_weekly', 'Lundi et jeudi'),
    ('act_fast_shawwal', 'src_fast_shawwal', "En chawwal, après l'Aïd"), ('act_quran', 'src_quran', 'Tous les jours'),
    ('act_witr', 'src_witr', 'Tous les jours, sauf nouveau musulman'), ('act_sleep', 'src_sleep', 'Tous les jours'), ('act_family', 'src_family', 'Pour les parents'),
]: F.item(STRINGS[title], when, STRINGS[source])

G = Part('G', 'Pratiques du jour', 'Une bonne habitude proposée chaque jour, à tour de rôle.')
for p in load('pratiques.json')['practices']:
    see = ', '.join(f'{esc(TEXTS[r]["title"])} ({TEXT_CODES[r]})' for r in p['recite'])
    G.item(p['title'], p['body'], p['source'], None, f'<p class="see">Texte affiché : {see}</p>' if see else '')


def phrases(part, rows):
    for title, *names in rows: part.item(title, '\n'.join(STRINGS[n] for n in names))


H = Part('H', 'Ramadan, jeûne et zakat', 'Explications affichées dans ces écrans.')
phrases(H, [
    ('Dates du Ramadan', 'ramadan_moon'), ('Souhour et iftar', 'ramadan_tips'), ('Jour à rattraper', 'fast_missed', 'fast_missed_hint'),
    ('Jour remplacé par un repas', 'fast_fed', 'fast_fed_hint'), ('Rattraper ses jours', 'fasts_make_up_hint'), ('Retard de rattrapage', 'fasts_make_up_maliki'),
    ('Zakat : ce que l\'on compte', 'zakat_intro', 'zakat_money_d', 'zakat_goods', 'zakat_goods_d'), ('Zakat : seuil', 'zakat_gold_d', 'zakat_due', 'zakat_not_due'),
    ('Zakat : or et argent-métal', 'zakat_metals', 'zakat_metals_d'), ('Zakat : dettes', 'zakat_debts', 'zakat_debts_d'), ('Zakat : remarque générale', 'zakat_note', 'zakat_source'),
])
K = Part('K', 'Hajj et Omra', "Guide pas à pas. Les dessins sont ceux de l'application.")
guide(K, 'guide_hajj.json')
L = Part('L', 'Autres phrases religieuses', "Phrases affichées ailleurs dans l'application.")
phrases(L, [
    ('Bas du programme quotidien', 'program_hint'), ('Prières à rattraper', 'to_make_up_hint'), ('Liste des 99 noms', 'names_list_note'),
    ('Mémoriser le Coran', 'memo_sources'), ('Réciter devant un enseignant', 'memo_teacher'), ('Lire tout le Coran', 'plan_source'),
    ('Objectif de la semaine', 'goal_on_time_note'), ('Quand tout est fait', 'path_all_done'), ('Questions personnelles', 'about'),
])
L.item('Verset du bilan de la semaine', extra=verse('59:18'))

M = Part('M', 'Tasbih', "Zikr proposés avec un compteur : mérite affiché, source et nombre. Les textes complets sont dans la partie B.")
for group in load('tasbih.json')['groups']:
    M.head(group['title'])
    for d in group['items']:
        steps = ', '.join(f'{esc(TEXTS[s["recite"]]["title"])} ({TEXT_CODES[s["recite"]]})' + ('' if d.get('free') else f' × {s["count"]}') for s in d['steps'])
        M.item(d['title'], d['merit'], d['source'], None, f'<p class="see">{steps}' + (' · nombre libre' if d.get('free') else '') + '</p>')
phrases(M, [('Présentation du compteur', 'tasbih_fingers')])

N = Part('N', 'Comment allez-vous ?', "Pour douze états du cœur : un verset, un hadith, une invocation et un acte. Les hadiths sont traduits ou résumés par nous.")
for m in load('coeur.json')['moods']:
    lead = f'<p>{esc(m["lead"])}</p>' if 'lead' in m else ''
    text = TEXTS[m['recite']]
    N.item(m['title'], m['word'] + '\n' + m['hadith'], m['hadithSource'], None,
           lead + verse(m['verse']) + f'<p class="see">Texte affiché : {esc(text["title"])} ({TEXT_CODES[m["recite"]]})</p>')
    N.item(m['act']['title'], m['act']['body'], m['act']['source'])

PARTS = [A, B, C, D, E, F, G, H, K, L, M, N]
LETTERS = {p.letter: p for p in PARTS}
themes = json.loads((ROOT / 'tools/questions.json').read_text())
number, asked = 0, ''
for theme in themes:
    asked += f'<h3>{esc(theme["theme"])}</h3>'
    for title, text, ref in theme['questions']:
        number += 1
        where = f'<span class="ref">voir {LETTERS[ref[0]].codes[ref[1] if len(ref) == 2 else (ref[1], ref[2])]}</span>' if ref else ''
        asked += f'<div class="item q"><div class="top"><b class="code">Q{number}</b><b class="t">{esc(title)}</b>{where}</div><p>{esc(text)}</p><div class="line">Réponse :</div><div class="line"></div></div>'

FONT = (ROOT / 'app/src/main/res/font/amiri_quran.ttf').as_uri()
CSS = f'''@font-face{{font-family:Amiri;src:url("{FONT}")}}
@page{{size:A4;margin:13mm 14mm 15mm}}
body{{font:10.5pt/1.36 Carlito,"DejaVu Sans",Amiri,sans-serif;color:#1c1d27;margin:0}}
h1{{font-size:27pt;line-height:1.15;margin:0 0 6pt;color:#2b3a8c}} h2{{font-size:18pt;color:#2b3a8c;margin:0 0 4pt;break-after:avoid}}
h2.mod{{font-size:14.5pt;margin:16pt 0 0;color:#8a5700}} h3{{font-size:12.5pt;margin:14pt 0 2pt;break-after:avoid}}
p{{margin:3pt 0}} section{{break-before:page}} .sum{{color:#555866;break-after:avoid}}
.item{{border-top:.6pt solid #b9bccb;padding:5pt 0 3pt;break-inside:avoid;overflow:hidden}}
.top{{display:flex;gap:7pt;align-items:baseline}} .code{{color:#2b3a8c;min-width:26pt}} .t{{flex:1;font-size:11pt}}
.rank{{font-size:8.5pt;border:.6pt solid #8a8da0;border-radius:3pt;padding:0 4pt;white-space:nowrap}}
.tick{{white-space:nowrap;font-size:9.5pt}} .tick i{{display:inline-block;width:9pt;height:9pt;border:1pt solid #1c1d27;margin:0 4pt 0 10pt;vertical-align:-1pt}}
.src,.see,.foot,.ref{{font-size:9pt;color:#555866}} .ref{{color:#8a5700;font-weight:bold}}
.line{{border-bottom:.6pt dotted #777;height:15pt;font-size:8.5pt;color:#777;padding-top:3pt;clear:none}}
.ar{{font:16pt/2.05 Amiri;direction:rtl;text-align:right;margin:2pt 0}} .name{{float:right;font-size:18pt;line-height:1.5;margin:0 0 0 10pt}}
.verse{{border-left:2.5pt solid #c9cef2;padding-left:8pt;margin:4pt 0}}
.art{{float:right;margin:16pt 0 2pt 10pt;max-width:62mm;text-align:right}} .art svg{{width:30mm;height:19mm}}
table{{border-collapse:collapse;width:100%;margin:8pt 0}} td,th{{border-bottom:.6pt solid #b9bccb;padding:3.5pt 6pt;text-align:left}} td.n,th.n{{text-align:right;white-space:nowrap}}
.field{{display:flex;gap:8pt;margin:10pt 0}} .field span{{flex:1;border-bottom:.6pt solid #777}} .box{{background:#eef0fd;padding:9pt 12pt;margin:12pt 0}} a{{color:inherit;text-decoration:none}}
ol{{margin:4pt 0}} li{{margin:3pt 0}}'''


def page(full, pages):
    total = sum(p.count for p in PARTS)
    rows = ''.join(f'<tr><td><b>{p.letter}</b></td><td><a href="#part{p.letter}">{esc(p.title)}</a></td><td class="n">{p.count}</td><td class="n">{pages.get(p.title, "")}</td><td></td></tr>' for p in PARTS)
    contents = (f'<h2 style="margin-top:14pt">Contenu</h2><p>Chaque partie peut être confiée à une personne différente.</p><table><tr><th></th><th>Partie</th><th class="n">Textes</th><th class="n">Page</th><th style="width:34mm">Relue le</th></tr>'
                f'<tr><td><b>Q</b></td><td><a href="#questions">Questions prioritaires</a></td><td class="n">{number}</td><td class="n">{pages.get("Questions prioritaires", "")}</td><td></td></tr>{rows}</table>') if full else ''
    how = ('<ol><li>Commencez par les questions prioritaires. Si vous avez peu de temps, elles suffisent déjà à nous aider.</li>'
           '<li>Pour chaque texte, cochez « Juste » ou « À corriger », et écrivez la correction sur la ligne.</li>'
           '<li>Vous pouvez aussi répondre par message ou par note vocale, en citant le numéro : « A12 : remplacer… ».</li></ol>') if full else (
           "<ol><li>Répondez aux questions que vous voulez, sur les lignes, par message ou par note vocale, en citant leur numéro (Q1, Q2…).</li>"
           "<li>Les renvois comme « voir A12 » désignent un texte du dossier complet, disponible sur demande.</li></ol>")
    fields = ''.join(f'<div class="field">{x}<span></span></div>' for x in ('Nom du relecteur', 'Formation ou fonction', 'Date et signature', 'Réponses à envoyer à'))
    body = f'''<h1>{"Dossier de relecture" if full else "Questions pour la relecture"}</h1><p style="font-size:13pt">Rafiq, application Android pour apprendre et pratiquer l'islam · version {VERSION}</p>
<p style="margin-top:12pt">As-salâmou ʿalaykoum,</p>
<p>Rafiq accompagne le musulman francophone chaque jour : prière, Coran, invocations, leçons, Ramadan, Hajj. Elle suit d'abord l'école malikite, sans donner de fatwa, et renvoie les cas personnels vers un imam.</p>
<p><b>Ses textes ont été préparés avec l'aide d'une intelligence artificielle, à partir des sources citées, et aucun savant ne les a encore validés.</b> C'est pourquoi votre relecture est nécessaire avant de proposer l'application au public.</p>
<div class="box"><b>Comment faire</b>{how}</div>{fields}
{contents}<p style="margin-top:10pt">Qu'Allah vous récompense pour votre aide.</p>
<section id="questions"><h2>Questions prioritaires</h2><p class="sum">{number} points où nous avons dû choisir, ou dont nous ne sommes pas sûrs.</p>{asked}</section>'''
    if full: body += ''.join(f'<section id="part{p.letter}"><h2>{p.letter}. {esc(p.title)}</h2><p class="sum">{esc(p.intro)}</p>{p.body}</section>' for p in PARTS)
    return f'<!doctype html><html lang="fr"><meta charset="utf-8"><title>{"Dossier de relecture" if full else "Questions pour la relecture"} – Rafiq {VERSION}</title><style>{CSS}</style>{body}</html>', total


PRINT = '''const {chromium}=require('playwright');(async()=>{const b=await chromium.launch();const p=await b.newPage();
await p.goto('file://'+process.argv[1]);await p.evaluate(()=>document.fonts.ready);
const f='<div style="font:8px sans-serif;width:100%;padding:0 14mm;display:flex;justify-content:space-between;color:#555"><span>'+process.argv[3]+'</span><span><span class="pageNumber"></span> / <span class="totalPages"></span></span></div>';
await p.pdf({path:process.argv[2],preferCSSPageSize:true,printBackground:true,displayHeaderFooter:true,headerTemplate:'<span></span>',footerTemplate:f,outline:true,tagged:true});await b.close()})()'''


def build(out, name, full):
    from pypdf import PdfReader
    pdf, page_file = out / f'{name}.pdf', out / f'{name}.html'
    pages = {}
    # Deux passages : le premier donne les numéros de page du sommaire.
    for _ in range(2 if full else 1):
        text, total = page(full, pages)
        page_file.write_text(text)
        subprocess.run(['node', '-e', PRINT, str(page_file), str(pdf), f'Rafiq {VERSION} · relecture'], check=True)
        reader = PdfReader(pdf)
        flat = [e for e in reader.outline if not isinstance(e, list)] + [e for l in reader.outline if isinstance(l, list) for e in l if not isinstance(e, list)]
        pages = {re.sub(r'^[A-M]\. ', '', e.title): reader.get_destination_page_number(e) + 1 for e in flat}
    page_file.unlink()
    print(pdf, len(reader.pages), 'pages', total, 'textes', number, 'questions', f'{pdf.stat().st_size // 1024} Ko')


if __name__ == '__main__':
    out = Path(sys.argv[1]).resolve()
    out.mkdir(parents=True, exist_ok=True)
    build(out, 'rafiq-questions-relecture', False)
    build(out, 'rafiq-dossier-relecture', True)
