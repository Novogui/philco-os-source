#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Teste headless do Studio + telinha (prototypes/painel-home).

Requisitos: python 3.10+, playwright (pip install playwright; playwright install msedge
ou chromium), Pillow. Sobe um http.server local e valida 16 checks: demos, pintura,
balde, undo, export .p32 (RLE), modos custom/texto animando no painel, import de GIF
(decoder proprio) e de imagens. Gera screenshots em ./studio_out/.

Uso:  python teste_studio.py
"""
import functools, http.server, json, os, sys, threading
from pathlib import Path
from playwright.sync_api import sync_playwright

PASTA = Path(__file__).resolve().parent
TMP = PASTA / "studio_out"
TMP.mkdir(exist_ok=True)
PORTA = 8907

# ---------- GIF de teste (48x32, 5 frames, delays 80 ms, disposal, transparencia) ----------
from PIL import Image
gif_path = TMP / "teste.gif"
frames_pil = []
for k in range(5):
    im = Image.new("RGBA", (48, 32), (0, 0, 0, 0))
    px = im.load()
    cor = (255, 0, 0, 255) if k % 2 == 0 else (0, 200, 255, 255)
    for y in range(6 + k, 26, 3):
        for x in range(6 + k, 42, 3):
            px[x, y] = cor
    frames_pil.append(im)
frames_pil[0].save(gif_path, save_all=True, append_images=frames_pil[1:],
                   duration=80, loop=0, disposal=2, transparency=0)

pngs = []
for n, cor in enumerate([(255, 210, 94), (176, 124, 247)]):
    p = TMP / f"img{n}.png"
    Image.new("RGB", (64, 40), cor).save(p)
    pngs.append(str(p))

Handler = functools.partial(http.server.SimpleHTTPRequestHandler, directory=str(PASTA))
httpd = http.server.ThreadingHTTPServer(("127.0.0.1", PORTA), Handler)
threading.Thread(target=httpd.serve_forever, daemon=True).start()

REL = {"console_erros": [], "checks": []}
def chk(nome, ok, extra=""):
    REL["checks"].append({"check": nome, "ok": bool(ok), "extra": str(extra)[:220]})
    print(("PASS " if ok else "FAIL ") + nome + ((" | " + str(extra)[:160]) if extra else ""))

with sync_playwright() as pw:
    browser = pw.chromium.launch(channel="msedge", headless=True)
    page = browser.new_page(viewport={"width": 1500, "height": 950})
    page.on("console", lambda m: REL["console_erros"].append(m.text) if m.type == "error" else None)
    page.on("pageerror", lambda e: REL["console_erros"].append("pageerror: " + str(e)))
    page.goto(f"http://127.0.0.1:{PORTA}/index.html")
    page.wait_for_timeout(700)

    chk("A1 sem erros de console no load", not REL["console_erros"], REL["console_erros"][:3])

    # B. demo bola
    page.evaluate("carregarDemo('bola')")
    n = page.evaluate("S.frames.length"); fps = page.evaluate("S.fps")
    chk("B1 demo bola = 6 frames @10fps", n == 6 and fps == 10, f"n={n} fps={fps}")
    amber = page.evaluate("(f => { const i=(8*32+16)*4; return f[i+3]===255 && f[i]>200 && f[i+1]>150; })(S.frames[0])")
    chk("B2 frame 0 da bola tem ambar no (16,8)", amber)

    # C. pintura no editor
    antes = page.evaluate("(f => { const i=(16*32+16)*4; return [f[i],f[i+1],f[i+2],f[i+3]]; })(S.frames[0])")
    page.locator("#studioCanvas").click(position={"x": 128, "y": 128})
    depois = page.evaluate("(f => { const i=(16*32+16)*4; return [f[i],f[i+1],f[i+2],f[i+3]]; })(S.frames[0])")
    chk("C1 lapis pinta pixel central", antes != depois, f"{antes} -> {depois}")
    nAposC = page.evaluate("S.frames.length")
    chk("C2 sem frames extras ao pintar", nAposC == 6, f"n={nAposC}")

    # D. balde + undo
    page.click("button[data-tool='balde']")
    page.locator("#studioCanvas").click(position={"x": 168, "y": 88})  # celula (21,11)
    pintados = page.evaluate("S.frames[0].reduce((a,v,i)=>a+(i%4===3&&v===255?1:0),0)")
    chk("D1 balde preencheu area vazia", pintados > 300, f"opacos={pintados}")
    page.keyboard.press("Control+z")
    voltou = page.evaluate("S.frames[0].reduce((a,v,i)=>a+(i%4===3&&v===255?1:0),0)")
    chk("D2 undo voltou atras do balde", voltou < pintados, f"opacos={voltou} (< {pintados})")

    # E. export .p32
    p32 = page.evaluate("exportarP32()")
    linhas = p32.strip().split("\n")
    soma_ok = all(sum(int(p.split(":")[0]) for p in l.split(" ")[1:]) == 1024
                  for l in linhas if l.startswith("F "))
    n_f = sum(1 for l in linhas if l.startswith("F "))
    chk("E1 .p32 header + RLE soma 1024/frame", linhas[0] == "P32V1" and soma_ok and n_f == 6,
        f"{linhas[0]} frames={n_f}")

    # F. tocar no painel (modo 5 = custom)
    page.click("#btnStudioTocar")
    chk("F1 selModo=5 e forceContent=5", page.evaluate("document.getElementById('selModo').value") == "5"
        and page.evaluate("painel.forceContent") == 5)
    cur1 = page.evaluate("Array.from(painel.CUR.slice(0,1024)).join(',')")
    snap1 = page.evaluate("Array.from(document.getElementById('painelCanvas').getContext('2d').getImageData(0,0,207,207).data).join(',')")
    page.wait_for_timeout(450)
    cur2 = page.evaluate("Array.from(painel.CUR.slice(0,1024)).join(',')")
    snap2 = page.evaluate("Array.from(document.getElementById('painelCanvas').getContext('2d').getImageData(0,0,207,207).data).join(',')")
    chk("F2 painel anima no modo custom (CUR)", cur1 != cur2)
    chk("F3 painel anima no modo custom (canvas)", snap1 != snap2)
    page.screenshot(path=str(TMP / "studio_custom.png"), clip={"x": 900, "y": 0, "width": 600, "height": 500})

    # G. texto (modo 6 = letreiro)
    page.fill("#inpTexto", "OLA 777")
    page.click("#btnTextoTocar")
    chk("G1 forceContent=6", page.evaluate("painel.forceContent") == 6)
    t1 = page.evaluate("Array.from(document.getElementById('painelCanvas').getContext('2d').getImageData(0,0,207,207).data).join(',')")
    page.wait_for_timeout(500)
    t2 = page.evaluate("Array.from(document.getElementById('painelCanvas').getContext('2d').getImageData(0,0,207,207).data).join(',')")
    chk("G2 letreiro rola (marquee anima)", t1 != t2)
    page.screenshot(path=str(TMP / "studio_texto.png"), clip={"x": 900, "y": 0, "width": 600, "height": 500})

    # H. GIF (reload pra isolamento; demo inicial coracao = 4 frames)
    page.goto(f"http://127.0.0.1:{PORTA}/index.html"); page.wait_for_timeout(600)
    page.set_input_files("#fileGIF", str(gif_path)); page.wait_for_timeout(1500)
    n = page.evaluate("S.frames.length"); fps = page.evaluate("S.fps")
    chk("H1 GIF importou 5 frames (9 = 4 da demo inicial + 5), fps ~12-13", n == 9 and 11 <= fps <= 13, f"n={n} fps={fps}")
    quant = page.evaluate("(f => { const i=(10*32+10)*4; return [f[i],f[i+1],f[i+2]]; })(S.frames[1])")
    chk("H2 pixel quantizado na paleta LED", quant in ([255,85,85],[127,216,232],[247,248,252],[26,32,40]), str(quant))

    # I. imagens (2 PNGs => +2 frames)
    page.set_input_files("#fileImgs", pngs); page.wait_for_timeout(1200)
    n = page.evaluate("S.frames.length")
    chk("I1 imagens adicionaram 2 frames (11 total)", n == 11, f"n={n}")

    # J. captura final
    page.evaluate("carregarDemo('coracao')"); page.wait_for_timeout(400)
    page.screenshot(path=str(TMP / "studio_completo.png"), full_page=True)
    browser.close()

httpd.shutdown()
REL["console_erros_total"] = len(REL["console_erros"])
(TMP / "relatorio.json").write_text(json.dumps(REL, indent=1, ensure_ascii=False), encoding="utf-8")
falhas = [c for c in REL["checks"] if not c["ok"]]
print(f"\n=== {len(REL['checks'])} checks, {len(falhas)} falhas ===")
sys.exit(1 if falhas else 0)
