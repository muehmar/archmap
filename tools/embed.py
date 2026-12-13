"""Writes a standalone viewer page: the viewer template with a model and overlays embedded.

usage: embed.py TEMPLATE OUT_HTML MODEL_JSON [OVERLAY_JSON...]
"""
import json, sys

template, out, model, *overlays = sys.argv[1:]


def block(path, attrs):
    with open(path, encoding="utf-8") as fh:
        data = json.dumps(json.load(fh), ensure_ascii=False, separators=(",", ":"))
    data = data.replace("</", "<\\/")  # keeps the script element closed only by its own end tag
    return f'<script type="application/json" {attrs}>{data}</script>'


page = open(template, encoding="utf-8").read()
marker = "<!--ARCHMAP-DATA-->"
assert page.count(marker) == 1, "template without data marker"
blocks = [block(model, 'id="archmap-model"')] + [block(o, 'class="archmap-overlay"') for o in overlays]
with open(out, "w", encoding="utf-8") as fh:
    fh.write(page.replace(marker, "\n".join(blocks)))
