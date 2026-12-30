"""Builds the poem database of the app from the IlyaGusev/PoetryCorpus corpus.

python3 tools/library/build_library.py <all.xml> app/src/main/assets
"""
import hashlib
import re
import sqlite3
import sys
import unicodedata
import xml.etree.ElementTree as ET
from pathlib import Path

HERE = Path(__file__).parent
AUTHORS = dict(line.split("\t") for line in (HERE / "authors.txt").read_text("utf-8").splitlines())
BIOS, BIOS_EN = (
    dict(line.split("\t") for line in (HERE / f).read_text("utf-8").splitlines()) for f in ("bios.txt", "bios-en.txt")
)
ALIASES = {"Апполон Григорьев": "Аполлон Григорьев"}
AUTHOR_SORT = {"К. Р.": "к р", "Черубина де Габриак": "габриак де черубина"}

LETTER = re.compile(r"[А-Яа-яЁёA-Za-z]")
NOTE = re.compile(r"Примечани[ея]:")
STAR_NOTE = re.compile(r"\*+\s*[\"«(]*\w")
PROSE_LINE = 120
SECTION = re.compile(r"[IVXLCDMХСМ]+[.)]?")
MONTHS = "января|февраля|марта|апреля|мая|июня|июля|августа|сентября|октября|ноября|декабря"
DATE = re.compile(rf"(?:(?:\d+|{MONTHS}|между|и|начало|года|г)\b[\W_]*)*\b1[5-9]\d\d\b[^\w]*(?:года|г)?\W*(?:[А-ЯЁ]\w+\W*)?", re.I)

# Latin letters that look exactly like Russian ones and were typed instead of them by mistake
LOOKALIKE = str.maketrans("aceopxykiABCEHKMOPTXY", "асеорхукиАВСЕНКМОРТХУ")
CYRILLIC_WORD = re.compile(r"[А-Яа-яЁё]+")
ONLY_LOOKALIKE = re.compile(r"[aceopxykABCEHKMOPTXY]+")
MISPRINTS = {"npoxoдишь": "проходишь", "aвгуcma": "августа", "сиtи": "сити", "laquoГовори": "«Говори", "3ыбиным": "Зыбиным"}
CAPITALS = re.compile(r"[IVXLC]+|NN")
NAMES = {name.lower(): name for name in """
    Абамелек Агриппы Амстердаме Аполлодора Беранже Блоку Бодлеру Божием Брюсову Бурцову Валерию Гейне Гете Гностика Диониса Жуан
    Каблукову Каиновы Куликовом Лючинь Москвы Надеждина Офиеля Петербург Платоновичу Рильке Северянин Селе Тверской Ушаковой
    Царском Эль Яхонтову""".split()}
TITLES = {
    '"РАСЕ": СТАТУЯ МИРА': '"Pace": статуя мира',
    "9-Е ЯНВАРЯ": "9-е января",
    "16. CAVEANT CONSULES2": "16. Caveant consules",
    "EXIT COR ARDENS4": "Exit cor ardens",
    "I\n \n РОЗА ОГНЯ": "I. Роза огня",
    "IV\n \n РОЗА КРОВИ": "IV. Роза крови",
    "LEONI AQUILA ALAS3": "Leoni aquila alas",
    "ROSA CENTIFOLIA\n ТРИОЛЕТ": "Rosa centifolia. Триолет",
    "SACRA FAMES3": "Sacra fames",
    "SIGNUM ROSAE\n \n HUITAIN3": "Signum rosae. Huitain",
    "ГЛАВА 8 (ПОЭМА `ХОРОШО!`)": "Глава 8 (поэма «Хорошо!»)",
    'ИЗ "НА ПОЛЕ КУЛИКОВОМ"': 'Из "На поле Куликовом"',
    "С. Д. П0НОМАРЕВОЙ": "С. Д. Пономаревой",
    "ЭПИГРАММА NO.1": "Эпиграмма No.1",
}
CP1252 = str.maketrans({"\x84": "„", "\x94": "”", "\x97": "—"})
# Words must be split the same way as in app.naizust.core.words
WORD = re.compile(r"[^\W_](?:[^\W_]|[\u0300-\u036f])*(?:['’ʼ`](?:[^\W_]|[\u0300-\u036f])+)*")

SCHEMA = """
CREATE TABLE poems(id TEXT PRIMARY KEY, author TEXT NOT NULL, author_sort TEXT NOT NULL,
                   title TEXT NOT NULL, year TEXT, known INTEGER NOT NULL, body TEXT NOT NULL);
CREATE TABLE authors(name TEXT PRIMARY KEY, years TEXT NOT NULL, bio TEXT NOT NULL, bio_en TEXT NOT NULL);
CREATE VIRTUAL TABLE poems_fts USING fts4(content="", author, title, body);
"""


def search_form(text):
    return " ".join(normalize(w) for w in WORD.findall(text))


def normalize(word):
    bare = unicodedata.normalize("NFD", re.sub("['’ʼ`]", "", word))
    bare = bare.replace("\u0300", "").replace("\u0301", "")
    return unicodedata.normalize("NFC", bare).lower().replace("ё", "е")


def author_sort(name):
    return AUTHOR_SORT.get(name) or search_form(" ".join([name.split()[-1], *name.split()[:-1]]))


def clean_text(raw):
    text = re.sub(r"\[\d+\]", "", raw.translate(CP1252))
    text = "".join(c for c in text if c == "\n" or unicodedata.category(c) != "Cc")
    lines = [fix_letters(line.strip()) for line in text.split("\n") if LETTER.search(line)]
    lines = [line for line in lines if not SECTION.fullmatch(line) and not DATE.fullmatch(line)]
    lines = [re.sub(r"(?<=\w)\*(?!\*)", "", line) for line in cut_notes(lines)]
    return "\n".join(part for line in lines for part in split_prose(line))


