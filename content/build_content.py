#!/usr/bin/env python3
"""Builds the deck and spread JSON bundled into the iOS app.

Usage: python3 content/build_content.py
Writes ios/Tarai/Resources/deck.json and ios/Tarai/Resources/spreads.json.
"""
import json
import pathlib
import sys

sys.path.insert(0, str(pathlib.Path(__file__).parent))
from majors import MAJORS  # noqa: E402
from minors import MINORS, RANKS_EN, RANKS_UK, SUITS  # noqa: E402

ROOT = pathlib.Path(__file__).resolve().parent.parent
OUT = ROOT / "ios" / "Tarai" / "Resources"


def build_deck():
    cards = []
    for num, en, uk, en_up, en_rev, uk_up, uk_rev in MAJORS:
        cards.append({
            "id": f"major-{num:02d}",
            "arcana": "major",
            "suit": None,
            "rank": num,
            "name": {"en": en, "uk": uk},
            "upright": {"en": en_up, "uk": uk_up},
            "reversed": {"en": en_rev, "uk": uk_rev},
        })
    for suit, (suit_en, suit_uk) in SUITS.items():
        entries = MINORS[suit]
        assert [e[0] for e in entries] == list(range(1, 15)), suit
        for rank, en_up, en_rev, uk_up, uk_rev in entries:
            cards.append({
                "id": f"{suit}-{rank:02d}",
                "arcana": "minor",
                "suit": suit,
                "rank": rank,
                "name": {"en": f"{RANKS_EN[rank]} of {suit_en}", "uk": f"{RANKS_UK[rank]} {suit_uk}"},
                "upright": {"en": en_up, "uk": uk_up},
                "reversed": {"en": en_rev, "uk": uk_rev},
            })
    assert len(cards) == 78, len(cards)
    assert len({c["id"] for c in cards}) == 78
    return cards


def p(en, uk, en_hint, uk_hint):
    return {"title": {"en": en, "uk": uk}, "meaning": {"en": en_hint, "uk": uk_hint}}


SPREADS = [
    {
        "id": "day",
        "name": {"en": "Card of the Day", "uk": "Карта дня"},
        "summary": {"en": "One card, one hint for today.", "uk": "Одна карта, одна підказка на сьогодні."},
        "positions": [p("Today", "Сьогодні", "The energy and advice of the day", "Енергія та порада дня")],
    },
    {
        "id": "three",
        "name": {"en": "Three Cards", "uk": "Три карти"},
        "summary": {"en": "Past, present and future of your question.", "uk": "Минуле, теперішнє і майбутнє вашого питання."},
        "positions": [
            p("Past", "Минуле", "What led to the situation", "Що привело до ситуації"),
            p("Present", "Теперішнє", "Where you are now", "Де ви зараз"),
            p("Future", "Майбутнє", "Where things are heading", "Куди все рухається"),
        ],
    },
    {
        "id": "five",
        "name": {"en": "Five Cards", "uk": "П'ять карт"},
        "summary": {"en": "A deeper look: obstacle, hidden influence and advice.", "uk": "Глибший погляд: перешкода, прихований вплив і порада."},
        "positions": [
            p("Situation", "Ситуація", "The heart of the matter", "Суть питання"),
            p("Obstacle", "Перешкода", "What stands in the way", "Що заважає"),
            p("Hidden influence", "Прихований вплив", "What you may not see", "Чого ви можете не помічати"),
            p("Advice", "Порада", "What to do", "Що варто зробити"),
            p("Likely outcome", "Ймовірний результат", "Where this path leads", "Куди веде цей шлях"),
        ],
    },
    {
        "id": "celtic",
        "name": {"en": "Celtic Cross", "uk": "Кельтський хрест"},
        "summary": {"en": "The classic ten-card spread for big questions.", "uk": "Класичний розклад на десять карт для великих питань."},
        "positions": [
            p("Present", "Теперішнє", "The current situation", "Поточна ситуація"),
            p("Challenge", "Виклик", "What crosses you", "Що вам перешкоджає"),
            p("Foundation", "Основа", "The root of the matter", "Корінь питання"),
            p("Recent past", "Недавнє минуле", "What is passing away", "Що відходить"),
            p("Crown", "Вінець", "Your conscious goal", "Ваша свідома мета"),
            p("Near future", "Найближче майбутнє", "What is coming soon", "Що наближається"),
            p("Yourself", "Ви", "Your attitude and role", "Ваше ставлення і роль"),
            p("Environment", "Оточення", "People and circumstances around you", "Люди й обставини довкола"),
            p("Hopes and fears", "Надії та страхи", "What you hope for or dread", "Чого ви прагнете або боїтеся"),
            p("Outcome", "Результат", "Where it all leads", "До чого все веде"),
        ],
    },
]


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    deck = build_deck()
    (OUT / "deck.json").write_text(json.dumps({"cards": deck}, ensure_ascii=False, indent=1) + "\n")
    (OUT / "spreads.json").write_text(json.dumps({"spreads": SPREADS}, ensure_ascii=False, indent=1) + "\n")
    print(f"wrote {len(deck)} cards and {len(SPREADS)} spreads to {OUT}")


if __name__ == "__main__":
    main()
