#!/usr/bin/env python3
"""Static validation for the VIE ESPOIR MARKETING PC pages."""
from html.parser import HTMLParser
from pathlib import Path
import subprocess
import tempfile
import sys

PAGES = [Path("web/pc.html"), Path("web/espace-pc.html")]

class PageCheck(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.ids = set()
        self.duplicates = []
        self.forms = 0
        self.form_closes = 0
        self.script_type = None
        self.script_parts = []
        self.scripts = []

    def handle_starttag(self, tag, attrs):
        attrs = dict(attrs)
        if "id" in attrs:
            value = attrs["id"]
            if value in self.ids:
                self.duplicates.append(value)
            self.ids.add(value)
        if tag == "form":
            self.forms += 1
        if tag == "script":
            self.script_type = attrs.get("type", "")
            self.script_parts = []

    def handle_endtag(self, tag):
        if tag == "form":
            self.form_closes += 1
        if tag == "script" and self.script_type is not None:
            if self.script_type == "module" or not self.script_type:
                self.scripts.append("".join(self.script_parts))
            self.script_type = None
            self.script_parts = []

    def handle_data(self, data):
        if self.script_type is not None:
            self.script_parts.append(data)

failed = False
for page in PAGES:
    if not page.exists():
        print(f"FAIL: missing {page}")
        failed = True
        continue
    checker = PageCheck()
    checker.feed(page.read_text(encoding="utf-8"))
    checker.close()
    if checker.duplicates:
        print(f"FAIL: {page}: duplicate IDs: {', '.join(checker.duplicates)}")
        failed = True
    if checker.forms != checker.form_closes:
        print(f"FAIL: {page}: form tags mismatch ({checker.forms} open, {checker.form_closes} close)")
        failed = True
    if not checker.scripts:
        print(f"FAIL: {page}: no inline JavaScript found")
        failed = True
    for index, source in enumerate(checker.scripts, start=1):
        with tempfile.NamedTemporaryFile("w", suffix=".mjs", encoding="utf-8") as temp:
            temp.write(source)
            temp.flush()
            result = subprocess.run(["node", "--check", temp.name], text=True, capture_output=True)
        if result.returncode:
            print(f"FAIL: {page}: JavaScript block {index}\n{result.stderr}")
            failed = True
    if not failed:
        print(f"PASS: {page}: structure and inline JavaScript checked")

sys.exit(1 if failed else 0)