def fix_letters(line):
    """Fixes words that cannot be typed on a Russian keyboard: Latin letters among Russian ones, brackets in a word."""
    line = re.sub(r"(?<=\w)[\[<](\w+)[\]>]", r"\1", line)
    line = re.sub(r"\w+", lambda m: MISPRINTS.get(m[0], m[0]), line)
    foreign = [w for w in re.findall(r"[^\W\d_]+", line) if w.isascii()]
    by_mistake = CYRILLIC_WORD.search(line) and all(ONLY_LOOKALIKE.fullmatch(w) for w in foreign)

    def fix(match):
        fixed = match[0].translate(LOOKALIKE)
        mixed = CYRILLIC_WORD.search(match[0])
        return fixed if CYRILLIC_WORD.fullmatch(fixed) and (mixed or by_mistake) else match[0]

    return re.sub(r"[^\W\d_]+", fix, line)


def cut_notes(lines):
    """Cuts off editors' notes glued to the end of a poem."""
    for i, line in enumerate(lines[1:], 1):
        if NOTE.match(line) or (len(lines) - i <= 10 and STAR_NOTE.match(line)):
            return lines[:i]
    return lines


def split_prose(line):
    """A line of prose is too long to write in one go, so it is split into sentences."""
    return re.split(r"(?<=[.!?…])\s+(?=[А-ЯЁ])", line) if len(line) > PROSE_LINE else [line]


def quiet_title(title):
    """Titles typed in capitals: «А. БЛОКУ» becomes «А. Блоку». Roman numbers and initials stay as they are."""
    if title in TITLES:
        return TITLES[title]
    words = re.findall(r"[^\W\d_]{2,}", title)
    if not words or not title.isupper() or all(CAPITALS.fullmatch(w) for w in words):
        return title

    def quiet(match):
        word = match[0]
        if CAPITALS.fullmatch(word) or title[match.end():match.end() + 1] == "." and len(word) == 1:
            return word
        return NAMES.get(word.lower(), word.lower())

    title = re.sub(r"[^\W\d_]+", quiet, " ".join(title.split()))
    return re.sub(r"[^\W\d_]", lambda m: m[0].upper(), title, count=1)


def title_of(name, body):
    if LETTER.search(name):
        return quiet_title(name)
    return re.sub(r"[\W_]+$", "", body.split("\n")[0]) + "…"


def year_of(start, end):
    return "–".join(dict.fromkeys(y for y in (start, end) if y)) or None


def poem_key(author, body):
    return author + "|" + re.sub(r"[^а-яa-z]", "", search_form(body))[:80]


def read_poems(xml, exclude):
    poems = {}
    for node in ET.parse(xml).getroot().iter("item"):
        field = lambda tag: (node.findtext(tag) or "").strip()
        author = ALIASES.get(field("author"), field("author"))
        body = clean_text(field("text"))
        if author not in AUTHORS or not body:
            continue
        key = poem_key(author, body)
        poem_id = hashlib.sha256(key.encode()).hexdigest()[:16]
        poem = (poem_id, author, author_sort(author), title_of(fix_letters(field("name")), body),
                year_of(field("date_from"), field("date_to")), body)
        if poem_id not in exclude and (poem_id not in poems or len(body) > len(poems[poem_id][5])):
            poems[poem_id] = poem
    return sorted(poems.values(), key=lambda p: (p[2], search_form(p[3]), p[0]))


def build(xml, out, exclude, known=()):
    poems = read_poems(xml, exclude)
    path = Path(out) / "library.db"
    path.unlink(missing_ok=True)
    con = sqlite3.connect(path)
    con.executescript(SCHEMA)
    con.executemany("INSERT INTO authors VALUES(?,?,?,?)", [(name, years, BIOS[name], BIOS_EN[name]) for name, years in AUTHORS.items()])
    for rowid, poem in enumerate(poems, 1):
        con.execute("INSERT INTO poems(rowid, id, author, author_sort, title, year, body, known) VALUES(?,?,?,?,?,?,?,?)",
                    (rowid, *poem, poem[0] in known))
        con.execute("INSERT INTO poems_fts(docid, author, title, body) VALUES(?,?,?,?)",
                    (rowid, *(search_form(poem[i]) for i in (1, 3, 5))))
    con.execute("INSERT INTO poems_fts(poems_fts) VALUES('optimize')")
    con.commit()
    con.execute("VACUUM")
    con.close()
    (Path(out) / "library.version").write_text(hashlib.sha256(path.read_bytes()).hexdigest())
    return poems


if __name__ == "__main__":
    excluded, well_known = (
        {line.split()[0] for line in (HERE / name).read_text("utf-8").splitlines() if line.strip()}
        for name in ("exclude.txt", "known.txt"))
    result = build(sys.argv[1], sys.argv[2], excluded, well_known)
    for missing in well_known - {p[0] for p in result}:
        sys.exit(f"known.txt: no such poem: {missing}")
    for p in result:
        if p[5].count("\n") < 3:
            print(p[0], p[1], "|", p[3], "|", p[5].replace("\n", " / "))
        for word in re.findall(r"[^\W\d_]+", p[3] + "\n" + p[5]):
            if re.search("[A-Za-z]", word) and CYRILLIC_WORD.search(word):
                print("mixed letters:", p[1], "|", p[3], "|", word)
    print("Total:", len(result), "authors:", len({p[1] for p in result}))
