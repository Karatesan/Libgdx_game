---
name: perk-authoring
description: >-
  Read, add, or edit perks in assets/data/perks2.json without loading the
  entire ~3,000-line file. Use when inspecting perk definitions, modifying
  perk stats/levels, or adding new perks.
---

# Perk Authoring (`assets/data/perks2.json`)

`assets/data/perks2.json` is ~3,000 lines (~83 KB). **Never read it in full.**

## 1. Locate Only the Target Perk
Use `rg -n` to find the perk's line number, then `read_file` with a tight `StartLine`–`EndLine` window (typically 40–80 lines):

```bash
rg -n '"id":|"name":' assets/data/perks2.json
```

## 2. Schema Structure
Each entry follows:
- Top-level: `id`, `name`, `description`, `rarity` (`COMMON`, `UNCOMMON`, `RARE`, `LEGENDARY`), `maxLevel`, `levels[]`
- Each level: `level`, `levelUpDescription`, `effects[]` (`type`, `target`, `value`)
- Check `PerkRegistry.java` and `PerkDataValidator.java` via `rg -n` if you need valid `type`/`target` values.

## 3. Validate After Editing
Run a quick `:core:balance` validation or compile check:
```bash
./gradlew :core:compileJava -q --console=plain --warning-mode=none
```
And if you want `PerkDataValidator` to validate `perks2.json`, run a minimal `:core:balance` invocation (see the `balance-tuning` skill).
