import sqlite3
from pathlib import Path
from xml.sax.saxutils import escape

import pytest

import build_library as b

LONG = "Раз строка\nДва строка\nТри строка\nЧетыре строка"


def item(author="Александр Пушкин", name="Имя", text=LONG, year=("", "")):
    return dict(author=author, name=name, text=text, date_from=year[0], date_to=year[1])


def build(tmp_path, items, exclude=()):
    tmp_path.mkdir(exist_ok=True)
    fields = lambda i: "".join(f"<{k}>{escape(v)}</{k}>" for k, v in i.items())
    xml = tmp_path / "all.xml"
    xml.write_text("<items>" + "".join(f"<item>{fields(i)}</item>" for i in items) + "</items>", "utf-8")
    b.build(xml, tmp_path, set(exclude))
    con = sqlite3.connect(tmp_path / "library.db")
    con.row_factory = sqlite3.Row
    return con


def one(tmp_path, **kw):
    return build(tmp_path, [item(**kw)]).execute("SELECT * FROM poems").fetchone()


def test_authors_have_years(tmp_path):
    years = dict(build(tmp_path, [item()]).execute("SELECT name, years FROM authors").fetchall())
    assert years["Александр Пушкин"] == "1799–1837" and years.keys() == b.AUTHORS.keys()


def test_authors_have_short_biographies(tmp_path):
    con = build(tmp_path, [item()])
    for column, source in (("bio", b.BIOS), ("bio_en", b.BIOS_EN)):
        bios = dict(con.execute(f"SELECT name, {column} FROM authors").fetchall())
        assert bios.keys() == source.keys() == b.AUTHORS.keys()
        assert all(100 < len(bio) < 400 and bio.endswith((".", ".”")) for bio in bios.values())
        cyrillic = any("а" <= c <= "я" for bio in bios.values() for c in bio)
        assert cyrillic == (column == "bio")


def test_only_listed_authors_and_alias(tmp_path):
    con = build(tmp_path, [item(), item(author="Иосиф Бродский"), item(author="Апполон Григорьев")])
    assert [r[0] for r in con.execute("SELECT author FROM poems ORDER BY author")] == ["Александр Пушкин", "Аполлон Григорьев"]


def test_text_cleanup():
    raw = "* * *\nРаз[12] два  \n1\n\x84Три\x94 \x97 да\x01\n\n---\nEpigraph"
    assert b.clean_text(raw) == "Раз два\n„Три” — да\nEpigraph"


def test_duplicates_keep_longest(tmp_path):
    start = "Очень длинное начало стихотворения " * 4
    con = build(tmp_path, [item(text=start), item(text=start.upper() + "\nконец"), item(author="Афанасий Фет", text=start)])
    rows = con.execute("SELECT author, body FROM poems ORDER BY author").fetchall()
    assert len(rows) == 2 and rows[0]["body"].endswith("конец")


@pytest.mark.parametrize("name,title", [("", "Раз строка…"), ("Имя", "Имя"), ("* * *", "Раз строка…")])
def test_title(tmp_path, name, title):
    assert one(tmp_path, name=name, text=LONG.replace("Раз строка", "Раз строка,"))["title"] == title


@pytest.mark.parametrize("dates,year", [(("1829", "1829"), "1829"), (("1829", "1830"), "1829–1830"), (("", ""), None), (("", "1830"), "1830")])
def test_year(tmp_path, dates, year):
    assert one(tmp_path, year=dates)["year"] == year


def test_ids_do_not_depend_on_order(tmp_path):
    items = [item(), item(text="Другое\n" + LONG), item(author="Афанасий Фет")]
    ids = lambda con: {r[0] for r in con.execute("SELECT id FROM poems")}
    a, c = ids(build(tmp_path / "a", items)), ids(build(tmp_path / "b", items[::-1]))
    assert a == c and len(a) == 3 and all(len(i) == 16 for i in a)


def test_excluded(tmp_path):
    con = build(tmp_path / "a", [item()])
    poem_id = con.execute("SELECT id FROM poems").fetchone()[0]
    assert build(tmp_path / "b", [item()], [poem_id]).execute("SELECT COUNT(*) FROM poems").fetchone()[0] == 0


