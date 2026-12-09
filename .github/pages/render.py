#!/usr/bin/env python3
"""Render the download page for the newest release that carries an APK.

Usage: render.py <releases.json> <template> <outdir>
releases.json is the GitHub API list of releases (newest first).
"""
import datetime
import html
import json
import shutil
import sys
from pathlib import Path

releases_file, template_file, outdir = sys.argv[1:4]
releases = json.loads(Path(releases_file).read_text())

chosen = asset = None
for rel in releases:
    if rel.get("draft"):
        continue
    apks = [a for a in rel.get("assets", []) if a["name"].endswith(".apk")]
    if apks:
        chosen, asset = rel, apks[0]
        break
if chosen is None:
    sys.exit("No published release carries an APK.")

repo_url = chosen["html_url"].split("/releases/")[0]
published = datetime.datetime.fromisoformat(chosen["published_at"].replace("Z", "+00:00"))
size_mb = asset["size"] / (1024 * 1024)
digest = asset.get("digest") or ""
digest_line = ""
if digest.startswith("sha256:"):
    digest_line = "<br>SHA-256: <code>%s</code>" % html.escape(digest[len("sha256:"):])

values = {
    "APK_URL": html.escape(asset["browser_download_url"], quote=True),
    "APK_SIZE": "%.0f MB" % size_mb if size_mb >= 10 else "%.1f MB" % size_mb,
    "RELEASE_URL": html.escape(chosen["html_url"], quote=True),
    "RELEASE_NAME": html.escape(chosen.get("name") or chosen["tag_name"]),
    "RELEASE_DATE": published.strftime("%-d %B %Y"),
    "DIGEST_LINE": digest_line,
    "RELEASES_URL": html.escape(repo_url + "/releases", quote=True),
    "REPO_URL": html.escape(repo_url, quote=True),
}

page = Path(template_file).read_text()
for key, value in values.items():
    page = page.replace("{{%s}}" % key, value)

out = Path(outdir)
out.mkdir(parents=True, exist_ok=True)
(out / "index.html").write_text(page)
(out / ".nojekyll").write_text("")
template_dir = Path(template_file).parent
shutil.copy(template_dir / "icon.webp", out / "icon.webp")
print("Rendered page for %s (%s)" % (chosen["tag_name"], asset["name"]))
