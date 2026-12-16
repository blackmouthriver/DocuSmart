"""Regenera WebToolSlugs.kt (rutas de las herramientas embebidas) y los títulos localizados del menú.

Fuente de verdad: `app/webhost-tools.json` (herramienta -> idioma -> nombre de página).
Los títulos salen del <h1> de cada página ya construida de la web (`docusmart-web/dist`), así el menú
de la app dice lo mismo que la herramienta que abre, en cada idioma.

Uso:  python scripts/generate_webhost_routes.py [ruta al dist de la web]
"""
import html
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
TOOLS = ROOT / "app/webhost-tools.json"
KT = ROOT / "app/src/main/java/com/docsmart/features/webhost/domain/WebToolSlugs.kt"
RES = ROOT / "app/src/main/res"
LANGS = ["en", "pt", "fr", "it", "de", "ca", "eu", "ru", "ja", "ko", "zh"]
# Herramientas que no son del menú (ya tienen su entrada en el Convertidor).
NOT_IN_MENU = {"word-a-pdf", "excel-a-pdf", "powerpoint-a-pdf", "pdf-a-word"}


def key_of(tool: str) -> str:
    return "webtool_" + tool.replace("-", "_")


def write_kotlin(tools: dict) -> None:
    out = [
        "package com.docsmart.features.webhost.domain",
        "",
        "// Generado por scripts/generate_webhost_routes.py a partir de app/webhost-tools.json. No editar a mano.",
        "internal val WEB_TOOL_SLUGS: Map<String, Map<String, String>> =",
        "    mapOf(",
    ]
    for tool, slugs in tools.items():
        out += [f'        "{tool}" to', "            mapOf("]
        out += [f'                "{lang}" to "{slugs[lang]}",' for lang in LANGS]
        out += ["            ),"]
    out += ["    )", ""]
    KT.write_text("\n".join(out), encoding="utf-8", newline="\n")


def title_from(dist: Path, tool: str, lang: str, slugs: dict) -> str:
    page = dist / f"{tool}.html" if lang == "es" else dist / lang / f"{slugs[lang]}.html"
    text = page.read_text(encoding="utf-8")
    m = re.search(r"<h1[^>]*>(.*?)</h1>", text, re.S)
    if not m:
        sys.exit(f"sin <h1> en {page}")
    return html.unescape(re.sub(r"<[^>]+>", "", m.group(1))).strip()


def write_strings(tools: dict, dist: Path, overrides: dict) -> None:
    titles: dict[str, dict[str, str]] = {}
    for tool, slugs in tools.items():
        if tool in NOT_IN_MENU:
            continue
        # `titulos` permite un nombre propio cuando el de la web (p. ej. «Firmar PDF») ya lo usa otra herramienta de la app.
        titles[tool] = overrides.get(tool) or {lang: title_from(dist, tool, lang, slugs) for lang in ["es", *LANGS]}
    for lang in ["es", *LANGS]:
        folder = RES / ("values" if lang == "es" else f"values-{lang}")
        lines = ['<?xml version="1.0" encoding="utf-8"?>', "<resources>"]
        for tool, by_lang in titles.items():
            text = by_lang[lang].replace("&", "&amp;").replace("<", "&lt;").replace("'", "\\'")
            lines.append(f'    <string name="{key_of(tool)}">{text}</string>')
        lines += ["</resources>", ""]
        (folder / "strings_webhost_tools.xml").write_text("\n".join(lines), encoding="utf-8", newline="\n")


def main() -> None:
    dist = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT.parent / "docusmart-web" / "dist"
    data = json.loads(TOOLS.read_text(encoding="utf-8"))
    tools = data["tools"]
    write_kotlin(tools)
    write_strings(tools, dist, data.get("titulos", {}))
    print(f"{len(tools)} herramientas")


if __name__ == "__main__":
    main()