def test_search_form_matches_the_app():
    assert b.search_form("Ещё ты дре\u0301млешь,") == "еще ты дремлешь"
    assert b.search_form("Мой") == "мой"
    assert b.search_form("д'Артаньян — кто-то") == "дартаньян кто то"


@pytest.mark.parametrize("author,sort", [("Александр Пушкин", "пушкин александр"), ("К. Р.", "к р"), ("Черубина де Габриак", "габриак де черубина")])
def test_author_sort(author, sort):
    assert b.author_sort(author) == sort


def test_full_text_index(tmp_path):
    con = build(tmp_path, [item(name="Ёлка", text="Белеет парус\n" + LONG)])
    sql = "SELECT title FROM poems WHERE rowid IN (SELECT docid FROM poems_fts WHERE poems_fts MATCH ?)"
    assert con.execute(sql, ["пушкин елка пар*"]).fetchone()[0] == "Ёлка"


def test_build_is_reproducible(tmp_path):
    for d in "ab":
        build(tmp_path / d, [item(), item(author="Афанасий Фет")])
    for f in ("library.db", "library.version"):
        assert (tmp_path / "a" / f).read_bytes() == (tmp_path / "b" / f).read_bytes()


def test_author_list():
    assert len(b.AUTHORS) == 80


def test_trailing_notes_are_cut():
    assert b.clean_text("Раз*\nДва\n* Раз (лат.)\nи продолжение") == "Раз\nДва"
    assert b.clean_text("Раз\nПримечания: Вырей -\nюг") == "Раз"
    assert b.clean_text("* Раз\nДва") == "* Раз\nДва"


def test_long_prose_is_split_into_sentences():
    a, c = "Во дни сомнений, " * 6 + "ты один мне опора!", "Но нельзя верить этому."
    assert b.clean_text(f"{a} {c}") == f"{a}\n{c}"
    assert b.clean_text("Раз. Два. Три.") == "Раз. Два. Три."


@pytest.mark.parametrize("raw,clean", [
    ("Не xоди так чaсто", "Не ходи так часто"),
    ("aвгуcma", "августа"),
    ("слушал Aquarium'е и Star'ы, comme il faut", "слушал Aquarium'е и Star'ы, comme il faut"),
    ("Взви[ва]лось к[а]к М<асальский>, [И ношу]", "Взвивалось как Масальский, [И ношу]"),
])
def test_words_can_be_typed_on_a_russian_keyboard(raw, clean):
    assert b.clean_text(raw) == clean


def test_section_numbers_and_dates_are_dropped():
    raw = "I\nРаз\nXIV.\nМежду 21 и 26 августа 1894\nДва\n29 сентября 1830, Москва.\nПамяти 25 августа 1921"
    assert b.clean_text(raw) == "Раз\nДва\nПамяти 25 августа 1921"


def test_titles_in_capitals():
    cases = {
        "А. БЛОКУ": "А. Блоку", "ROUGE ET BLEUE": "Rouge et bleue", "ЭЛЕГИЯ VII": "Элегия VII", "Я НА ДНЕ": "Я на дне",
        "«ГОВОРИ О РАДОСТНОМ»": "«Говори о радостном»", "К Е.": "К Е.", "NN": "NN", "IV": "IV", "П.Э.": "П.Э.",
        "ИММАНУ-ЭЛЬ": "Имману-Эль", "БЕЛЬТ\n \n 1": "Бельт 1", "Ода LVII": "Ода LVII", "Парус": "Парус",
        "В АЛЬБОМ КНЯЖНЫ А. Д. АБАМЕЛЕК": "В альбом княжны А. Д. Абамелек",
    }
    assert {title: b.quiet_title(title) for title in cases} == cases


def test_known_poems_are_marked(tmp_path):
    items = [item(), item(author="Афанасий Фет")]
    poem_id = build(tmp_path / "a", items).execute("SELECT id FROM poems WHERE author = 'Афанасий Фет'").fetchone()[0]
    (tmp_path / "b").mkdir()
    b.build(tmp_path / "a" / "all.xml", tmp_path / "b", set(), {poem_id})
    con = sqlite3.connect(tmp_path / "b" / "library.db")
    assert con.execute("SELECT author, known FROM poems ORDER BY author").fetchall() == [("Александр Пушкин", 0), ("Афанасий Фет", 1)]
