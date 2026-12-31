#!/usr/bin/env python3
"""Gera ícone, feature graphic e capturas da ficha do Google Play.

As capturas renderizam o CSS/JS reais do app (extraídos de MainActivity.java)
no Chrome headless, com a barra superior equivalente à nativa.
Saída em play-store/.
"""
import base64
import json
import os
import re
import subprocess
import sys

from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(ROOT, "play-store")
SHOTS = os.path.join(OUT, "capturas")
CHROME = os.path.expanduser("~/workspace/tools/chrome/chrome-linux64/chrome")
FONTS = "/usr/share/fonts/truetype/noto"

VERDE_ESCURO = (20, 83, 45)
VERDE = (46, 125, 50)
PISTACHE = (139, 195, 74)
PISTACHE_CLARO = (185, 226, 154)
CREME = (243, 229, 195)
ROSA = (255, 143, 171)


def font(name, size):
    return ImageFont.truetype(os.path.join(FONTS, name), size)


def pistache(draw, cx, cy, w, h):
    """Casca creme aberta com a noz verde dentro."""
    # casca: duas metades de elipse
    draw.ellipse([cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2], fill=CREME)
    draw.ellipse([cx - w * 0.34, cy - h * 0.42, cx + w * 0.34, cy + h * 0.42],
                 fill=PISTACHE)
    draw.ellipse([cx - w * 0.20, cy - h * 0.34, cx + w * 0.08, cy + h * 0.10],
                 fill=PISTACHE_CLARO)
    # fenda da casca
    draw.line([cx, cy - h / 2 + 6, cx, cy + h / 2 - 6], fill=VERDE_ESCURO, width=max(3, int(w * 0.03)))


def icone():
    img = Image.new("RGB", (512, 512), VERDE_ESCURO)
    d = ImageDraw.Draw(img)
    # documento creme atrás, levemente inclinado via retângulo arredondado
    d.rounded_rectangle([96, 64, 416, 448], radius=36, fill=(255, 255, 255))
    d.rounded_rectangle([96, 64, 416, 448], radius=36, outline=CREME, width=6)
    # linhas de texto do documento
    for i, larg in enumerate([240, 200, 240, 150]):
        y = 110 + i * 44
        cor = ROSA if i == 1 else (200, 205, 210)
        d.rounded_rectangle([136, y, 136 + larg, y + 22], radius=11, fill=cor)
    pistache(d, 330, 350, 170, 210)
    # M branco no canto
    d.text((128, 330), "M", font=font("NotoSans-Bold.ttf", 96), fill=VERDE_ESCURO)
    img.save(os.path.join(OUT, "icone-512.png"))


def feature_graphic():
    img = Image.new("RGB", (1024, 500), VERDE_ESCURO)
    d = ImageDraw.Draw(img)
    # cartão de documento à direita
    d.rounded_rectangle([640, 70, 950, 430], radius=28, fill=(255, 255, 255))
    d.text((680, 100), "# Notas", font=font("NotoSans-Bold.ttf", 44), fill=(26, 26, 26))
    for i, larg in enumerate([220, 180, 230, 140]):
        y = 175 + i * 46
        cor = (194, 37, 92) if i == 2 else (200, 205, 210)
        d.rounded_rectangle([680, y, 680 + larg, y + 24], radius=12, fill=cor)
    pistache(d, 880, 345, 120, 150)
    d.text((70, 120), "Markdown", font=font("NotoSans-Bold.ttf", 96), fill=(255, 255, 255))
    d.text((74, 240), "visualizador leve de", font=font("NotoSans-Regular.ttf", 44), fill=PISTACHE_CLARO)
    d.text((74, 295), "arquivos .md", font=font("NotoSans-Regular.ttf", 44), fill=PISTACHE_CLARO)
    d.text((74, 395), "Pistache Studios", font=font("NotoSans-SemiBold.ttf", 36), fill=CREME)
    img.save(os.path.join(OUT, "feature-graphic-1024x500.png"))


