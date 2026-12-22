import json
from pathlib import Path

INPUT_PATH = Path("assets/data/perks2.json")
OUTPUT_PATH = Path("assets/data/perks_slim.json")


def main() -> None:
    with INPUT_PATH.open("r", encoding="utf-8") as f:
        perks = json.load(f)

    slim_perks = []
    for perk in perks:
        slim_levels = []
        for lvl in perk.get("levels", []):
            entry = {}
            if "levelUpDescription" in lvl:
                entry["levelUpDescription"] = lvl["levelUpDescription"]
            slim_levels.append(entry)

        slim_perks.append(
            {
                "id": perk.get("id"),
                "name": perk.get("name"),
                "description": perk.get("description"),
                "levels": slim_levels,
            }
        )

    with OUTPUT_PATH.open("w", encoding="utf-8") as f:
        json.dump(slim_perks, f, ensure_ascii=False, indent=2)

    orig_size = INPUT_PATH.stat().st_size
    slim_size = OUTPUT_PATH.stat().st_size
    reduction = (1 - slim_size / orig_size) * 100 if orig_size else 0.0

    print(f"Zapisano: {OUTPUT_PATH} ({len(slim_perks)} perków)")
    print(f"Oryginał: {orig_size:,} B -> Slim: {slim_size:,} B (-{reduction:.1f}%)")


if __name__ == "__main__":
    main()
