#!/usr/bin/env python3
"""Replaces the name "Voice" with "ABK Player" in all translated UI strings.

Run it again after merging upstream Voice: on a conflict in a strings.xml, take
upstream's version and run `python3 scripts/abk_rebrand_strings.py`.
"""

import pathlib
import re

ROOT = pathlib.Path(__file__).resolve().parent.parent / "core/strings/src/main/res"

# Finnish inflects names with a suffix.
FINNISH = {
    "Voicen": "ABK Playerin",
    "Voicella": "ABK Playerilla",
    "Voicea": "ABK Playeria",
    "Voicesta": "ABK Playerista",
    "Voiceen": "ABK Playeriin",
}

for path in sorted(ROOT.glob("values*/strings.xml")):
    text = path.read_text(encoding="utf-8")
    new = text
    if path.parent.name == "values-fi":
        for old, replacement in FINNISH.items():
            new = re.sub(rf"(?<![A-Za-z]){old}(?![A-Za-z])", replacement, new)
    new = re.sub(r"(?<![A-Za-z])Voice(?![A-Za-z])", "ABK Player", new)
    # The default color scheme is the teal of the ABK Player logo, named after the app.
    new = re.sub(
        r'(<string name="settings.appearance.color_scheme.voice_blue">)[^<]*(</string>)',
        r"\1ABK Player\2",
        new,
    )
    if path.parent.name == "values-it":
        # "a ABK" reads as "ad ABK" in Italian.
        new = re.sub(r"\ba ABK Player", "ad ABK Player", new)
    if new != text:
        path.write_text(new, encoding="utf-8")
        print(f"updated {path.relative_to(ROOT)}")

leftover = [
    (p.parent.name, m.group(0))
    for p in ROOT.glob("values*/strings.xml")
    for m in re.finditer(r"[A-Za-z]*Voice[A-Za-z]*", p.read_text(encoding="utf-8"))
]
if leftover:
    print("still mentions Voice:", leftover)