def extrair_constante(java, nome):
    m = re.search(r"String %s =\s*(.*?);\s*\n" % nome, java, re.S)
    literais = re.findall(r'"(?:[^"\\]|\\.)*"', m.group(1))
    return "".join(json.loads(lit) for lit in literais)


def pagina(css, js, titulo, md, dark):
    if dark:
        css = css.replace("@media(prefers-color-scheme:dark)", "@media all")
        bar_bg, bar_fg, body_bg = "#1c1c1c", "#e6e6e6", "#121212"
    else:
        bar_bg, bar_fg, body_bg = "#f2f2f2", "#1a1a1a", "#ffffff"
    b64 = base64.b64encode(md.encode()).decode()
    return f"""<!DOCTYPE html><html><head><meta charset='utf-8'>
<meta name='viewport' content='width=device-width, initial-scale=1'>
<style>
html,body{{margin:0;padding:0;background:{body_bg}}}
.bar{{display:flex;align-items:center;gap:4px;background:{bar_bg};color:{bar_fg};
 font-family:sans-serif;padding:10px 8px 10px 14px;font-size:17px}}
.bar .t{{flex:1;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}}
.bar .b{{padding:6px 10px}}
{css}
</style></head><body>
<div class='bar'><div class='t'>{titulo}</div><div class='b'>A−</div><div class='b'>A+</div><div class='b'>Abrir</div></div>
<article id='doc'></article>
<script>var MD_B64='{b64}';</script>
<script>{js}</script>
</body></html>"""


def capturas():
    java = open(os.path.join(ROOT, "src/app/mdviewer/MainActivity.java")).read()
    css = extrair_constante(java, "CSS")
    js = extrair_constante(java, "JS")
    exemplo = open(os.path.join(ROOT, "exemplo.md")).read()
    boas_vindas = ("# Markdown\n\nVisualizador de arquivos `.md`.\n\n"
                   "- Toque em **Abrir** para escolher um arquivo.\n"
                   "- Ou toque num arquivo `.md` em outro app e escolha **Markdown**.\n"
                   "- `A−` / `A+` ajustam o tamanho do texto; pinça também dá zoom.\n"
                   "- Tema claro/escuro acompanha o sistema.\n\n"
                   "Sem internet, sem conta, sem rastreamento.\n")
    notas = ("# Receita de bolo de cenoura\n\n"
             "## Ingredientes\n\n"
             "- 3 cenouras médias\n- 4 ovos\n- 2 xícaras de açúcar\n"
             "- `1 colher` de fermento\n\n"
             "## Preparo\n\n"
             "1. Bata cenoura, ovos e óleo.\n"
             "2. Misture os secos.\n"
             "3. Asse a **180 °C** por 40 minutos.\n\n"
             "> A cobertura de chocolate vai por cima ainda quente.\n")
    telas = [
        ("01-claro-exemplo.png", "exemplo.md", exemplo, False),
        ("02-escuro-exemplo.png", "exemplo.md", exemplo, True),
        ("03-claro-boas-vindas.png", "Markdown", boas_vindas, False),
        ("04-escuro-notas.png", "bolo-de-cenoura.md", notas, True),
    ]
    os.makedirs(SHOTS, exist_ok=True)
    for nome, titulo, md, dark in telas:
        html = pagina(css, js, titulo, md, dark)
        tmp = os.path.join(SHOTS, nome.replace(".png", ".html"))
        open(tmp, "w").write(html)
        subprocess.run([
            CHROME, "--headless=new", "--disable-gpu", "--no-sandbox",
            "--hide-scrollbars", "--force-device-scale-factor=2",
            "--window-size=540,960",
            f"--screenshot={os.path.join(SHOTS, nome)}",
            "file://" + tmp,
        ], check=True, capture_output=True)
        os.remove(tmp)
        print("captura", nome)


if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    icone()
    feature_graphic()
    capturas()
    print("pronto em", OUT)
