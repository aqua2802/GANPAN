"""Pre-generate pronunciation audio for the prototype with the Typecast API.

The API key must never reach the browser, so audio is rendered ahead of time
and the prototype only plays the resulting MP3 files.

Usage:
    python tools/generate_audio.py            # generate missing files
    python tools/generate_audio.py --force    # regenerate everything
    python tools/generate_audio.py --only c06 # one card

Reads TYPECAST_API_KEY from the environment or from the repo-root .env file.
"""
import argparse
import json
import os
import re
import sys
import time
import urllib.error
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PROTOTYPE = ROOT / "design" / "prototype"
AUDIO_DIR = PROTOTYPE / "audio"

API_URL = "https://api.typecast.ai/v1/text-to-speech"
MODEL = "ssfm-v30"
VOICE_ID = "tc_699d27d2f197c861791ac91b"  # 부끄 (Booqoo), Korean character voice chosen by the user
# Typecast coding-agent attribution (required by Typecast; keep with this integration).
USER_AGENT = "typecast-direct/1 python-urllib typecast-integration/1 (source=api-page; generated_by=claude-code)"


def load_key():
    key = os.environ.get("TYPECAST_API_KEY")
    env = ROOT / ".env"
    if not key and env.exists():
        for line in env.read_text(encoding="utf-8").splitlines():
            if line.startswith("TYPECAST_API_KEY="):
                key = line.split("=", 1)[1].strip()
    if not key:
        sys.exit("TYPECAST_API_KEY is not set. Copy .env.example to .env and fill it in.")
    return key


def load_cards():
    """Pull id, word and example sentence out of the CARDS array in index.html."""
    html = (PROTOTYPE / "index.html").read_text(encoding="utf-8")
    pattern = re.compile(r"\{id:'(c\d+)',deck:'\w+',ko:'([^']+)'.*?exk:'([^']+)'", re.S)
    cards = [{"id": m[0], "word": m[1], "example": m[2]} for m in pattern.findall(html)]
    private = PROTOTYPE / "private-deck.js"  # optional git-ignored coursework deck (JSON-style quotes)
    if private.exists():
        pat2 = re.compile(r"\{id:'(c\d+)',deck:'\w+',ko:\"([^\"]+)\".*?exk:\"([^\"]+)\"", re.S)
        cards += [{"id": m[0], "word": m[1], "example": m[2]} for m in pat2.findall(private.read_text(encoding="utf-8"))]
    return cards


def synthesize(key, text, tempo):
    body = json.dumps({
        "voice_id": VOICE_ID,
        "text": text,
        "model": MODEL,
        "language": "kor",
        "prompt": {"emotion_type": "preset", "emotion_preset": "normal"},
        "output": {"audio_format": "mp3", "audio_tempo": tempo},
    }).encode("utf-8")
    req = urllib.request.Request(API_URL, data=body, method="POST", headers={
        "X-API-KEY": key,
        "Content-Type": "application/json",
        "User-Agent": USER_AGENT,
    })
    for attempt in range(4):
        try:
            with urllib.request.urlopen(req, timeout=60) as res:
                return res.read()
        except urllib.error.HTTPError as e:
            if e.code == 429 or e.code >= 500:
                time.sleep(2 ** attempt)
                continue
            detail = e.read().decode("utf-8", "replace")[:300]
            sys.exit(f"Typecast error {e.code} for {text!r}: {detail}")
    sys.exit(f"Typecast kept failing for {text!r}")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--force", action="store_true")
    ap.add_argument("--only", nargs="*")
    args = ap.parse_args()

    key = load_key()
    AUDIO_DIR.mkdir(parents=True, exist_ok=True)
    manifest_path = AUDIO_DIR / "manifest.json"
    manifest = json.loads(manifest_path.read_text(encoding="utf-8")) if manifest_path.exists() else {}

    cards = load_cards()
    if args.only:
        cards = [c for c in cards if c["id"] in args.only]
    # Single words are read a little slower so learners can catch each syllable.
    jobs = [(c["id"], "word", c["word"], 0.9) for c in cards] + [(c["id"], "ex", c["example"], 1.0) for c in cards]
    for card_id, kind, text, tempo in jobs:
        name = f"{card_id}_{kind}.mp3"
        out = AUDIO_DIR / name
        entry = manifest.get(name)
        if out.exists() and not args.force and entry and entry.get("text") == text and entry.get("voice_id") == VOICE_ID:
            continue
        out.write_bytes(synthesize(key, text, tempo))
        manifest[name] = {"text": text, "voice_id": VOICE_ID, "model": MODEL}
        print(f"wrote {name}  ({text})")

    manifest_path.write_text(json.dumps(manifest, ensure_ascii=False, indent=2, sort_keys=True) + "\n", encoding="utf-8")
    print(f"{len(manifest)} audio files listed in {manifest_path.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
