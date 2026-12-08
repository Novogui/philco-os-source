#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""
Gera o plano de melhoria visual da Home do PhilcoOS em PDF (>= 30 paginas).

Fonte unica de verdade: a lista CONTENT abaixo. O script emite duas saidas:
  - docs/PLANO_MELHORIA_HOME.pdf          (reportlab, A4, PT-BR)
  - docs/superpowers/plans/<...>.md       (Markdown para revisao no git)

Uso:
  python scripts/build_home_plan_pdf.py
"""

import io
import os
import re
import sys

from reportlab.lib import colors
from reportlab.lib.enums import TA_CENTER, TA_JUSTIFY, TA_LEFT
from reportlab.lib.pagesizes import A4
from reportlab.lib.styles import ParagraphStyle
from reportlab.lib.units import cm
from reportlab.pdfbase import pdfmetrics
from reportlab.platypus import (
    BaseDocTemplate,
    Frame,
    KeepTogether,
    NextPageTemplate,
    PageBreak,
    PageTemplate,
    Paragraph,
    Preformatted,
    Spacer,
    Table,
    TableStyle,
)

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PDF_OUT = os.path.join(ROOT, "docs", "PLANO_MELHORIA_HOME.pdf")
MD_OUT = os.path.join(
    ROOT, "docs", "superpowers", "plans", "2026-12-08-melhoria-home-visual.md"
)

# --------------------------------------------------------------------- paleta
INK = colors.HexColor("#12151C")
INK_SOFT = colors.HexColor("#4A5160")
ACCENT = colors.HexColor("#B8860B")
ACCENT_SOFT = colors.HexColor("#E8C97A")
RULE = colors.HexColor("#C9CEDA")
BAND = colors.HexColor("#F2F4F8")
BAND_DARK = colors.HexColor("#E3E7EF")
PAPER = colors.white

PW, PH = A4
ML = MR = 1.9 * cm
MT = 2.1 * cm
MB = 1.9 * cm
AVAIL = PW - ML - MR

# --------------------------------------------------------------------- estilos
S = {}
S["cover_title"] = ParagraphStyle(
    "cover_title", fontName="Helvetica-Bold", fontSize=26, leading=31,
    textColor=INK, alignment=TA_LEFT, spaceAfter=6,
)
S["cover_sub"] = ParagraphStyle(
    "cover_sub", fontName="Helvetica", fontSize=13, leading=18,
    textColor=INK_SOFT, spaceAfter=4,
)
S["cover_kicker"] = ParagraphStyle(
    "cover_kicker", fontName="Helvetica-Bold", fontSize=9.5, leading=13,
    textColor=ACCENT, spaceAfter=10,
)
S["h1"] = ParagraphStyle(
    "h1", fontName="Helvetica-Bold", fontSize=17, leading=21,
    textColor=INK, spaceBefore=4, spaceAfter=10,
)
S["h2"] = ParagraphStyle(
    "h2", fontName="Helvetica-Bold", fontSize=12.6, leading=16,
    textColor=INK, spaceBefore=12, spaceAfter=6,
)
S["h3"] = ParagraphStyle(
    "h3", fontName="Helvetica-BoldOblique", fontSize=10.8, leading=14,
    textColor=ACCENT, spaceBefore=9, spaceAfter=4,
)
S["body"] = ParagraphStyle(
    "body", fontName="Helvetica", fontSize=9.7, leading=14.2,
    textColor=INK, alignment=TA_JUSTIFY, spaceAfter=6,
)
S["body_tight"] = ParagraphStyle(
    "body_tight", parent=S["body"], spaceAfter=2,
)
S["bullet"] = ParagraphStyle(
    "bullet", parent=S["body"], leftIndent=13, bulletIndent=2,
    spaceAfter=3, alignment=TA_LEFT,
)
S["num"] = ParagraphStyle(
    "num", parent=S["body"], leftIndent=17, bulletIndent=2,
    spaceAfter=4, alignment=TA_LEFT,
)
S["code"] = ParagraphStyle(
    "code", fontName="Courier", fontSize=7.6, leading=9.6,
    textColor=colors.HexColor("#1B2430"), spaceAfter=0,
)
S["caption"] = ParagraphStyle(
    "caption", fontName="Helvetica-Oblique", fontSize=8.2, leading=11,
    textColor=INK_SOFT, spaceBefore=3, spaceAfter=10, alignment=TA_LEFT,
)
S["cell"] = ParagraphStyle(
    "cell", fontName="Helvetica", fontSize=7.9, leading=10.2, textColor=INK,
)
S["cell_b"] = ParagraphStyle(
    "cell_b", fontName="Helvetica-Bold", fontSize=7.9, leading=10.2, textColor=INK,
)
S["cell_head"] = ParagraphStyle(
    "cell_head", fontName="Helvetica-Bold", fontSize=7.9, leading=10.2,
    textColor=colors.white,
)
S["callout"] = ParagraphStyle(
    "callout", fontName="Helvetica", fontSize=9.3, leading=13.6,
    textColor=INK, spaceAfter=0,
)
S["toc"] = ParagraphStyle(
    "toc", fontName="Helvetica", fontSize=9.4, leading=15, textColor=INK,
)

# --------------------------------------------------------------------- helpers


from xml.sax.saxutils import escape as _xesc


def esc(t):
    return _xesc(t)


def fmt(t, code_size=7.6):
    """Mini markdown -> reportlab: **negrito**, `codigo`, _it_."""
    t = esc(t)
    t = re.sub(r"\*\*(.+?)\*\*", r"<b>\1</b>", t)
    t = re.sub(r"`(.+?)`",
               r'<font face="Courier" size="%s">\1</font>' % code_size, t)
    t = re.sub(r"(?<![\w_])_([^_]+)_(?![\w_])", r"<i>\1</i>", t)
    return t


def md(t):
    """Mini markdown -> texto simples (para a saida .md)."""
    t = t.replace("`", "")
    t = re.sub(r"\*\*(.+?)\*\*", r"**\1**", t)
    t = re.sub(r"(?<![\w_])_([^_]+)_(?![\w_])", r"_\1_", t)
    return t


def H1(t):
    return ("h1", t)


def H2(t):
    return ("h2", t)


def H3(t):
    return ("h3", t)


def P(t):
    return ("p", t)


def B(items):
    return ("bul", items)


def NUM(items):
    return ("num", items)


def CODE(t, caption=None):
    return ("code", (t, caption))


def TBL(header, rows, widths=None, caption=None):
    return ("tbl", (header, rows, widths, caption))


def NOTE(t):
    return ("note", t)


def PB():
    return ("pb", None)


# --------------------------------------------------------------------- page deco

DOC_TITLE = "Plano de Melhoria Visual da Home"


def _footer(canvas, doc):
    canvas.saveState()
    canvas.setFont("Helvetica", 7.4)
    canvas.setFillColor(INK_SOFT)
    canvas.drawString(ML, 1.05 * cm, "PhilcoOS Ultra 777 -- " + DOC_TITLE)
    canvas.drawRightString(PW - MR, 1.05 * cm, "pag. %d" % doc.page)
    canvas.setStrokeColor(RULE)
    canvas.setLineWidth(0.4)
    canvas.line(ML, 1.5 * cm, PW - MR, 1.5 * cm)
    canvas.restoreState()


def _cover(canvas, doc):
    canvas.saveState()
    band_h = 6.2 * cm
    canvas.setFillColor(colors.HexColor("#0B0E14"))
    canvas.rect(0, PH - band_h, PW, band_h, stroke=0, fill=1)
    canvas.setFillColor(ACCENT_SOFT)
    canvas.rect(0, PH - band_h, PW, 0.22 * cm, stroke=0, fill=1)
    canvas.setFillColor(colors.HexColor("#0B0E14"))
    canvas.setFont("Helvetica-Bold", 10)
    canvas.drawString(ML, PH - 2.2 * cm, "PHILCOOS ULTRA 777")
    canvas.setFont("Helvetica", 8.6)
    canvas.setFillColor(colors.HexColor("#9AA3B4"))
    canvas.drawString(ML, PH - 2.95 * cm,
                      "Home ativa  -  com.philco.dynbar  -  Android 4.4.2 / API 19")
    canvas.drawString(ML, PH - 3.6 * cm,
                      "1280x720  -  SoC Realtek RTD298X  -  ~512 MB RAM  -  D-pad")
    canvas.setStrokeColor(RULE)
    canvas.setLineWidth(0.5)
    canvas.line(ML, 1.5 * cm, PW - MR, 1.5 * cm)
    canvas.setFont("Helvetica", 7.4)
    canvas.setFillColor(INK_SOFT)
    canvas.drawString(ML, 1.05 * cm, "Documento de trabalho -- revisao do dono do produto")
    canvas.drawRightString(PW - MR, 1.05 * cm, "pag. %d" % doc.page)
    canvas.restoreState()


def _render(content):
    """Converte a lista CONTENT em flowables do reportlab."""
    out = []
    for kind, payload in content:
        if kind == "h1":
            out.append(Paragraph(fmt(payload), S["h1"]))
            out.append(Spacer(1, 2))
            rule = Table([[""]], colWidths=[AVAIL], rowHeights=[1.4])
            rule.setStyle(TableStyle([
                ("BACKGROUND", (0, 0), (-1, -1), ACCENT),
                ("LEFTPADDING", (0, 0), (-1, -1), 0),
                ("RIGHTPADDING", (0, 0), (-1, -1), 0),
                ("TOPPADDING", (0, 0), (-1, -1), 0),
                ("BOTTOMPADDING", (0, 0), (-1, -1), 0),
            ]))
            out.append(rule)
            out.append(Spacer(1, 10))
        elif kind == "h2":
            out.append(Paragraph(fmt(payload), S["h2"]))
        elif kind == "h3":
            out.append(Paragraph(fmt(payload), S["h3"]))
        elif kind == "p":
            out.append(Paragraph(fmt(payload), S["body"]))
        elif kind == "bul":
            for it in payload:
                out.append(Paragraph(fmt(it), S["bullet"], bulletText="\u2022"))
        elif kind == "num":
            for i, it in enumerate(payload, 1):
                out.append(Paragraph(fmt(it), S["num"], bulletText="%d." % i))
        elif kind == "note":
            inner = Table([[Paragraph(fmt(payload), S["callout"])]],
                          colWidths=[AVAIL])
            inner.setStyle(TableStyle([
                ("BACKGROUND", (0, 0), (-1, -1), BAND),
                ("LINEBEFORE", (0, 0), (0, -1), 2.4, ACCENT),
                ("BOX", (0, 0), (-1, -1), 0.4, RULE),
                ("LEFTPADDING", (0, 0), (-1, -1), 9),
                ("RIGHTPADDING", (0, 0), (-1, -1), 9),
                ("TOPPADDING", (0, 0), (-1, -1), 7),
                ("BOTTOMPADDING", (0, 0), (-1, -1), 7),
            ]))
            out.append(inner)
            out.append(Spacer(1, 8))
        elif kind == "code":
            text, caption = payload
            pre = Preformatted(text, S["code"])
            box = Table([[pre]], colWidths=[AVAIL])
            box.setStyle(TableStyle([
                ("BACKGROUND", (0, 0), (-1, -1), BAND),
                ("BOX", (0, 0), (-1, -1), 0.4, RULE),
                ("LEFTPADDING", (0, 0), (-1, -1), 8),
                ("RIGHTPADDING", (0, 0), (-1, -1), 8),
                ("TOPPADDING", (0, 0), (-1, -1), 6),
                ("BOTTOMPADDING", (0, 0), (-1, -1), 6),
            ]))
            if caption:
                out.append(KeepTogether([
                    box,
                    Spacer(1, 3),
                    Paragraph(fmt(caption), S["caption"]),
                ]))
            else:
                out.append(box)
                out.append(Spacer(1, 8))
        elif kind == "tbl":
            header, rows, widths, caption = payload
            # codigo dentro de celula usa corpo menor: evita estouro da coluna
            # com nomes de arquivo longos (que o ReportLab nao quebra).
            data = [[Paragraph(fmt(c, code_size=6.8), S["cell_head"])
                     for c in header]]
            for r in rows:
                data.append([Paragraph(fmt(c, code_size=6.8), S["cell"])
                             for c in r])
            if widths is None:
                widths = [AVAIL / float(len(header))] * len(header)
            else:
                total = sum(widths)
                widths = [w * AVAIL / total for w in widths]
            # a legenda entra como ultima linha da tabela (span total): assim ela
            # nunca fica orfa numa pagina sozinha.
            if caption:
                data.append([Paragraph(fmt(caption, code_size=6.8), S["caption"])])
            t = Table(data, colWidths=widths, repeatRows=1, hAlign="LEFT")
            style = [
                ("BACKGROUND", (0, 0), (-1, 0), colors.HexColor("#232936")),
                ("VALIGN", (0, 0), (-1, -1), "TOP"),
                ("GRID", (0, 0), (-1, -1), 0.4, RULE),
                ("LEFTPADDING", (0, 0), (-1, -1), 5),
                ("RIGHTPADDING", (0, 0), (-1, -1), 5),
                ("TOPPADDING", (0, 0), (-1, -1), 4),
                ("BOTTOMPADDING", (0, 0), (-1, -1), 4),
                ("ROWBACKGROUNDS", (0, 1), (-1, -1), [PAPER, BAND]),
            ]
            if caption:
                style += [
                    ("SPAN", (0, -1), (-1, -1)),
                    ("BACKGROUND", (0, -1), (-1, -1), PAPER),
                    ("LINEBEFORE", (0, -1), (-1, -1), 0, PAPER),
                    ("LINERIGHT", (0, -1), (-1, -1), 0, PAPER),
                    ("LINEBELOW", (0, -1), (-1, -1), 0, PAPER),
                    ("LINEABOVE", (0, -1), (-1, -1), 0.4, RULE),
                    ("TOPPADDING", (0, -1), (-1, -1), 3),
                    ("BOTTOMPADDING", (0, -1), (-1, -1), 9),
                ]
            t.setStyle(TableStyle(style))
            out.append(t)
            out.append(Spacer(1, 8))
        elif kind == "pb":
            out.append(PageBreak())
    return out


def _markdown(content):
    lines = []
    lines.append("# Plano de Melhoria Visual da Home -- PhilcoOS Ultra 777\n")
    lines.append("> Documento de trabalho gerado por `scripts/build_home_plan_pdf.py`.")
    lines.append("> PDF: `docs/PLANO_MELHORIA_HOME.pdf`\n")
    for kind, payload in content:
        if kind == "h1":
            lines.append("\n## " + md(payload) + "\n")
        elif kind == "h2":
            lines.append("\n### " + md(payload) + "\n")
        elif kind == "h3":
            lines.append("\n#### " + md(payload) + "\n")
        elif kind == "p":
            lines.append(md(payload) + "\n")
        elif kind == "bul":
            for it in payload:
                lines.append("- " + md(it))
            lines.append("")
        elif kind == "num":
            for i, it in enumerate(payload, 1):
                lines.append("%d. %s" % (i, md(it)))
            lines.append("")
        elif kind == "note":
            lines.append("> **Nota** -- " + md(payload) + "\n")
        elif kind == "code":
            text, caption = payload
            lines.append("```")
            lines.append(text.rstrip())
            lines.append("```")
            if caption:
                lines.append("*" + md(caption) + "*")
            lines.append("")
        elif kind == "tbl":
            header, rows, widths, caption = payload
            lines.append("| " + " | ".join(md(h) for h in header) + " |")
            lines.append("|" + "|".join(["---"] * len(header)) + "|")
            for r in rows:
                lines.append("| " + " | ".join(md(c).replace("\n", " ") for c in r) + " |")
            lines.append("")
            if caption:
                lines.append("*" + md(caption) + "*\n")
        elif kind == "pb":
            lines.append("\n---\n")
    return "\n".join(lines)


# =============================================================================
# CONTEUDO DO PLANO
# =============================================================================

CONTENT = []

# --------------------------------------------------------------- CAPA / FRONT
CONTENT += [
    H1("Sumario executivo"),
    P("Este documento e o plano de trabalho para corrigir a qualidade percebida da Home do "
      "PhilcoOS Ultra 777. O pedido do dono do produto, literal, foi: *\"a Home esta beeeem "
      "ruim de primeira vista\"*, *\"o RGB ta horroroso\"* e *\"a visibilidade da Home ta ruim\"*. "
      "Este plano traduz essa queixa em causas tecnicas verificaveis, em um sistema visual "
      "proposto e em um roadmap executavel dentro das restricoes reais do aparelho."),
    P("A conclusao do diagnostico e curta e direta: **a Home nao esta feia por falta "
      "de ornamento, esta ilegivel por excesso de planos concorrentes**. Hoje tres sistemas "
      "desenhados para|Coexistir disputam a mesma atencao do usuario no primeiro segundo de "
      "tela: (a) a foto de fundo em 1280x720, (b) a camada de luz RGB animada do "
      "`AuroraFxView`, e (c) o conjunto de textos, cartoes e vidro desenhados por cima. O "
      "resultado e uma imagem de primeira vista sem hierarquia: tudo pede atencao, nada "
      "comanda."),
    P("O plano proposes uma correcao estrutural, nao cosmetica: **organizar a tela em tres "
      "planos explicitos** -- 1o plano (foco e acao), 2o plano (contexto) e 3o plano (atmosfera) "
      "-- e fazer cada elemento saber em qual plano ele vive. O RGB deixa de ser um efeito "
      "aplicado sobre a tela e passa a ser o 3o plano, com orcamento de opacidade limitado e "
      "uma regra dura de nao competir com texto. O wallpaper deixa de ser cenario e passa a ser "
      "o fundo material de um sistema de veus medidos."),
    H2("O problema em uma pagina"),
    TBL(
        ["Sintoma relatado", "Causa tecnica", "Onde esta"],
        [
            ["\"RGB horroroso\" / luz estranha",
             "A camada de FX cobre 100% da tela e usa um acento de 100% de alpha sobre o topo "
             "e o rodape, somado a 14 barras de luz no rodape; o `level` default era 50.",
             "`ui/AuroraFxView.java:42-43`, `:128-134`, `:140-200`"],
            ["\"Home ruim de primeira vista\"",
             "Tres fluxos de informacao simultaneos (foto + aura + 4 faixas de veu + vidro) disputam a "
             "mesma area util; nao existe regra que diga quem manda.",
             "`ui/HomeSurface.java:440-460`"],
            ["\"Visibilidade ruim\"",
             "O contraste e resolvido por 4 veus independentes com a escolha de tinta binaria por "
             "faixa; nao ha piso unico de legibilidade para o conjunto da tela.",
             "`ui/HomeSurface.java:147-164`, `:387-409`"],
            ["Cortes na barra",
             "`onMeasure` reservava `dp(149)` enquanto `MODE_REMOTE` exige `dp(180)` e o grid "
             "de `MODE_INPUT` exige `dp(260)`; o conteudo fora da altura medida nao era "
             "desenhado.",
             "`DynamicBarView.java:430-459` (corrigido)"],
            ["Home \"morta\" / sem respiro",
             "A hierarquia nao distingue estado ativo de estado de repouso: o mesmo peso "
             "visual aparece para o item em foco e para o item vizinho.",
             "`ui/HomeSurface.java:486-520`"],
        ],
        widths=[26, 46, 28],
        caption="Tabela 1 -- Sintoma, causa e local. Todas as referencias de linha foram "
                "verificadas no codigo em 2026-12-08.",
    ),
    H2("Decisoes estruturantes do plano"),
    NUM([
        "**A Home passa a ter tres planos nomeados.** Todo componente visual e classificado "
        "como 1o, 2o ou 3o plano. O plano determina orcamento de contraste, taxa de animacao e "
        "reacao ao foco.",
        "**O RGB e rebaixado a 3o plano.** Ele deixa de ser um efeito de tela cheia e passa a "
        "ser uma atmosfera com teto de opacidade por regiao, verificavel por medicao.",
        "**O wallpaper deixa de ser cenario solto e passa a ser substrate medido.** Os veus "
        "existentes sao mantidos, mas passam a ter uma regra unica de contraste minima "
        "aplicada ao conjunto, e nao apenas a cada faixa isoladamente.",
        "**O foco ganha um unico vetor de leitura.** Anel branco, elevacao de tinta e um unico "
        "elemento de maior peso. Todo o resto recua.",
        "**Funcoes de 2o e 3o plano sao deliberadas, nao acidentais.** O capitulo 4 cataloga "
        "cada uma delas, o que muda, por que e legal (nao disputa atencao com o 1o plano) e "
        "como medir.",
        "**Nada muda de contrato.** API 19, D-pad only, sem Compose/WebView, middleware Realtek "
        "preservado, assinatura v1 e `armeabi-v7a` mantidos. O plano e de pintura, nao de "
        "re-arquitetura.",
    ]),
    H2("Resultado esperado"),
    P("Ao fim do roadmap, a Home deve: (1) ter um ponto focal inequivoco no primeiro quadro; "
      "(2) nunca expor texto com contraste abaixo de 4,5:1 em nenhum dos 15 papeis de parede; "
      "(3) ter atmosfera perceptivel como ambiente e nao como filtro; (4) oferecer as "
      "funcionalidades de 2o e 3o plano de forma discoverable sem competir com a acao "
      "principal; e (5) continuar operando com folga dentro de ~512 MB de RAM e sem alocacao "
      "por quadro no `onDraw`."),
    NOTE("**Escopo do documento.** Este e um plano de melhoria visual, nao uma implementacao. "
         "As correcoes de emergencia ja aplicadas (corte da barra e reducao do RGB) estao "
         "registradas na secao 3 e servem de linha de base, nao de resultado final."),
    PB(),
]

# --------------------------------------------------------------- 1. ESCOPO
CONTENT += [
    H1("1. Escopo, restricoes e nao-objetivos"),
    P("Toda proposta deste plano e avaliada contra as restricoes reais do produto. Uma "
      "proposta visual que nao cabe nestas restricoes nao e proposta: e descarte. As "
      "restricoes abaixo sao o filtro de admissao de qualquer item do roadmap."),
    H2("1.1 Restricoes do aparelho (inalegociavel)"),
    TBL(
        ["Dimensao", "Valor", "Consequencia para o design visual"],
        [
            ["Sistema", "Android 4.4.2 / API 19",
             "Sem `letterSpacing`, sem `elevation`, sem `BlurMaskFilter` confiavel, sem "
             "`RenderEffect`. Todo relevo e desenhado no Canvas."],
            ["Resolucao", "1280x720 (nativa)",
             "Grade fixa de 1280x720. Nao ha margem para densidade maior; ha margem para "
             "hierarquia por peso e cor."],
            ["RAM", "~512 MB totais",
             "Wallpapers 1280x720 em `drawable-nodpi` custam ~120-320 KB descomprimido cada. "
             "Miniaturas precisam ser separadas."],
            ["GPU / Canvas", "Realtek RTD298X, Canvas HW-accelerated",
             "Zero alocacao por quadro. `LAYER_TYPE_SOFTWARE` nao pode ser adotado "
             "(`HomeSurface.java:171-172`)."],
            ["Entrada", "D-pad apenas (setas + OK + Back)",
             "Nao existe hover, cursor, tooltip por mouse. 'Discoverability' precisa ser "
             "resolvida por foco, ordem de leitura e rotulos, nunca por dica posicional."],
            ["Firmware", "Realtek / CVTE",
             "`TvManager`, `SourceMenu`, `TSB_Tv`, `RTKSettings`, servico de chave IR, tuner e "
             "HAL de audio/video sao intocaveis."],
            ["Empacotamento", "v1 signing + `armeabi-v7a`",
             "Sem APK modern; `enableV2Signing false`; `conscrypt-android:2.5.2` e a unica "
             "lib nativa."],
        ],
        widths=[18, 24, 58],
        caption="Tabela 2 -- Restricoes que filtram qualquer proposta do plano.",
    ),
    H2("1.2 O que este plano propoe"),
    B([
        "Um **sistema de planos** (1o / 2o / 3o) documentado e aplicado ao codigo de desenho.",
        "Uma **regra de contraste unificada** para a Home inteira, com piso de 4,5:1 para texto "
        "e 3:1 para elementos graficos de significado.",
        "Uma **taxa de reducao de contraste do RGB** com teto por regiao e verificacao por "
        "medicao de luminancia.",
        "O **catalogo de funcoes legais de 2o e 3o plano**, com regras de promocao e rebaixamento.",
        "Um **roadmap por fases**, cada uma com criterio de aceite objective.",
        "Um **conjunto de metricas de aceitacao** (numericas e qualitativas) que possa ser "
        "rodado antes e depois de cada fase.",
    ]),
    H2("1.3 Nao-objetivos (o que NAO muda)"),
    B([
        "Nao se reescreve a Home. O `HomeSurface` continua sendo um unico `View` com Canvas; "
        "nao ha fragmentacao em componentes, nem `RecyclerView`, nem hierarquia de layout XML.",
        "Nao se muda o modelo de navegacao. Rail, dock e card de musica mantem suas funcoes e "
        "ordem de foco.",
        "Nao se muda nenhum contrato de API publica do app (Intents, binder do "
        "`RemoteCommandService`, endpoints HTTP da Central Remota).",
        "Nao se tocam os componentes de middleware Realtek.",
        "Nao se adiciona dependencia. O build roda `--offline`; qualquer biblioteca nova "
        "quebraria a reproducibility do pipeline.",
        "Nao se promete frame-time. A ROM nao expoe `gfxinfo` (`AGENTS.md`, armadilhas); a "
        "metrica de desempenho usa PSS e ausencia de erros em logcat.",
        "Nao se redesenha o conteudo dos icones de terceiros nem o catalogo de apps.",
    ]),
    H2("1.4 Como o plano se relaciona com o que ja foi feito"),
    P("Antes deste plano, duas correcoes pontuais ja foram aplicadas e buildadas para "
      "destravar a percepcao do dono: o **corte da folha da barra** (alturas de folha "
      "subestimadas, ver Tabela 1) e a **reducao do RGB** (`ambientLevel` 50 -> 25, cor "
      "fallback `Theme.ACCENT` -> `Theme.AMBER`). Ambas as mudancas estao descritas em 2.1 "
      "e 2.12 como linha de base. Elas reduzem o pior dos sintomas, mas nao resolvem a "
      "questao de hierarquia -- que e o objeto deste plano."),
    PB(),
]

# --------------------------------------------------------------- 2. DIAGNOSTICO
CONTENT += [
    H1("2. Diagnostico -- por que a Home esta ruim de primeira vista"),
    P("Esta secao desmonta a queixa do dono em causas verificaveis no codigo. Cada item tem "
      "um identificador (`D-xx`) que sera referenciado nas fases do roadmap. A ordem nao e "
      "arbitraria: comeca pelo que ocupa mais area de tela (maior impacto perceptual) e desce "
      "para o detalhe fino."),
    H2("2.1 D-01 -- A camada RGB disputa com o conteudo"),
    P("O `AuroraFxView` e adicionado ao `FrameLayout` raiz como `match_parent` **antes** da "
      "barra (`HomeActivity.java:206-209`), o que o coloca por baixo de todo conteudo, mas "
      "ainda por cima do wallpaper e por baixo dos textos. Em repouso (estagio 0) ele desenha "
      "um gradiente linear do topo ate 32% da altura com alpha `9 * k * breathe` "
      "(`AuroraFxView.java:173-180`); quando a barra esta ativa (estagio 2) acrescenta um "
      "pulso de `22 + 14 * pulse` alpha na faixa de 6% do topo e da base (`:182-191`), mais "
      "14 barras de luz no rodape com alpha `26 * k` (`:156-171`)."),
    P("Com `level = 50` (padrao antigo) isso significava alpha efetivo de 13 no topo em "
      "repouso e ate 18 nas barras do rodape quando a barra esta ativa -- por cima de uma foto "
      "de 1280x720. O resultado e um tingimento global que o usuario descreveu como "
      "*\"horroroso\"* e que, pior, **nao carrega informacao nenhuma**: nenhuma borda, "
      "nenhum limite, nenhuma profundidade. E apenas cor sobre cor."),
    NOTE("**Principio aplicavel.** Atmosfera e licenca para temperatura ambiente, nao para "
         "ofuscar informacao. Se uma camada de luz nao ajuda a ler o que esta embaixo, ela "
         "nao deveria existir no primeiro plano visual."),
    H2("2.2 D-02 -- Nao existe hierarquia: tudo esta no mesmo plano"),
    P("A Home atual e desenhada como uma sequencia de camadas de igual importancia "
      "(`HomeSurface.java:440-460`): fundo, quatro veus, marca, rail, relogio, Wi-Fi, card "
      "de musica, dock, overlays. O unico diferenciador entre o item em foco e os vizinhos e "
      "um retangulo arredondado com `Theme.SURFACE_FOCUS` (`0x33FFFFFF`, 20% de alpha) mais "
      "um anel branco de 2px (`HomeSurface.java:493-500`)."),
    P("Isso e insuficiente. Em uma tela de 1280x720 vista a 3 metros, com brilho de TV e "
      "sem cursor, a diferenca entre 20% de alpha e nada e perceptivel, mas **nao "
      "diretiva**: o olho nao tem um ponto de entrada. A marca *PHILCO* ocupa o topo "
      "esquerdo, o relogio grande ocupa o centro, o card de musica aparece no meio-baixo e o "
      "dock ocupa a base. Quatro candidatos a ponto de entrada, nenhum vencedor."),
    H2("2.3 D-03 -- O contraste e resolvido por faixa, nao pela tela"),
    P("O sistema de veus e tecnicamente sofisticado e medido: quatro faixas (`BAND_Y0 = "
      "{6, 110, 396, 486}`, `BAND_Y1 = {66, 360, 512, 690}`) com sondagem de luminancia em "
      "uma grade de 256x144 (`HomeSurface.java:147-164`), e a escolha de tinta clara ou "
      "escura por faixa (`:396-409`). O problema nao e o mecanismo -- e a granularidade."),
    P("Cada faixa decide sozinha se o fundo e \"papel\" (claro) ou \"cinema\" (escuro). O "
      "resultado possivel -- e ja observado em screenshots do sweep de 15 papeis -- e uma tela "
      "com o topo em tinta escura sobre fundo escuro, o meio em tinta clara sobre fundo "
      "claro, e a base em tinta escura outra vez. A transicao entre tintas dentro da mesma "
      "tela e visualmente confusa: parece um defeito de renderizacao, nao uma decisao de "
      "design."),
    H2("2.4 D-04 -- O vidro do rail compete com o conteudo do rail"),
    P("O rail recebe uma bandeja de vidro propria (`HomeSurface.java:486-492`) porque o veu "
      "do topo termina em y=352 e o rail desce ate y=492. A bandeja usa `Theme.GLASS_DARK` "
      "(`0x99141A24`, 60% de um azul-acinzentado) no modo cinema e `Theme.GLASS_PAPER` "
      "(`0xE6F7F8FC`, 90% de branco) no modo papel. Um painel de 96% de opacidade de branco "
      "no modo papel e mais forte do que o texto que ele deveria proteger."),
    H2("2.5 D-05 -- O dock e a maior massa visual da tela"),
    P("`DOCK_W = 1072` e `DOCK_H = 150` (`HomeSurface.java:60`), com tiles de 112x104 e gap "
      "de 6 (`DOCK_TILE_Y = 556`). Sao seis a sete tiles mais o item *\"Ver todos\"*. A base "
      "da tela e, portanto, ocupada por uma fileira dezenove tiles equivalente a "
      "aproximadamente 15% da area da tela, cada um com icone, rotulo e superficie propria. "
      "Nenhum deles esta em foco no primeiro quadro, mas todos competem com o relogio grande "
      "que esta no centro."),
    H2("2.6 D-06 -- O card de musica e um bloco opaco no meio da tela"),
    P("O card de musica aparece apenas quando o `PlayerStateRepository` conhece uma faixa "
      "(`HomeSurface.java:456`), o que e correto -- nada de faixa inventada. Mas quando "
      "aparece, ocupa `MUSIC_Y = 406`, `MUSIC_W = 520`, `MUSIC_H = 96` e recebe um veu "
      "proprio (`BAND_Y0[2] = 396`, `BAND_Y1[2] = 512`), adicionando mais uma regiao de "
      "tinta potencialmente invertida no meio da composicao."),
    H2("2.7 D-07 -- A barra dinamica e um objeto visual de alta densidade"),
    P("A `DynamicBarView` e desenhada em cima de tudo, com 12 modos (`MODE_VOLUME`, `WIFI`, "
      "`MUSIC`, `CLOCK`, `MUTE`, `GAMING`, `INPUT`, `REMOTE`, `PERF`, `WEATHER`, "
      "`BRIGHTNESS`, `EQ`), 12 gradientes de acento pre-gerados (`DynamicBarView.java:276-281`) "
      "e uma folha expansivel com conteudo proprio. O modo `INPUT` desenha um grid de 5 "
      "celulas em coluna unica; o modo `EQ`, 4 celulas. Sao surfaces densas, e a folha "
      "ocupa ate `dp(260)` de altura."),
    H2("2.8 D-08 -- Movimento nao esta hierarquizado por importancia"),
    P("O `HomeSurface` roda um tick de relogio a 1 s e um frame dedicado a 25 fps "
      "(`FRAME_MS = 40`, `HomeSurface.java:121-133`) **apenas enquanto ha musica tocando** "
      "-- isso ja e uma decisao boa e deve ser preservada. O `AuroraFxView`, porem, roda a "
      "~30 fps (`FRAME_MS = 33`, `AuroraFxView.java:39`) sempre que `stage() > 0` ou durante "
      "os primeiros 3 segundos de vida da view (`:115-118`). O resultado e que uma camada "
      "de atmosfera nao Prioritaria pode consumir o orcamento de frames de uma camada que "
      "contem informacao."),
    H2("2.9 D-09 -- O estado de repouso e indistinguivel do estado ativo"),
    P("Nao ha distincao visual entre \"a Home esta esperando, nada mudou\" e \"a Home esta "
      "esperando, algo mudou\". O unico sinal e a animacao, e ela esta ligada no estado "
      "atmosferico. O usuario nao consegue dizer se a tela esta viva ou travada. Isso e o "
      "oposto do que o dono pediu quando disse que a Home estava *\"morta\"* -- e a solucao "
      "atemporal correta para uma tela morta nao e mais movimento, e **hierarquia**."),
    H2("2.10 D-10 -- A tipografia nao tem escala semantica suficiente"),
    P("`Theme.java:27-34` define `TEXT` (100%), `TEXT_MUTED_STRONG` (90%), `TEXT_MUTED` "
      "(80%), `TEXT_FAINT` (70%), `TEXT_ON_LIGHT` (100% sobre papel) e `INK_MUTED` (85% "
      "escuro). Os valores foram calibrados por medicao de contraste (UI-002) e devem ser "
      "preservados como piso. O problema e que **faltam os niveis acima**: nao existe um "
      "token de texto de titulo de escala grande (o relogio), nem um token de "
      "rotulo-de-sistema (o nome do modo na barra). Com 6 tokens para 3 papers, a "
      "distincao entre \"secundario\" e \"terciario\" e feita no olho, nao por token."),
    H2("2.11 D-11 -- O cache de miniaturas de wallpaper e racing"),
    P("`Overlays.java:76` declara `private Bitmap[] wallThumbs` sem `volatile`. A escrita "
      "ocorre na thread daemon de decode (`:673`) e a leitura na thread de UI (`:649`). "
      "Sem `volatile`, a thread de UI pode observar um array parcialmente inicializado ou "
      "stale. `wallThumbsLoading` (`:77`) tem o mesmo problema. E um defeito real, "
      "independente do plano visual, mas pertence a mesma area (o overlay de papeis)."),
    H2("2.12 D-12 -- Invalidacao de surface fora da thread de UI"),
    P("`HomeActivity.java:395` implementa `invalidateSurface()` chamando `home.invalidate()` "
      "direto. Esse metodo e acionado por `Overlays.java:679`, dentro do callback da thread "
      "daemon que decodifica as miniaturas. `View.invalidate()` em Android 4.4.2 chama "
      "`ViewRootImpl.checkThread()` e lanca `CalledFromWrongThreadException` quando chamado "
      "de fora da thread principal. O crash e latente (so ocorre quando o overlay de papeis "
      "e aberto durante a decodificacao) e por isso ainda nao aparece no historico de "
      "dropbox -- mas e um crash esperando."),
    H2("2.13 D-13 -- O estado `repeat_mode` nao sobrevive a reinicio do servico"),
    P("A preferencia `repeat_mode` e lida por `MusicActivity.onCreate()` "
      "(`media/MusicActivity.java:263`) e passada ao servico por `setQueue()`. Mas "
      "`MusicPlaybackService.onCreate()` (`media/MusicPlaybackService.java:46-51`) restaura "
      "apenas `last_uri` e `playback_status`; o `PlaybackQueue` nasce com "
      "`repeatMode = 0` (`media/PlaybackQueue.java:21`). Se o servico reiniciar sozinho, sem "
      "a Activity, o modo de repeticao volta para OFF. Foi exatamente isso que o dono "
      "observou (`repeat_mode` revertendo 1 -> 0). Este item e **estado de produto**, nao "
      "visual, mas esta registrado aqui porque o capitulo de atmosfera rebaixa o servico a um "
      "estado de segundo plano e precisa que o estado do player seja coerente ao voltar ao "
      "primeiro plano."),
    H2("2.14 D-14 -- O sweep de 15 papeis nao foi distinguishido por visao"),
    P("A prova numerica do bake dos papeis 01-05 existe (Laplaciano +228,4%; identidade do "
      "pipeline 86,6/86,7%) mas a avaliacao visual nao distinguiu as variantes A/B35/B55. "
      "Isso significa que o pipeline de baking esta correto e que **a diferenca perceptual "
      "e pequena demais** -- o que e informacao util: o ganho visual do bake e marginal "
      "comparado ao ganho de hierarquia. Prioridade de roadmap ja deve refletir isso."),
    PB(),
]

# --------------------------------------------------------------- 3. SISTEMA DE PLANOS
CONTENT += [
    H1("3. Sistema de planos -- a correcao estrutural"),
    P("O plano central deste documento. A Home deixa de ser um conjunto de superficies "
      "sobrepostas e passa a ser uma composicao com tres planos de leitura explicitos. A "
      "regra e simples de recordar e checavel: **cada elemento visual pertence a um plano, e "
      "cada plano tem um orcamento de atencao fixo**."),
    H2("3.1 Definicao dos tres planos"),
    TBL(
        ["Plano", "Nome", "Quem vive aqui", "Orcamento de atencao", "Reage ao foco?"],
        [
            ["1o", "Acao",
             "O item em foco: rail, card de musica, tile do dock, item da barra, item de "
             "overlay, foco do sistema.",
             "Exclusivo. Um unico elemento focalizavel visivel por vez.",
             "Sim -- e a unica fonte de movimento de escala."],
            ["2o", "Contexto",
             "Relogio, data, Wi-Fi, estado do player, clima, modo da barra, rotulo de "
             "atalho, pip de atividade, progresso, badges.",
             "Compartilhado e subordinado. Contexto e leitura opcional.",
             "Sim, mas apenas com rebaixamento de peso (nao com animacao propria)."],
            ["3o", "Atmosfera",
             "Aura RGB, brilho de topo, papel de parede, grade de fundo, reflexos.",
             "Nenhum. Nao pode competir em brilho nem em saturacao com 1o ou 2o.",
             "Nao. Reage apenas ao estado do app, nunca ao item focalizado."],
        ],
        widths=[6, 13, 33, 26, 22],
        caption="Tabela 3 -- Os tres planos. A coluna 'orcamento de atencao' e a regra que "
                "gera o resto do plano.",
    ),
    H2("3.2 A regra do orcamento"),
    P("O orcamento se materializa em tres limites mediveis, aplicaveis a qualquer elemento "
      "da tela:"),
    NUM([
        "**Brilho relativo.** O contraste local entre um elemento do 1o/2o plano e o fundo "
        "efetivo sob ele nunca pode ser menor que o contraste do elemento vizinho mais "
        "fraco. Em outras palavras: a hierarquia e preservada mesmo quando o fundo muda de "
        "claro para escuro.",
        "**Saturacao.** Elementos de 3o plano nunca podem ter saturacao perceptual maior que "
        "a de um elemento de 2o plano na mesma regiao. A aura RGB e sempre a coisa mais "
        "dessaturada da tela.",
        "**Movimento.** Apenas elementos de 1o plano (e o card de musica em 2o, por decisao "
        "explicita) podem animar. Movimento e o sinal mais forte de atencao em uma TV "
        "distante; logo, ele e o recurso mais escasso.",
    ]),
    H2("3.3 A regra de promocao e rebaixamento"),
    P("Elementos nao ficam presos a um plano. Eles **promovem** quando recebem foco e "
      "**rebaixam** quando perdem. A promocao e o que impede que a hierarquia fique rigida e "
      "morta. O principio e o mesmo de uma mesa de mixagem: quem tem o foco ganha presenca; "
      "quem nao tem, cede."),
    TBL(
        ["Evento", "Acao no 1o plano", "Acao no 2o plano", "Acao no 3o plano"],
        [
            ["Foco move para o rail",
             "Item do rail: anel branco + preenchimento de foco + rotulo em tinta maxima.",
             "Dock, card e clock rebaixam um nivel de peso (alfa -20%).",
             "Atmosfera nao muda de opacidade -- apenas a fase do gradiente avanca."],
            ["Card de musica entra em foco",
             "Card ganha anel, titulo em tinta maxima, ecualizador cresce.",
             "Clock e dock rebaixam.",
             "Aura de musica sobe de estagio 1 (suave) -- nunca estagio 2."],
            ["Barra abre uma folha",
             "Item em foco da barra.",
             "Toda a Home rebaixa: marca, clock, dock e card ficam em peso de fundo.",
             "Aura pode ir a estagio 2, mas com teto de alpha reduzido (ver 3.5)."],
            ["Overlay abre",
             "Item em foco do overlay.",
             "A Home inteira desaparece (a overlay cobre a tela).",
             "Aura para (nao ha ganho em animar o que nao se ve)."],
            ["Nada foco (repouso)",
             "O ultimo item focado permanece no 1o plano, com anel atenuado.",
             "Relogio e Wi-Fi sobem um nivel: sao as unicas informacoes uteis em repouso.",
             "Respiracao lenta e unica animacao permitida."],
        ],
        widths=[17, 29, 28, 26],
        caption="Tabela 4 -- Transicoes de plano. A regra central: o 2o e o 3o plano nunca "
                "animam por conta propria.",
    ),
    H2("3.4 Mapa da composicao atual pelos tres planos"),
    CODE(
        "ordem de addView na raiz (FrameLayout em HomeActivity.java:180-215)\n"
        "\n"
        "  indice 0  HomeSurface (match_parent)   <- wallpaper + veus + textos + vidro\n"
        "  indice 1  AuroraFxView (match_parent)   <- ATMOSFERA (3o plano)\n"
        "  indice 2  DynamicBarView (wrap, top)    <- barra + folha\n"
        "  indice 3  IdleView (match_parent, GONE) <- tela de repouso\n"
        "\n"
        "  em FrameLayout, o indice MAIOR desenha POR CIMA.\n"
        "  logo o AuroraFxView e desenhado ACIMA de todo o conteudo do\n"
        "  HomeSurface (marca, clock, card, dock) e ABAIXO da barra.\n"
        "\n"
        "  => o RGB esta no MESMO plano visual do texto. Esse e o bug D-01.\n"
        "  => correcao de Fase 4: trocar a posicao do fx na raiz (addView\n"
        "     ANTES do HomeSurface) OU, se o z-order nao puder mudar,\n"
        "    -clipar a regiao do FX para as bordas (fora das faixas de texto).",
        "Trecho 1 -- Ordem de composicao. Verificar `HomeActivity.java:180-215` antes de "
        "implementar: a posicao do `fx` no `FrameLayout` e o que decide se a atmosfera "
        "atenuada continua sendo lida como atmosfera ou vira filtro.",
    ),
    H2("3.5 O teto de opacidade da atmosfera"),
    P("O `AuroraFxView` desenha por cima ou por baixo conforme a ordem de `addView`. "
      "Independentemente da posicao, o **orcamento** de 3o plano e obtido por alpha, e o "
      "teto e definido aqui como contrato numerico:"),
    TBL(
        ["Regiao", "Estagio", "Alpha maximo proposals", "Justificativa"],
        [
            ["Topo (0-6% da altura)", "2 -- barra ativa", "6 / 255",
             "Faixa onde vive a marca *PHILCO* e o topo da folha da barra. O pulso nao pode "
             "invadir a leitura da marca."],
            ["Topo (0-32% da altura)", "0 -- repouso", "5 / 255",
             "Gradiente de ambiente. Ate 5/255 o olho percebe presenca sem ler como filtro."],
            ["Rodape (58-100%)", "1 -- musica", "6 / 255",
             "Aura do ecualizador. O dock comeca em y=518; a aura entra atras dele."],
            ["Rodape (94-100%)", "2 -- barra ativa", "8 / 255",
             "Pulso de borda. Acima disso o gradiente engrossa visivelmente."],
            ["Barras do rodape (14)", "1 ou 2", "8 / 255",
             "Alpha de barra. Os intervalos entre barras devem permanecer legiveis como "
             "barras, nao como uma faixa continua."],
            ["Flash de troca de papel", "transiente (260 ms)", "20 / 255",
             "Veu escuro (0xFF060810). Precisa ser percebido como troca, nao como "
             "flash branco."],
        ],
        widths=[23, 17, 16, 44],
        caption="Tabela 5 -- Teto de alpha da atmosfera. Os valores atuais sao 9-26 (ver "
                "`AuroraFxView.java:150`, `:164`, `:176`, `:186`, `:196`); a proposta reduz "
                "o maximo de 26 para 8 -- uma reducao de ~3x na presenca da camada.",
    ),
    NOTE("**Por que 3x e nao 100%.** O dono descreveu o RGB como *horroroso* quando o alpha "
         "maximo era 26 (com `level` 50, `k = 0.5`, alpha efetivo maximo ~18 na borda). "
         "Uma reducao de 3x comecaria em 8, ainda abaixo do que existe hoje. O valor final "
         "deve ser calibrado por captura na TV, nao no papel -- mas o teto de 8 e um ponto "
         "de partida defensavel porque o gradiente do topo ja e limitado a 32% da altura "
         "e a opacidade e resolvida por `withAlpha` + `setAlpha`."),
    PB(),
]
# --------------------------------------------------------------- 4. FUNCOES 2o/3o PLANO
CONTENT += [
    H1("4. Funcoes legais de destaque de 2o e 3o plano"),
    P("Este capitulo responde ao pedido explicito do dono: *\"funcoes legais de destaque de "
      "segundo ou terceiro plano\"*. O termo **legal** tem um significado preciso aqui: uma "
      "funcao legal de 2o ou 3o plano e aquela que existe, ocupa espaco, tem valor real para "
      "o usuario -- mas **nao pode competir com a acao que o usuario esta executando**."),
    H2("4.1 O criterio de legalidade"),
    P("Toda funcao candidata a 2o ou 3o plano precisa passar em quatro testes. Se falhar em "
      "qualquer um, ela volta para o 1o plano (ou sai da tela)."),
    TBL(
        ["#", "Teste", "Como se verifica", "Se falhar"],
        [
            ["T1", "**Utilidade**: a informacao e usada pelo usuario sem pedir atencao?",
             "Resposta honesta: se o usuario precisaria parar e ler, e 1o plano.",
             "Promover a 1o plano ou remover."],
            ["T2", "**Silencio**: a funcao pode existir sem animacao e sem brilho?",
             "Desligar a animacao e ver se ela continua informativa.",
             "Reduzir a animacao a zero; se ainda gritar, rebaixar mais."],
            ["T3", "**Distancia**: o contraste do elemento e menor que o do vizinho em foco?",
             "Medir razao de contraste contra o fundo efetivo sob o elemento.",
             "Reduzir alfa ou usar tinta de 2o nivel."],
            ["T4", "**Reversibilidade**: a ausencia da funcao nao quebra a Home?",
             "Ocupar a area com a funcao desligada: a tela continua coerente?",
             "Manter a area reservada (a grade nao deve danificar)."],
        ],
        widths=[5, 33, 34, 28],
        caption="Tabela 6 -- Os quatro testes de legalidade. Toda funcao listada nas tabelas "
                "7 e 8 foi classificada por estes testes.",
    ),
    H2("4.2 Catalogo das funcoes de 2o plano (contexto)"),
    P("Funcoes de 2o plano sao as que ajudam o usuario a **entender o estado atual** sem "
      "interromper o que ele esta fazendo. Elas sobem de peso quando nao ha nada em foco "
      "(repouso) e descem quando o foco se move."),
    TBL(
        ["Funcao", "Onde vive hoje", "Plano atual", "Proposta", "O que muda"],
        [
            ["Relogio grande + data",
             "`HomeSurface.drawClock` (centro, y 110-360)",
             "1o (mesmo peso do resto)",
             "**2o**, com peso maximo em repouso",
             "Reduz 12% de altura e 8% de peso quando ha foco no rail/dock; volta ao peso "
             "cheio quando nada tem foco."],
            ["Status Wi-Fi (SSID + sinal)",
             "`HomeSurface.drawWifi` (direita, x 1156, y 172)",
             "1o",
             "**2o**",
             "Passa a usar `TEXT_FAINT` quando nao ha foco; vira `TEXT_MUTED` em repouso. "
             "O icone de sinal permanece o unico elemento com forma."],
            ["Estado do player (tocando/pausado)",
             "Card de musica (`MUSIC_Y = 406`)",
             "1o quando o card existe",
             "**2o**, com o ecualizador como 1o plano local",
             "O titulo e o artista caem para tinta de 2o nivel; as 5 barras do ecualizador "
             "e o anel de foco ficam no 1o plano. O card nunca fica mais pesado que o "
             "elemento focalizado."],
            ["Titulo e artista da faixa",
             "Dentro do card de musica",
             "1o",
             "**2o** (rotulos), **1o** (o ecualizador)",
             "Rotulo em `TEXT_MUTED`; apenas o que esta em foco sobe para `TEXT`."],
            ["Modo ativo da barra (ex.: 'Volume 40%')",
             "`DynamicBarView` (linha principal)",
             "1o",
             "**1o localmente**, **2o globalmente**",
             "A barra inteira sobe a 1o plano quando esta em foco; ao perder o foco, sua "
             "informacao migra para um pill de 2o plano no topo da Home."],
            ["Clima (temperatura + descricao)",
             "Folha `MODE_CLOCK` da barra",
             "1o",
             "**2o**",
             "Vira uma linha de apoio na base do relogio em repouso; permanece na folha "
             "quando a barra esta aberta."],
            ["Nome da fonte de entrada ativa",
             "Folha `MODE_INPUT`",
             "1o",
             "**2o**",
             "Passa a ser um subtitulo do tile em foco, em 2o nivel."],
            ["Estado de gaming / desempenho",
             "Folhas `MODE_GAMING` e `MODE_PERF`",
             "1o",
             "**2o**",
             "Um pip discreto (2o plano) ao lado da marca quando o modo esta ligado; a "
             "folha continua mostrando o detalhe sob demanda."],
            ["Central Remota (ligada/desligada)",
             "Overlay QUICK, linha 5",
             "1o",
             "**2o** como estado, **1o** como acao",
             "Um pip de 2o plano no canto indica que a Central esta no ar. A acao "
             "permanece no painel rapido."],
            ["Numero de apps fixados / total",
             "Item *\"Ver todos\"* do dock",
             "1o",
             "**2o**",
             "Contagem em 2o nivel dentro do proprio item; o item em si continua sendo "
             "acionavel."],
            ["Progresso do download / buffer",
             "Hoje inexistente na Home",
             "--",
             "**2o** (novo)",
             "Linha fina de 1px sob o card de musica, em `ACCENT` a 40%. Aparece apenas "
             "quando ha progresso real."],
        ],
        widths=[16, 20, 14, 18, 32],
        caption="Tabela 7 -- Funcoes de 2o plano. 'Plano atual' reflete o estado do codigo "
                "em 2026-12-08.",
    ),
    H2("4.3 Catalogo das funcoes de 3o plano (atmosfera)"),
    P("Funcoes de 3o plano criam a sensacao de ambiente. Elas nao informam nada por si so. "
      "Seu unico requisito e **nao atrapalhar**. Se uma delas comeca a ser notada como "
      "\"algo\", ela falhou."),
    TBL(
        ["Funcao", "Onde vive hoje", "Plano atual", "Proposta", "Regra de nao-competicao"],
        [
            ["Aura RGB (gradiente + barras)",
             "`AuroraFxView.onDraw`",
             "1o (desenhado ACIMA do texto)",
             "**3o**, com teto de alpha por regiao (Tabela 5)",
             "Alpha maximo 8/255. Nunca acima de 30% do contraste do texto vizinho. Para "
             "totalmente quando um overlay abre."],
            ["Papel de parede",
             "`HomeSurface.drawBackdrop`",
             "1o (fundo cru)",
             "**3o**, sempre",
             "Nunca entra no 1o plano. A nitidez e definida pelos veus, nao pela imagem."],
            ["Brilho ambiente do topo",
             "`AuroraFxView` estagio 0",
             "1o",
             "**3o**",
             "Alpha maximo 5/255. Aparece como presenca, nao como luz."],
            ["Veu do topo (marca)",
             "`HomeSurface.drawVeil(c, 0)`",
             "2o (mistura com o texto)",
             "**2o**, com piso de contraste unico",
             "Cobre a pior luminancia da faixa (ja medido). Nunca desaparece por completo "
             "em papel claro."],
            ["Veu do centro (relogio)",
             "`drawVeil(c, 1)`",
             "2o",
             "**2o**",
             "Idem."],
            ["Veu do card de musica",
             "`drawVeil(c, 2)`",
             "2o",
             "**2o**",
             "Existe apenas quando o card existe (`if (musicHas)`)."],
            ["Veu do dock",
             "`drawVeil(c, 3)`",
             "2o",
             "**2o**",
             "Idem."],
            ["Bandeja de vidro do rail",
             "`HomeSurface.drawRail` (linha 486-492)",
             "1o",
             "**3o** com o rail por cima",
             "O vidro deixa de ser opaco (`GLASS_PAPER` 90% -> 24%) e passa a ser um realce "
             "de borda, nunca uma superficie que compete."],
            ["Respiro do ambiente",
             "`AuroraFxView` (`breathe` em `:175`)",
             "1o (animacao a 30 fps)",
             "**3o**, ritmo lento",
             "Periodo minimo de 4 s. Ausencia total de animacao quando `reduceMotion` esta "
             "ligado."],
            ["Pulso de borda (barra ativa)",
             "`AuroraFxView` estagio 2",
             "1o",
             "**3o**, so quando a barra tem folha aberta",
             "Nao pulsar quando a barra esta apenas fechada."],
            ["Flash de troca de papel",
             "`AuroraFxView.flash()`",
             "1o",
             "**3o**",
             "Veu escuro (nao branco), 260 ms, alpha maximo 20/255."],
            ["Grade de fundo / textura",
             "Nao existe hoje",
             "--",
             "**3o** (candidata)",
             "Somente se a Fase 3 mostrar que a tela precisa de mais profundidade sem "
             "contraste. Nunca acima de 4% de diferenca de luminancia."],
        ],
        widths=[16, 20, 14, 18, 32],
        caption="Tabela 8 -- Funcoes de 3o plano. A coluna final e a regra que impede a "
                "atmosfera de virar filtro.",
    ),
    H2("4.4 O que e explicitamente proibido em 2o e 3o plano"),
    B([
        "**Numeros grandes com movimento.** Um contador de frames ou de FPS no rodape e 2o "
        "plano apenas se for estatico; se piscar, e 1o plano e concorre.",
        "**Sobreposicao de veus.** Duas regioes de 2o plano nunca podem ter veus que se "
        "encostem, porque a fronteira entre duas tintas (clara/escura) e o defeito visual "
        "mais perceptivel da tela atual.",
        "**Vidro opaco sobre texto.** `GLASS_PAPER` a 90% e 96% de opacidade e um plano de "
        "fundo, nao um plano de atmosfera.",
        "**Cor de acento em 3o plano.** O accent pertence ao 1o plano. A atmosfera usa "
        "sempre a mesma cor desaturada da familia escolhida, nunca um acento saturado.",
        "**Animacao sem causa.** Nada pulsa por pulso. Cada animacao responde a um evento "
        "real: foco, mudanca de faixa, musica tocando, troca de papel.",
    ]),
    H2("4.5 Promocao e rebaixamento -- regras operacionais"),
    CODE(
        "regra de promocao (2o -> 1o)\n"
        "  se elemento.recebeFoco:\n"
        "      elemento.plano = 1\n"
        "      elemento.tinta = Theme.TEXT          (100%)\n"
        "      elemento.peso = escalaCheia\n"
        "      elemento.anima = true\n"
        "  senao:\n"
        "      elemento.plano = 2\n"
        "      elemento.tinta = Theme.TEXT_MUTED    (80%)\n"
        "      elemento.peso = escalaReduzida\n"
        "      elemento.anima = false\n"
        "\n"
        "regra de rebaixamento global (1o -> 2o)\n"
        "  se HomeActivity.temOverlayAberto:\n"
        "      HomeSurface.rebaixarTudo(para 2)\n"
        "      AuroraFxView.setActive(false)\n"
        "      AuroraFxView.setLevel(0)            <- atmosfera some\n"
        "\n"
        "regra de rebaixamento por foco da barra\n"
        "  se bar.isExpanded():\n"
        "      HomeSurface.rebaixarTudo(para 2)\n"
        "      AuroraFxView.setActive(true)         <- mas com teto de alpha reduzido\n"
        "\n"
        "regra de repouso\n"
        "  se nenhum elemento tem foco (tempo > 4 s sem tecla):\n"
        "      relogio.plano = 2 com peso maximo\n"
        "      wifi.plano = 2 com peso maximo\n"
        "      demais.plano = 2 peso normal\n"
        "      atmosfera: respiracao lenta apenas",
        "Trecho 2 -- Pseudocodigo das regras de plano. A implementacao real deve usar campos "
        "ja existentes (`focusVisible`, `focusRow`, `focusCol`) em vez de criar um "
        "sistema novo de estado; o `HomeSurface` ja e notificado de foco por "
        "`onFocusChanged` (`HomeSurface.java:413-417`).",
    ),
    PB(),
]

# --------------------------------------------------------------- 5. VEUS E CONTRASTE
CONTENT += [
    H1("5. Sistema de veus, contraste e materiais"),
    P("O mecanismo de veus adaptativos por faixa ja existe e foi medido. O plano **nao "
      "reescreve** esse mecanismo: ele endurece a regra, corrige a granularidade e "
      "introduz materiais coerentes entre rail, dock e card."),
    H2("5.1 O que existe e funciona"),
    B([
        "Sondagem de luminancia em uma grade de 256x144 por wallpaper (`HomeSurface.java:147`, "
        "`:160-162`).",
        "Escolha automatica de tinta clara ou escura por faixa, com alvos de fundo efetivo "
        "documentados (`:396-409`).",
        "Veus com gradiente cujo fade fica **fora** das caixas de texto, para nao criar "
        "pixels de contraste parcial (`:149-159`).",
        "Variantes escuras dos acentos para uso sobre papel claro (`Theme.ACCENT_DARK`, "
        "`Theme.ICE_DARK`, `Theme.java:58-59`).",
        "Recalculo dos shaders apenas na troca de wallpaper (nao a cada quadro).",
    ]),
    H2("5.2 O que precisa mudar"),
    H3("5.2.1 Uma regra unica de contraste para a tela, nao para a faixa"),
    P("Hoje cada faixa decide sozinha (`bandPaper[0..3]`). A regra proposta e: **a escolha de "
      "tinta de uma faixa e limitada pela escolha das faixas vizinhas**. Se a faixa "
      "superior e clara e a inferior e escura e o intervalo entre elas e menor que 24 px, "
      "as duas passam a compartilhar a mesma tinta. Isso elimina as fronteiras de tinta "
      "visiveis, que e o defeito D-03."),
    CODE(
        "regra de unificacao de tinta (proposta)\n"
        "\n"
        "  para cada faixa b em [0..3]:\n"
        "      se existe faixa c vizinha com |BAND_Y1[b] - BAND_Y0[c]| < 24:\n"
        "          tinta[b] = tintaComum(b, c)\n"
        "\n"
        "  tintaComum(b, c) = a tinta com maior contraste-medio\n"
        "                     contra o fundo efetivo das duas faixas\n"
        "\n"
        "  implementacao sugerida em HomeSurface.probeWallpaper():\n"
        "      ja calcula bandMin/bandMax por banda; basta um segundo\n"
        "      passe que compara bandas adjacentes.\n"
        "\n"
        "  ganho: menos variacao de tinta na tela; menos 'defeito' percebido.\n"
        "  custo: uma passagem extra na troca de wallpaper (nao por quadro).",
        "Trecho 3 -- A unificacao de tinta e uma mudanca de uma unica passagem (nao por "
        "quadro) sobre dados ja calculados.",
    ),
    H3("5.2.2 O vidro deixa de ser uma superficie"),
    P("`Theme.GLASS_DARK = 0x99141A24` (60%) e `Theme.GLASS_PAPER = 0xE6F7F8FC` (90%) sao "
      "opacos demais para uma camada de fundo. A proposta e separar o **preenchimento** do "
      "**realce**:"),
    TBL(
        ["Token", "Valor atual", "Valor proposto", "Papel"],
        [
            ["`GLASS`", "`0x17FFFFFF` (9%)", "mantido", "Preenchimento generico de vidro."],
            ["`GLASS_DARK`", "`0x99141A24` (60%)", "`0x4D141A24` (30%)",
             "Preenchimento da bandeja do rail no modo cinema."],
            ["`GLASS_PAPER`", "`0xE6F7F8FC` (90%)", "`0x3DF7F8FC` (24%)",
             "Preenchimento da bandeja do rail no modo papel."],
            ["`GLASS_LINE`", "`0x24FFFFFF` (14%)", "`0x33FFFFFF` (20%)",
             "Fio de borda -- e o que comunica a presenca do vidro."],
            ["`GLASS_HI`", "`0x33FFFFFF` (20%)", "`0x4DFFFFFF` (30%)",
             "Realce superior (1 linha)."],
        ],
        widths=[17, 22, 22, 39],
        caption="Tabela 9 -- Tokens de vidro. A reducao de opacidade e o que faz o rail "
                "deixar de competir com o dock.",
    ),
    H3("5.2.3 O fundo efetivo sob cada elemento"),
    P("O contraste nao deve ser medido contra a cor do token de texto, mas contra a "
      "**cor media effective do fundo** sob aquele texto: papel + veu + vidro + eventual "
      "aurora. O sistema atual mede papel + veu (as bandas), mas ignora o vidro do rail e "
      "a aura. Proposta: incluir o vidro da bandeja e a faixa de cor da aura na medicao "
      "das bandas 0 e 1."),
    H2("5.3 Piso de legibilidade"),
    TBL(
        ["Elemento", "Contraste minimo", "Fonte", "Nota"],
        [
            ["Texto do item em foco (1o plano)", "7:1", "AAA",
             "O foco e o que o usuario precisa ler primeiro."],
            ["Texto corrente (2o plano)", "4,5:1", "AA",
             "Ja e o piso calibrado em UI-002 (`Theme.java:26`)."],
            ["Rotulo terciario / hint", "4,5:1", "AA",
             "UI-002 mediu que 55% e 66% nao alcancam 4,5:1; o piso de 70% (`TEXT_FAINT`) "
             "e conservador."],
            ["Icone com significado (Wi-Fi, sinal)", "3:1", "AA (non-text)",
             "Icone sem texto precisa de 3:1 contra o fundo."],
            ["Anel de foco", "3:1 contra o vizinho", "AA (non-text)",
             "O anel precisa se destacar do item focado e do item vizinho."],
            ["Atmosfera (3o plano)", "sem piso; teto de 8/255", "regra do plano",
             "A atmosfera nao tem contraste minimo porque nao e informacao; tem teto de "
             "alpha."],
        ],
        widths=[27, 19, 15, 39],
        caption="Tabela 10 -- Pisos de contraste da Home. Os tres primeiros sao os unicos "
                "que podem falhar visualmente; o ultimo e um teto.",
    ),
    PB(),
]

# --------------------------------------------------------------- 6. PALETA
CONTENT += [
    H1("6. Paleta e tokens"),
    H2("6.1 Tokens atuais (referencia)"),
    P("`Theme.java:16-63` define a paleta. Os tokens sao um dos pontos mais fortes do "
      "codigo atual: nomeados, centralizados, sem literais de cor espalhados pelo desenho. "
      "O plano **preserva essa disciplina** e apenas acrescenta os tokens que faltam para "
      "expressar os tres planos."),
    TBL(
        ["Token", "Valor", "Uso atual"],
        [
            ["`BG`", "`0xFF06070B`", "Fundo base."],
            ["`SURFACE`", "`0x1FFFFFFF` (12%)", "Card em repouso."],
            ["`SURFACE_FOCUS`", "`0x33FFFFFF` (20%)", "Preenchimento do item em foco."],
            ["`SCRIM_TOP` / `SCRIM_BOTTOM`", "`0x99060810` / `0xE606080F`",
             "Scrims do topo e da base."],
            ["`TEXT`", "`0xFFF7F8FC`", "Texto primario no modo cinema."],
            ["`TEXT_MUTED_STRONG`", "`0xE6F5F7FB` (90%)", "Subtitulo da marca."],
            ["`TEXT_MUTED`", "`0xCCF5F7FB` (80%)", "Texto secundario."],
            ["`TEXT_FAINT`", "`0xB3F5F7FB` (70%)", "Texto terciario."],
            ["`TEXT_ON_LIGHT`", "`0xFF0B0D12`", "Texto primario no modo papel."],
            ["`INK_MUTED`", "`0xD90B0D12` (85%)", "Secundario escuro (papel)."],
            ["`RING`", "`0xFFFFFFFF`", "Anel de foco."],
            ["`ACCENT`", "`0xFFFFD25E`", "Acento principal."],
            ["`AMBER` / `ICE` / `MINT` / `ROSE`", "`0xFFE8C97A` / `0xFF7FD8E8` / "
             "`0xFF70DCB2` / `0xFFF27A9D`", "Acentos do layout Ambiente."],
            ["`GLASS*`", "9% a 90%", "Vidro (rail, dock)."],
            ["`VEIL_DARK` / `VEIL_LIGHT`", "`0xFF060810` / `0xFFF7F8FC`",
             "Cores dos veus (o alfa vem do gradiente)."],
            ["`ACCENT_DARK` / `ICE_DARK`", "`0xFF6E4000` / `0xFF0F6E7E`",
             "Acentos legiveis sobre papel claro."],
        ],
        widths=[25, 27, 48],
        caption="Tabela 11 -- Tokens atuais de `Theme.java`.",
    ),
    H2("6.2 Tokens novos propostos"),
    TBL(
        ["Token", "Valor", "Plano", "Uso"],
        [
            ["`TEXT_TITLE`", "`0xFFF7F8FC`", "1o",
             "Titulo de escala grande (relogio). Mesmo valor de `TEXT`, mas semantico "
             "separado para permitir rebaixamento."],
            ["`TEXT_DISPLAY`", "`0xFFF7F8FC`", "2o",
             "Relogio em repouso (peso alto, mas nao 1o plano)."],
            ["`TEXT_CONTEXT`", "`0xCCF5F7FB`", "2o",
             "Padrao do 2o plano. Igual a `TEXT_MUTED`; criado para nomear a intencao."],
            ["`TEXT_TERTIARY`", "`0xB3F5F7FB`", "2o",
             "Padrao do 2o plano em peso terciario."],
            ["`INK_CONTEXT`", "`0xD90B0D12`", "2o",
             "Variante escura do 2o plano para papel claro."],
            ["`ACCENT_SOFT`", "`0xCCE8C97A` (80%)", "2o",
             "Acento em 2o plano. O accent puro fica reservado ao 1o plano."],
            ["`AMBIENT_MAX_ALPHA`", "8", "3o",
             "Teto de alpha da atmosfera, por regiao (Tabela 5). Em vez de literais "
             "espalhados em `AuroraFxView.onDraw`."],
            ["`SURFACE_RAISED`", "`0x26FFFFFF` (15%)", "1o",
             "Preenchimento do item em foco -- um passo acima de `SURFACE`."],
            ["`FOCUS_RING`", "`0xFFFFFFFF`", "1o",
             "Anel. Mantido; separado de `RING` para permitir um segundo anel (foco dentro "
             "de overlay)."],
            ["`FOCUS_RING_SUBTLE`", "`0x99FFFFFF` (60%)", "2o",
             "Anel atenuado do item que perdeu o foco (identifica 'onde eu estava')."],
        ],
        widths=[24, 22, 10, 44],
        caption="Tabela 12 -- Tokens novos. Todos sao literais nomeados; nenhum valor novo "
                "e espalhado pelo codigo de desenho.",
    ),
    H2("6.3 A familia do acento e o RGB"),
    P("O `AuroraFxView` usa uma cor por vez (`setColor`, `AuroraFxView.java:79-84`) e tem "
      "12 presets no overlay Ambiente (`PRESETS`, `:33-36`). A paleta da atmosfera e "
      "separada da paleta da interface -- e deve permanecer assim."),
    B([
        "A **interface** usa `ACCENT` (`0xFFFFD25E`) para o item em foco. e o unico acento "
        "saturado da tela.",
        "A **atmosfera** usa a familia escolhida (`AMBER`, `ICE`, `MINT`, `ROSE` ou um "
        "preset) com alpha baixo. Presets muito saturados (o vermelho `0xFFFF3B30`, por "
        "exemplo) devem ser **dessaturados automaticamente** antes do uso, porque a "
        "atmosfera nao pode ter saturacao perceptual maior que a de um elemento de 2o "
        "plano.",
        "A correcao ja aplicada (fallback `Theme.ACCENT` -> `Theme.AMBER`, "
        "`AuroraFxView.java:81`) segue exatamente essa regra: o champagne e o acento de "
        "menor saturacao da familia.",
    ]),
    NOTE("**Proposta concreta para a dessaturacao.** Ao receber uma cor de preset, "
         "converter para HSV e limitar `S` a 0,45 e `V` a 0,95 antes de montar o gradiente. "
         "O custo e uma conversao por troca de preset (nao por quadro) e o resultado e que "
         "nenhum preset do overlay Ambiente possa transformar a Home em uma caixa de neon."),
    PB(),
]

# --------------------------------------------------------------- 7. TIPOGRAFIA
CONTENT += [
    H1("7. Tipografia"),
    P("A tipografia e o canal mais barato de hierarquia: nao custa memoria, nao custa "
      "quadro e nao depende de GPU. E, ainda assim, a parte mais subaproveitada da Home "
      "atual."),
    H2("7.1 A escala atual"),
    P("`Theme.java:70-73` define quatro pesos: `LIGHT` (relogio), `REG` (texto), `MED` "
      "(media) e `BOLD` (destaque). Os assets Google Sans Flex e Material Symbols sao "
      "carregados uma vez em `Theme.init` (`:84-98`), com fallback seguro para as "
      "familias do sistema. **Esse mecanismo esta correto e deve ser preservado** -- "
      "nenhum `Typeface` pode ser criado no `onDraw`."),
    H2("7.2 A escala proposta"),
    TBL(
        ["Nivel", "Papel", "Tamanho (1280x720)", "Peso", "Alfa"],
        [
            ["Display", "Relogio", "76 px", "`LIGHT`", "100% / 90% no papel"],
            ["Titulo", "Nome do modo na barra, titulo do card", "22 px", "`BOLD`", "100%"],
            ["Subtitulo", "Data, artista, SSID", "17 px", "`REG`", "80%"],
            ["Rotulo", "Nome dos tiles, itens do rail", "14 px", "`MED`", "80% / 70% sem foco"],
            ["Hint", "Linha de apoio das folhas", "13 px", "`REG`", "70%"],
            ["Micro", "Contadores, badges", "11 px", "`MED`", "70%"],
        ],
        widths=[14, 34, 18, 13, 21],
        caption="Tabela 13 -- Escala tipografica proposta. API 19 nao tem `letterSpacing`; "
                "o ajuste de espaco entre letras e feito por positionamento manual no "
                "Canvas, se necessario.",
    ),
    H2("7.3 Regras"),
    NUM([
        "**Um unico elemento por tela no nivel Display.** O relogio e o unico. Nada mais "
        "usa 76 px.",
        "**Tamanho minimo de 11 px em 1280x720.** Corresponde a ~4,6 mm de altura de "
        "caractere em uma TV de 42 polegadas vista a 3 metros. Abaixo disso o texto e "
        "ilegivel para o usuario-alvo.",
        "**O rotulo do tile em foco sobe para `TEXT`; o rotulo sem foco desce para "
        "`TEXT_FAINT`.** Essa e a mudanca tipografica de maior impacto e de menor custo: "
        "duas linhas de codigo em `drawDock`.",
        "**Nenhum texto animado.** O unico elemento que pode mudar de peso e o rotulo do "
        "item em foco (transicao de tinta em 150 ms).",
        "**Sem sombra de texto.** Sobre fotografia, sombra compete com o veu. O veu e o "
        "mecanismo de legibilidade; a sombra seria redundancia que suja a imagem.",
    ]),
    NOTE("**Por que o rotulo do tile e tao importante.** O dock tem 7 tiles. Com todos os "
         "rotulos em 80% de alfa, eles formam uma parede de texto na base da tela -- "
         "exatamente a regiao onde o wallpaper esta mais limpo e onde o olho nao precisa "
         "descansar. Esvaziar o dock e um ganho de legibilidade de tela inteira."),
    PB(),
]
# --------------------------------------------------------------- 8. LAYOUT
CONTENT += [
    H1("8. Layout e grade"),
    P("A Home e desenhada em coordenadas fixas de 1280x720, com um fator de escala "
      "aplicado em `onSizeChanged` (`HomeSurface.java:432-436`). Isso e a decisao correta "
      "para o aparelho: nao ha responsividade real a projetar, ha apenas uma escala "
      "uniforme."),
    H2("8.1 Constantes atuais"),
    TBL(
        ["Constante", "Valor", "Uso"],
        [
            ["`RAIL_Y` / `RAIL_W` / `RAIL_H` / `RAIL_GAP`", "150 / 60 / 52 / 6",
             "Rail de icones a esquerda (`HomeSurface.java:56`)."],
            ["`WIFI_RIGHT` / `WIFI_TOP`", "1156 / 172", "Status Wi-Fi a direita (`:58`)."],
            ["`MUSIC_Y` / `MUSIC_W` / `MUSIC_H`", "406 / 520 / 96",
             "Card de musica (`:59`)."],
            ["`DOCK_X` / `DOCK_Y` / `DOCK_W` / `DOCK_H`", "104 / 518 / 1072 / 150",
             "Faixa do dock (`:60`)."],
            ["`DOCK_TILE_Y` / `DOCK_TILE_W` / `DOCK_TILE_H` / `DOCK_GAP` / `DOCK_PAD`",
             "556 / 112 / 104 / 6 / 24", "Tiles do dock (`:61`)."],
            ["`PAD_X` / `CONTENT_W`", "44 / 1192", "Margem lateral da grade "
             "(`Theme.java:62-63`)."],
            ["`BAND_Y0` / `BAND_Y1`", "{6, 110, 396, 486} / {66, 360, 512, 690}",
             "Faixas de veu (`HomeSurface.java:152-153`)."],
        ],
        widths=[32, 24, 44],
        caption="Tabela 14 -- Constantes de layout verificadas.",
    ),
    H2("8.2 A regra das areas seguras de TV"),
    P(" TVs com bordas overscanned cortam as extremidades. A Philips PH42F10DSGWAVA nao "
      "apresenta overscan severo, mas a area util segura para conteudo critico deve ser "
      "mantida em **5% (64 px) nas bordas**. Aplicando a regra as constantes atuais:"),
    TBL(
        ["Elemento", "Extremo", "Valor", "Dentro da area segura?"],
        [
            ["Marca *PHILCO*", "esquerda", "`PAD_X = 44`", "**Nao** -- 44 px < 64 px."],
            ["Marca *PHILCO*", "topo", "y = 40", "**Nao** -- 40 px < 64 px."],
            ["Status Wi-Fi", "direita", "`1280 - 1156 = 124`", "Sim."],
            ["Status Wi-Fi", "topo", "y = 172", "Sim."],
            ["Dock", "direita", "`104 + 1072 = 1176`", "Sim (104 px de folga)."],
            ["Dock", "base", "`518 + 150 = 668`", "Sim (52 px de folga vertical)."],
            ["Tiles do dock", "direita", "`1176`", "Sim."],
        ],
        widths=[26, 18, 26, 30],
        caption="Tabela 15 -- Auditoria de area segura. A marca esta 20 px fora do limite "
                "horizontal e 24 px fora do vertical.",
    ),
    NOTE("**Proposta.** Mover a marca para `x = 64, y = 64` e reservar a faixa de 6-66 px "
         "(que hoje e a banda de veu 0) como area de respiro. O custo e 20 px de altura "
         "ganhos pela marca -- que cabe justo, porque a marca esta em `y = 40` com altura de "
         "17 px, terminando em y = 57."),
    H2("8.3 Redistribuicao proposta do peso visual"),
    P("O layout atual e razoavelmente equilibrado em **area**, mas nao em **peso visual**. A "
      "proposicao nao move caixas: muda a quantidade de tinta e de contraste em cada "
      "regiao."),
    TBL(
        ["Regiao", "Altura", "Peso visual atual", "Peso visual proposto", "Como"],
        [
            ["Marca", "0-66", "Baixo", "Baixo", "Mantem; sobe para a area segura."],
            ["Rail", "140-492", "**Alto** (vidro 60-90% + 8 icones)",
             "Medio", "Vidro 30/24% + fio de borda."],
            ["Relogio", "110-360", "**Muito alto** (76 px + data)",
             "Alto", "Mantem 76 px, mas rebaixa quando ha foco; data em 2o nivel."],
            ["Wi-Fi", "160-210", "Medio", "Baixo", "Rotulo em `TEXT_FAINT`."],
            ["Card de musica", "396-512", "**Alto** (veu proprio + 2 linhas)",
             "Medio", "Titulo em `TEXT_MUTED`; ecualizador e o elemento de 1o plano."],
            ["Dock", "518-668", "**Muito alto** (7 tiles + rotulos)",
             "Baixo-Medio", "Rotulos em `TEXT_FAINT` sem foco; vidro mais fino."],
        ],
        widths=[16, 13, 27, 19, 25],
        caption="Tabela 16 -- Redistribuicao de peso visual. Nenhuma coordenada de caixa "
                "muda; apenas tinta, alfa e vidro.",
    ),
    PB(),
]

# --------------------------------------------------------------- 9. BARRA
CONTENT += [
    H1("9. A barra dinamica"),
    P("A `DynamicBarView` e o objeto mais denso da Home e o unico que pode crescer alem "
      "do limite da tela. Como a folha foi corrigida para ate `dp(260)` de altura, a "
      "hierarquia entre a linha principal e a folha tambem precisa ser revista."),
    H2("9.1 O corte da folha -- ja corrigido"),
    P("O `onMeasure` reservava `dp(149)` via `sheetMax()`, enquanto `MODE_REMOTE` exige "
      "`dp(180)` e o grid de `MODE_INPUT` (5 celulas em coluna) exige `dp(260)`. "
      "Conteudo fora da altura medida nao e desenhado. A correcao (`DynamicBarView.java:"
      "430-431` e `:442-459`) elevou `sheetMax()` para `dp(260)` e reestimou cada altura "
      "de folha para o conteudo real."),
    TBL(
        ["Modo", "Antes", "Agora", "Conteudo real"],
        [
            ["`VOLUME`", "149", "149", "Hint em y+119 -- ok."],
            ["`WIFI`", "146", "146", "Hint em y+116 -- ok."],
            ["`MUSIC`", "113", "113", "Hint em y+83 -- ok."],
            ["`CLOCK`", "146", "146", "2 cards + clima + linha de apoio."],
            ["`MUTE`", "40", "40", "Hint em y+10 -- ok."],
            ["`GAMING`", "110", "**130**", "Hint em y+120 -- era cortado."],
            ["`INPUT`", "130", "**260**", "Grid de 5 celulas -- era cortado."],
            ["`REMOTE`", "180", "180", "Hint em y+178 -- era cortado pelo `onMeasure`."],
            ["`PERF`", "110", "**130**", "Hint em y+120 -- era cortado."],
            ["`WEATHER`", "110", "**130**", "Hint em y+120 -- era cortado."],
            ["`BRIGHTNESS`", "110", "**130**", "Hint em y+120 -- era cortado."],
            ["`EQ`", "130", "**230**", "Grid de 4 celulas -- era cortado."],
        ],
        widths=[18, 13, 13, 56],
        caption="Tabela 17 -- Alturas de folha antes e depois. Build e testes: BUILD "
                "SUCCESSFUL.",
    ),
    H2("9.2 Proposta visual da barra"),
    NUM([
        "**Linha principal como 1o plano, folha como 2o.** A linha principal (o item em "
        "foco da barra) mantem tinta maxima; o conteudo da folha usa `TEXT_MUTED`. Isso "
        "separa o *o que* do *como*, e evita que a folha pareca uma segunda linha principal.",
        "**O hint da folha sobe um nivel quando a folha esta fechada.**sheet fechada, o "
        "hint deve ser a unica informacao nova, e por isso mesmo e o mais importante. "
        "sheet aberta, ele volta a `TEXT_FAINT`.",
        "**O grid de `INPUT` e `EQ` vira 2 colunas.** Com `dp(260)` de altura, 5 celulas em "
        "coluna unica ocupam a folha inteira. Em 2 colunas, a altura cai para cerca de "
        "`dp(150)`, o que **reduz a area de tela coberta pela barra** em quase 40% e "
        "devolve a Home ao usuario. Este e o tipo de decisao que o plano defende: "
        "preferir menos area ocupada a mais altura de folha.",
        "**A folha ganha uma borda de separacao**, nao mais uma sombra -- a sombra em "
        "fotografia e indistinguivel do ruido do papel.",
        "**Os 12 gradientes de acento por modo (`DynamicBarView.java:276-281`) permanecem.** "
        "Sao pre-gerados e nao custam nada por quadro; sao um dos acertos do codigo atual.",
    ]),
    H2("9.3 O card REMOTE como 2o plano"),
    P("O modo `MODE_REMOTE` abre uma folha de `dp(180)` com o PIN da Central Remota. Essa "
      "informacao e de baixa urgencia e alta visibilidade. Proposta: quando a folha "
      "estiver fechada, o estado da Central aparece como um **pill de 2o plano** na Home "
      "(canto superior direito, abaixo do Wi-Fi), com no maximo 3 caracteres e um ponto de "
      "estado. Com a folha aberta, o PIN completo aparece -- ai e 1o plano, porque o usuario "
      "abriu a folha justamente para ve-lo."),
    PB(),
]

# --------------------------------------------------------------- 10. OVERLAYS
CONTENT += [
    H1("10. Overlays"),
    P("A Home tem 9 overlays (`Overlays.java:23-24`): `APPS`, `QUICK`, `WALL`, `POWER`, "
      "`SEARCH`, `PREFS`, `TV`, `CITY`, `AMBIENT`. Eles cobrem a tela inteira e, portanto, "
      "suspendem completamente a Home. Isso e a decisao correta: um overlay que deixa a Home "
      "visivel atras cria um quarto plano que nao existe no modelo."),
    H2("10.1 Problemas a corrigir"),
    TBL(
        ["ID", "Problema", "Onde", "Correcao proposta", "Prioridade"],
        [
            ["O-01", "Invalidacao de surface fora da thread de UI -- risco de "
             "`CalledFromWrongThreadException`.",
             "`HomeActivity.java:395` chamado de `Overlays.java:679` (thread daemon).",
             "Trocar `home.invalidate()` por `home.postInvalidate()`. Uma linha.",
             "**Alta** (crash)."],
            ["O-02", "`wallThumbs` sem `volatile`: escrita na thread daemon (`:673`), "
             "leitura na UI (`:649`).",
             "`Overlays.java:76` e `:77`.",
             "Declarar `volatile` nos dois campos.",
             "**Alta** (corrida)."],
            ["O-03", "Decodificacao das 15 miniaturas 1280x720 em memoria.",
             "`Overlays.java:664-679`.",
             "Ja e feito off-main; verificar que o bitmap final tem 64x36 e nao 1280x720.",
             "Media (PSS)."],
            ["O-04", "O painel Ambiente mostra a intensidade em texto que muda por quadro.",
             "`Overlays.java:80-82` (`ambientLevelShown` / `ambientLevelText`).",
             "Manter o cache (esta certo); apenas garantir que a re-renderizacao ocorra "
             "na mudanca de valor, nao por quadro.",
             "Baixa."],
            ["O-05", "O overlay de apps usa 6 colunas (`RESULT_COLS = 6`) sobre 1280 px.",
             "`Overlays.java:74`.",
             "Manter. 6 colunas de 200 px cabem com folga; mudar isso soaria a familiaridade.",
             "Nenhuma."],
        ],
        widths=[6, 27, 24, 27, 16],
        caption="Tabela 18 -- Auditoria dos overlays. O-01 e O-02 sao bugs reais e nao "
                "dependem do plano visual, mas estao no mesmo arquivo e devem ser "
                "corrigidos na Fase 1.",
    ),
    H2("10.2 Uniformizacao visual proposta"),
    P("Todos os overlays devem usar a mesma linguagem de material: vidro fino (nao opaco), "
      "anel branco de 2 px no item em foco, texto em `TEXT` / `TEXT_MUTED`, acento "
      "exclusivo no 1o plano. A regra e a mesma da Home, e e isso que faz o conjunto "
      "parecer um sistema em vez de um conjunto de telas."),
    TBL(
        ["Elemento", "Regra unica para todos os overlays"],
        [
            ["Fundo", "`BG` com scrim de 70% -- nunca transparente."],
            ["Item em foco", "Anel branco 2 px + `SURFACE_RAISED`."],
            ["Item sem foco", "Sem preenchimento; apenas o icone e o rotulo em "
             "`TEXT_MUTED`."],
            ["Separacao de grupos", "Uma linha de 1 px a 12% de branco -- nunca uma caixa."],
            ["Titulo do overlay", "`TEXT` + `BOLD`, 22 px, alinhado a `PAD_X`."],
            ["Barra de rolagem", "Indicador fino de 3 px em `ACCENT` a 60%."],
            ["Acao destrutiva", "`TEXT` + icone em `ROSE`; nunca fundo vermelho."],
        ],
        widths=[26, 74],
        caption="Tabela 19 -- Linguagem unificada de overlay.",
    ),
    PB(),
]

# --------------------------------------------------------------- 11. ATMOSFERA RGB
CONTENT += [
    H1("11. Atmosfera RGB -- regras e limites"),
    P("O RGB e a queixa mais explicita do dono e a parte do plano com maior risco de "
      "regressao perceptual: e facil reduzir o alpha e transformar a atmosfera em nada. "
      "Esta secao define o que nao pode acontecer, para que a reducao nao termine em "
      "ausencia de atmosfera."),
    H2("11.1 O que o RGB faz hoje"),
    CODE(
        "AuroraFxView.onDraw (AuroraFxView.java:140-200)\n"
        "\n"
        "  estagio 0 (repouso)\n"
        "    gradiente linear topo -> 32% da altura, alpha = 9 * k * breathe\n"
        "    breathe = 0.75 + 0.25 * sin(t / 3.2)\n"
        "\n"
        "  estagio 1 (musica tocando)\n"
        "    aura radial no rodape (raio h*0.75), alpha = 10 * k\n"
        "    14 barras no rodape, alpha = 18 * k\n"
        "\n"
        "  estagio 2 (barra ativa)\n"
        "    aura radial, alpha = 14 * k\n"
        "    14 barras, alpha = 26 * k\n"
        "    pulso de borda: topo e base, 6% da altura, alpha = (22 + 14*pulse) * k\n"
        "\n"
        "  transiente\n"
        "    flash de troca de papel: veu escuro 0xFF060810, alpha = 52 * f, 260 ms\n"
        "\n"
        "  k = level / 100.  level default antigo = 50  => k = 0.5",
        "Trecho 4 -- Estado atual do FX, com os alphas maximos de cada estagio.",
    ),
    H2("11.2 As cinco regras da atmosfera"),
    NUM([
        "**Regra do teto.** Nenhum pixel desenhado pela atmosfera pode ultrapassar "
        "`AMBIENT_MAX_ALPHA` (8/255) em regime permanente. O flash de papel e a unica "
        "excecao (20/255, 260 ms).",
        "**Regra da regiao.** A atmosfera nunca desenha sob uma caixa de texto ativa. As "
        "regioes seguras sao: topo 0-6% (marca), 110-360 (relogio), 396-512 (card) e "
        "518-668 (dock). A atmosfera pode desenhar nas faixas 66-110, 360-396 e 512-518 -- "
        "as tres faixas de 'respiro' entre blocos.",
        "**Regra da saturacao.** O preset de cor e dessaturado antes do uso "
        "(`S <= 0.45`, `V <= 0.95`). O champagne (`AMBER`) ja cumpre.",
        "**Regra da causa.** Nenhuma animacao sem causa. O pulso de borda so existe com a "
        "folha da barra aberta; a aura de ecualizador so existe com musica tocando; a "
        "respiracao so existe em repouso e pode ser desligada por `reduceMotion`.",
        "**Regra do silencio.** Quando um overlay abre, a atmosfera zera "
        "(`setLevel(0)`). Nao ha ganho em animar o que nao se ve, e ha ganho em parar de "
        "gastar quadro.",
    ]),
    H2("11.3 O quadro de decisao"),
    TBL(
        ["Estado do app", "Estagio", "Regioes ativas", "Alpha alvo", "Duracao"],
        [
            ["Repouso, nada em foco", "0", "Topo 0-32%", "5/255", "Respiracao de 6,4 s"],
            ["Musica tocando", "1", "Rodape 58-100%", "6/255", "Continua"],
            ["Barra fechada", "0", "Topo 0-32%", "5/255", "Respiracao"],
            ["Folha da barra aberta", "2", "Topo 0-6% e base 94-100%", "6/255 + 8/255",
             "Pulso de 4,5 s"],
            ["Overlay aberto", "--", "Nenhuma", "0", "Parado"],
            ["Troca de papel", "transiente", "Tela toda", "20/255", "260 ms"],
            ["`reduceMotion` ligado", "0", "Topo 0-32%", "4/255", "Sem respiracao"],
        ],
        widths=[24, 11, 27, 16, 22],
        caption="Tabela 20 -- Quadro de decisao da atmosfera. Este e o contrato que a "
                "implementacao deve satisfazer.",
    ),
    H2("11.4 Deixando o RGB ser percebido como ambiente"),
    P("Reduzir alpha nao e a unica forma de melhorar a atmosfera. Tres medidas "
      "complementares, todas de baixo risco:"),
    B([
        "**Mover a atmosfera para as faixas de respiro.** As tres faixas entre blocos "
        "(66-110, 360-396, 512-518) tem area pequena e nao tem texto. Uma aura baixa "
        "nessas faixas e percebida como profundidade sem passar por cima de nada.",
        "**Trocar o gradiente unico do topo por dois gradientes de canto.** Um brilho "
        "assimetrico (canto superior esquerdo, onde esta a marca, mais forte) e menos "
        "uniforme que a barra reta de 32% de altura, que e o que hoje faz a tela parecer "
        "lavada.",
        "**Usar a cor escolhida como luz, nao como tinta.** O gradiente atual usa a cor "
        "com alpha 0xFF no topo e 0x00 embaixo (`rebuildShaders`, `:130-131`). Em um "
        "gradiente de luz, o correto e comecar com alpha baixo e crescer -- inversao "
        "proposta em 11.5.",
    ]),
    H2("11.5 Inversao do gradiente"),
    CODE(
        "atual (AuroraFxView.java:130-133)\n"
        "  topGlow    = LinearGradient(0, 0, 0, h*0.32,\n"
        "                  [cor @ 0xFF, cor @ 0x00], CLAMP)\n"
        "  bottomGlow = RadialGradient(w/2, h, h*0.75,\n"
        "                  [cor @ 0xFF, cor @ 0x00], CLAMP)\n"
        "\n"
        "  => opaco em cima, transparente embaixo: parece uma cortina pintada.\n"
        "\n"
        "proposto\n"
        "  topGlow    = LinearGradient(0, 0, 0, h*0.32,\n"
        "                  [cor @ 0x00, cor @ AMBIENT_MAX_ALPHA], CLAMP)\n"
        "  bottomGlow = RadialGradient(w/2, h, h*0.75,\n"
        "                  [cor @ 0x00, cor @ AMBIENT_MAX_ALPHA], CLAMP)\n"
        "\n"
        "  => nasce fraco e cresce: parece luz entrando pela borda.\n"
        "  a opacidade final continua governada por setAlpha() em onDraw.",
        "Trecho 5 -- Inversao do gradiente. E uma troca de dois arrays de cores; o "
        "`setAlpha` em `onDraw` continua sendo o controlador final.",
    ),
    PB(),
]
# --------------------------------------------------------------- 12. ROADMAP
CONTENT += [
    H1("12. Roadmap por fases"),
    P("O roadmap esta ordenado por **risco percebido por fase**, nao por dificuldade "
      "tecnica. As primeiras fases sao pequenas, reversiveis e atacam diretamente a "
      "queixa. As ultimas fases sao as que mudam a linguagem visual da Home e exigem "
      "validacao visual cuidadosa na TV."),
    H2("12.1 Visao geral"),
    TBL(
        ["Fase", "Nome", "Objetivo", "Esforco", "Risco", "Depende de"],
        [
            ["0", "Linha de base", "Ja executado: corte da barra + RGB reduzido.", "Feito",
             "Baixo", "--"],
            ["1", "Correcao e robustez",
             "Corrigir os bugs reais (O-01, O-02, D-13) e unificar a regra de tinta.",
             "1-2 dias", "Baixo", "Fase 0"],
            ["2", "Hierarquia basica",
             "Peso do dock e do card; rotulos em 2o nivel; rebaixamento por foco.",
             "2-3 dias", "Baixo", "Fase 1"],
            ["3", "Vidro e materiais",
             "Vidro fino, unificacao de tinta, nova escala tipografica.",
             "2-3 dias", "Medio", "Fase 2"],
            ["4", "Atmosfera disciplinada",
             "Teto de alpha, gradiente invertido, restricoes de regiao, dessaturacao.",
             "3-4 dias", "**Medio-alto**", "Fases 2 e 3"],
            ["5", "Funcoes de 2o/3o plano",
             "Pills de estado, progresso, clima em repouso, card REMOTE resumido.",
             "3-5 dias", "Medio", "Fase 4"],
            ["6", "Barra e overlays",
             "Grade de 2 colunas, uniformizacao de overlay, pil de 2o plano.",
             "3-4 dias", "Medio", "Fase 3"],
            ["7", "Acabamento",
             "Area segura, micro-refinamentos, sweep de 15 papeis com prova.",
             "2-3 dias", "Baixo", "Fases 4, 5 e 6"],
        ],
        widths=[6, 17, 37, 11, 12, 17],
        caption="Tabela 21 -- Roadmap. O esforco e em dias de trabalho de um agente "
                " familiarizado com o codigo.",
    ),
    H2("12.2 Fase 1 -- Correcao e robustez"),
    P("**Objetivo.** Eliminar os defeitos que produzem crash, corrida e perda de estado, e "
      "unificar a regra de escolha de tinta entre faixas."),
    B([
        "`HomeActivity.java:395` -- `home.invalidate()` -> `home.postInvalidate()`.",
        "`Overlays.java:76-77` -- `wallThumbs` e `wallThumbsLoading` passam a `volatile`.",
        "`media/MusicPlaybackService.java` -- `onCreate()` restaura `repeat_mode` (e "
        "`shuffle`) das prefs antes de `restorePersistedPlayback()`.",
        "`HomeSurface` -- segundo passe de unificacao de tinta entre faixas adjacentes "
        "(Trecho 3).",
    ]),
    P("**Criterio de aceite.** Build e testes verdes; nenhuma excecao `CalledFromWrongThread` "
      "em logcat apos abrir e fechar o overlay de papeis 10 vezes; `repeat_mode` sobrevive "
      "a um restart do servico (verificavel por `dumpsys` ou reabrindo a tela Musica); "
      "captura dos 15 papeis sem fronteira de tinta visivel entre faixas."),
    H2("12.3 Fase 2 -- Hierarquia basica"),
    P("**Objetivo.** Fazer o olhar ter um destino. O item em foco deve ser o unico elemento "
      "com tinta maxima na sua regiao."),
    B([
        "Rotulos dos tiles do dock: `TEXT_MUTED` -> `TEXT_FAINT` quando sem foco; "
        "`TEXT` quando em foco.",
        "Titulo e artista do card de musica: `TEXT_MUTED` por padrao; `TEXT` quando o card "
        "esta em foco.",
        "Status Wi-Fi: `TEXT_FAINT` por padrao; `TEXT_MUTED` em repouso.",
        "Relogio: rebaixa 12% de altura quando o foco esta no rail ou no dock; volta ao "
        "tamanho cheio em repouso.",
        "Marca: rebaixada para `TEXT_MUTED_STRONG` sempre que houver foco em qualquer "
        "elemento da Home (a marca nunca e o alvo).",
    ]),
    P("**Criterio de aceite.** Em captura de tela com foco no rail, existe **exatamente um** "
      "elemento com tinta `TEXT` (100%) na regiao superior. O mesmo vale para foco no dock "
      "e para foco no card de musica."),
    H2("12.4 Fase 3 -- Vidro e materiais"),
    P("**Objetivo.** Fazer o vidro parecer vidro e nao plastico opaco."),
    B([
        "Tokens de vidro da Tabela 9: `GLASS_DARK` 60% -> 30%, `GLASS_PAPER` 90% -> 24%, "
        "`GLASS_LINE` 14% -> 20%, `GLASS_HI` 20% -> 30%.",
        "Escala tipografica da Tabela 13 aplicada; `TEXT_TITLE` e `TEXT_DISPLAY` "
        "introduzidos.",
        "Area segura: marca movida para `x = 64, y = 64`.",
        "`Surface` de foco passa de `SURFACE_FOCUS` (20%) para `SURFACE_RAISED` (15%) com "
        "anel de 2 px -- mais leve, mais nitido.",
    ]),
    P("**Criterio de aceite.** O rail deixa de parecer uma placa; a marca nunca e cortada "
      "em TV com overscan; o contraste do texto sobre o vidro permanece >= 4,5:1 em todos "
      "os 15 papeis."),
    H2("12.5 Fase 4 -- Atmosfera disciplinada"),
    P("**Objetivo.** Fazer o RGB ser ambiente e nao filtro. **Esta e a fase de maior risco "
      "perceptual** e exige validacao visual com o dono antes de qualquer outra fase "
      "seguinte."),
    B([
        "Teto de alpha por regiao (Tabela 5), com o valor em `AMBIENT_MAX_ALPHA`.",
        "Gradiente invertido (Trecho 5).",
        "Restricao de regiao: atmosfera nao desenha sob caixa de texto ativa.",
        "Dessaturacao automatica dos presets (`S <= 0.45`).",
        "`setLevel(0)` quando um overlay abre.",
        "`AuroraFxView` para de animar quando `reduceMotion` esta ligado (hoje ele nao "
        "consulta essa flag -- verificacao necessaria).",
    ]),
    P("**Criterio de aceite.** Em captura de tela em repouso, a atmosfera e **perceptivel "
      "como presenca e imperceptivel como filtro**: o usuario nao consegue apontar um texto "
      "que tenha ficado pior. Medido: a luminancia media sob o relogio varia no maximo 3% "
      "entre o estado com atmosfera e sem ela."),
    H2("12.6 Fase 5 -- Funcoes de 2o e 3o plano"),
    P("**Objetivo.** Implementar o catalogo do capitulo 4 -- as funcoes que dao contexto e "
      "atmosfera sem competir com a acao."),
    B([
        "Pill de estado da Central Remota (canto superior direito).",
        "Pip de gaming/performance ao lado da marca.",
        "Clima como linha de apoio do relogio em repouso.",
        "Nome da fonte de entrada ativa como subtitulo do tile em foco.",
        "Linha de progresso sob o card de musica (apenas com progresso real).",
        "Contagem de apps no item *\"Ver todos\"*.",
        "Migracao da informacao da barra fechada para um pill de 2o plano.",
    ]),
    P("**Criterio de aceite.** Cada funcao nova passa nos quatro testes da Tabela 6, "
      "verificados um a um na TV. Nenhuma delas altera o peso do item em foco."),
    H2("12.7 Fase 6 -- Barra e overlays"),
    P("**Objetivo.** Reduzir a area de tela coberta pela barra e unificar o material dos "
      "overlays."),
    B([
        "`MODE_INPUT` e `MODE_EQ`: grade de 2 colunas -- altura de folha de ~`dp(260)` para "
        "~`dp(150)`.",
        "Folha: linha principal em tinta maxima, conteudo em `TEXT_MUTED`, hint em "
        "`TEXT_FAINT` quando a folha esta fechada.",
        "Folha: borda de separacao em vez de sombra.",
        "Uniformizacao dos 9 overlays conforme a Tabela 19.",
        "Card `MODE_REMOTE` resumido a um pill de 2o plano quando a folha esta fechada.",
    ]),
    P("**Criterio de aceite.** A folha da barra ocupa no maximo 30% da altura da tela em "
      "qualquer modo; todos os 9 overlays seguem a mesma linguagem de foco; o conteudo da "
      "folha nao e cortado em nenhum dos 12 modos."),
    H2("12.8 Fase 7 -- Acabamento"),
    P("**Objetivo.** Fechar os detalhes e produzir a prova final."),
    B([
        "Auditoria de area segura em todos os elementos.",
        "Sweep dos 15 papeis com captura e avaliacao visual (**1 device task = 1 spawn**).",
        "Medicao de contraste final por faixa e por regiao.",
        "Medicao de PSS do processo em repouso e com musica tocando.",
        "Confirmacao de `repeat_mode` e `shuffle` persistidos apos restart do servico.",
    ]),
    P("**Criterio de aceite.** Todos os criterios das fases 1 a 6 verificados em uma mesma "
      "build, com evidencia em `output/captures/` e `_evidence/`."),
    PB(),
]

# --------------------------------------------------------------- 13. METRICAS
CONTENT += [
    H1("13. Metricas de aceitacao"),
    P("Sem metricas, um plano visual vira opiniao. As metricas abaixo sao divididas em "
      "numericas (mediveis por script) e qualitativas (avaliadas por captura e, quando "
      "possivel, por quem assiste a TV)."),
    H2("13.1 Metricas numericas"),
    TBL(
        ["#", "Metrica", "Como medir", "Alvo", "Fase"],
        [
            ["M-01", "Contraste do texto corrente sobre o fundo efetivo",
             "Sondagem de luminancia na grade 256x144 + razao WCAG, por faixa e por "
             "papel.", ">= 4,5:1 nos 15 papeis", "1, 3"],
            ["M-02", "Contraste do texto do item em foco",
             "Idem, sobre o pixel sob o texto focalizado.", ">= 7:1", "2"],
            ["M-03", "Contraste do anel de foco contra o vizinho",
             "Amostra do anel e do fundo adjacente.", ">= 3:1", "2, 3"],
            ["M-04", "Elementos com tinta maxima por regiao",
             "Contagem de pixels com alfa de tinta 100% por regiao da captura.",
             "Exatamente 1 no 1o plano", "2"],
            ["M-05", "Variacao de luminancia causada pela atmosfera",
             "Media da luminancia sob o relogio com e sem `fx` (nivel 0).",
             "<= 3%", "4"],
            ["M-06", "Alpha maximo da atmosfera",
             "Inspecao do codigo + captura do pixel mais forte da borda.",
             "<= 8/255 (20/255 no flash)", "4"],
            ["M-07", "Altura da folha da barra",
             "`sheetHeight()` por modo.", "<= dp(150) em 10 dos 12 modos", "6"],
            ["M-08", "Area de tela coberta pela folha",
             "Altura medida da folha / 720.", "<= 30%", "6"],
            ["M-09", "Alocacao por quadro no `onDraw`",
             "Revisao do codigo: nenhum `new` dentro de `onDraw`.",
             "0 alocacoes", "todas"],
            ["M-10", "PSS do processo",
             "`dumpsys meminfo` em repouso e com musica tocando.",
             "<= 80 MB (baseline a definir na Fase 0)", "7"],
            ["M-11", "Excecoes FATAL / ANR por sessao de 30 s",
             "Logcat filtrado.", "0", "todas"],
            ["M-12", "Erros `CalledFromWrongThread`",
             "Logcat.", "0", "1"],
            ["M-13", "Persistencia de `repeat_mode` / `shuffle`",
             "Reiniciar o servico e reabrir a tela Musica.",
             "Valor preservado", "1"],
            ["M-14", "Tamanho do APK",
             "`build.sh` (imprime o tamanho e o SHA-256).", "Sem regressao > 5%", "7"],
        ],
        widths=[6, 26, 30, 22, 16],
        caption="Tabela 22 -- Metricas de aceitacao. M-09 e M-14 sao metricas de "
                "guardiao: qualquer mudanca que as prejudique deve ser revertida.",
    ),
    H2("13.2 Metricas qualitativas -- o teste de 'de primeira vista'"),
    P("O pedido do dono foi sobre a **primeira impressao**. Isso nao se mede com contraste; "
      "se mede com um protocolo de observacao. O protocolo abaixo e o que deve ser "
      "aplicado a cada captura candidata, antes e depois de cada fase."),
    NUM([
        "**Mostre a captura por 5 segundos a alguem que nao conhece o produto e pergunte "
        "o que ele estabelece primeiro.** A resposta esperada: o relogio, ou o item em "
        "foco. Nunca *\"a luz\"*, nunca *\"a foto\"*, nunca *\"tudo ao mesmo tempo\"*.",
        "**Pergunte qual elemento mudaria se ele apertasse OK.** A resposta esperada e "
        "unica. Se forem varias, o 1o plano nao foi estabelecido.",
        "**Pergunte se algo esta atrapalhando a leitura.** A resposta esperada e nao "
        "apenas *\"nao\"* -- mas nenhuma ressalva do tipo *\"esse brilho na esquerda\"* ou "
        "*\"o fundo do rodape\"*.",
        "**Verifique a presenca da atmosfera.** A resposta esperada e *\"tem uma luz "
        "suave\"* ou *\"nao percebi\"*. NUNCA *\"ta com uma luz estranha\"* ou *\"esta "
        "colorido\"*.",
        "**Verifique a legibilidade do rotulo dos tiles do dock a 3 metros.** E o teste "
        "que separa uma Home Bonita de uma Home inutil.",
    ]),
    H2("13.3 Comparacao A/B"),
    P("Toda captura candidata precisa ser comparada com a **mesma cena** da versao "
      "anterior: mesmo wallpaper, mesmo estado do player, mesmo foco. O pipeline de "
      "comparacao ja provou ser util no bake dos papeis 01-05 -- Laplaciano +228,4% como "
      "metrica de nitidez. Para o plano visual, a metrica equivalente e a diferenca de "
      "contraste e a contagem de M-04."),
    NOTE("**Cuidado com a licao do bake.** A prova numerica do bake foi solida, mas a "
         "avaliacao visual nao distinguiu as variantes A/B35/B55. Conclusao pratica: uma "
         "metrica numerica forte **nao substitui** a avaliacao visual. Por isso o protocolo "
         "13.2 e obrigatorio, e nao opcional."),
    PB(),
]

# --------------------------------------------------------------- 14. RISCOS
CONTENT += [
    H1("14. Riscos, dependencias e licoes aprendidas"),
    H2("14.1 Registro de riscos"),
    TBL(
        ["ID", "Risco", "Prob.", "Impacto", "Mitigacao"],
        [
            ["R-01", "A reducao do RGB torna a Home 'morta' (o oposto da queixa).",
             "Media", "**Alto**",
             "Calibrar por captura na TV, nao no papel. Manter o degrau de 5/255 (repouso) "
             "e 6/255 (musica) como piso, nunca 0."],
            ["R-02", "Unificar a tinta entre faixas piora a leitura em papeis de alto "
             "contraste.", "Media", "Medio",
             "A unificacao so e aplicada a faixas adjacentes com menos de 24 px entre "
             "elas; medir M-01 em todos os 15 papeis antes de aceitar."],
            ["R-03", "Vidro mais fino deixa os icones do rail ilegiveis sobre papel "
             "claro.", "Media", "Medio",
             "Manter o fio de borda (`GLASS_LINE` a 20%) e o fundo do pill de foco, que "
             "tem fundo proprio. Medir M-03."],
            ["R-04", "Grade de 2 colunas em `MODE_INPUT` quebra a ordem de foco esperada.",
             "Baixa", "Medio",
             "Reordenar a navegacao para seguir a ordem visual (linha a linha). "
             "Verificar com D-pad na TV."],
            ["R-05", "Alocacao por quadro introduzida na passagem de unificacao.",
             "Baixa", "Alto",
             "A passagem roda **na troca de wallpaper**, nunca em `onDraw`. Guardiao M-09."],
            ["R-06", "Conflito de edicao com outro agente nos mesmos arquivos.",
             "**Alta**", "Medio",
             "Um dono por arquivo por vez; publicar no mailbox antes de editar; ver "
             "matriz do capitulo 15."],
            ["R-07", "Colisao de fila na TV durante a validacao visual.",
             "**Alta**", "**Alto**",
             "Ver 14.3. Regra: **1 device task = 1 spawn**; o supervisor faz o install."],
            ["R-08", "Regressao de `repeat_mode` ao rebaixar o servico a 2o plano.",
             "Baixa", "Medio",
             "Fase 1 corrige a persistencia antes de qualquer trabalho de hierarquia."],
            ["R-09", "Nao ha como medir frame-time na ROM.",
             "Certa", "Baixo",
             "Usar PSS, ausencia de FATAL/ANR e contagem de quadros por captura de tela "
             "successiva. **Nao prometer FPS.**"],
            ["R-10", "O dono nao aprova a direcao visual apos varias fases.",
             "Media", "**Alto**",
             "Fase 4 e a primeira entrega visual significativa: obter aprovacao **antes** "
             "da Fase 5. Cada fase e reversivel por design."],
            ["R-11", "APS/PSS da build cresce por causa dos assets de wallpaper.",
             "Baixa", "Medio",
             "Guardiao M-10 e M-14. Miniaturas de 64x36 no overlay, 1280x720 apenas no "
             "wallpaper ativo."],
            ["R-12", "Regressao no `onMeasure` da barra ao mudar as alturas de folha.",
             "Baixa", "Medio",
             "Reexecutar o teste de corte nos 12 modos apos qualquer mudanca de altura "
             "(Fase 6)."],
        ],
        widths=[6, 29, 9, 11, 45],
        caption="Tabela 23 -- Registro de riscos. R-07 e R-06 sao riscos de processo e "
                "foram observados na pratica.",
    ),
    H2("14.2 Dependencias"),
    B([
        "**Fase 1** nao depende de nada e nao muda comportamento visual -- e o ponto de "
        "entrada seguro.",
        "**Fases 2 e 3** dependem da Fase 1 apenas para poderem ser validadas em serie "
        "(sem a correcao do crash, um overlay aberto durante o teste aborta a sessao).",
        "**Fase 4** depende das Fases 2 e 3: sem hierarquia de peso, reduzir o alpha do "
        "RGB apenas apaga um efeito que nao competia com nada, e o ganho e invisivel.",
        "**Fase 5** depende da Fase 4: as funcoes de 2o plano precisam de uma atmosfera "
        "ja disciplinada para nao virarem mais uma camada de ruido.",
        "**Fase 6** e independente de visao e pode ser executada em paralelo com a "
        "Fase 4, em arquivos diferentes (`DynamicBarView` x `AuroraFxView`/`HomeSurface`).",
        "**Fase 7** depende de todas.",
    ]),
    H2("14.3 Licao 1 -- a fila da TV precisa de um mecanismo, nao de um pedido"),
    P("O dono reportou, textualmente: outra sessao instalou build na TV **4 vezes** durante "
      "seus testes (23:10, 23:22, 23:29 e 23:30), o que matou **2** das sessoes dele; "
      "ele escalou no mailbox **3 vezes sem resposta** e parou de usar a TV para nao "
      "brigar pela fila. A build que ficou instalada (`283fb804...`) nao era a dele."),
    P("Isso nao e um problema de boa vontade -- e um problema de **coordenacao sem "
      "mecanismo**. O protocolo depende de cada agente lembrar de consultar o mailbox "
      "antes de instalar. Proposta de reforco mecanico, a ser decidida pelo dono:"),
    CODE(
        ".tmp-adb/device.lock   (criado antes de qualquer install)\n"
        "\n"
        "  # <epoch_segundos> <agent> <motivo> <pid_da_sessao>\n"
        "  1765152000 nemotron-ultra validacao-fase-4 18422\n"
        "\n"
        "  regras:\n"
        "    1. o agente que vai instalar CRIA o lock com seu pid\n"
        "    2. se o lock existe e o pid esta vivo -> NAO instalar; avisar no mailbox\n"
        "    3. lock com pid morto ha mais de 30 min -> pode ser removido\n"
        "    4. ao terminar a validacao -> remover o lock e publicar no mailbox\n"
        "\n"
        "  Vantagem: impede colisao mesmo que o mailbox nao seja lido.\n"
        "  custo: um arquivo, um script de verificacao, disciplina de limpeza.",
        "Trecho 6 -- Proposta de lockfile para a fila de device. **Requer decisao do "
        "dono** -- ate la, a regra atual (1 device task = 1 spawn, installso pelo "
        "supervisor) permanece.",
    ),
    H2("14.4 Licao 2 -- `repeat_mode` revertendo e uma falha de estado, nao de UI"),
    P("O `repeat_mode` passou de 1 para 0 na correlacao com um dos force-stops. A "
      "investigacao encontrou duas causas complementares, e ambas precisam ser corrigidas:"),
    NUM([
        "**Causa estrutural.** `MusicPlaybackService.onCreate()` nao restaura o "
        "`repeat_mode` das prefs; o `PlaybackQueue` nasce com `repeatMode = 0` "
        "(`media/PlaybackQueue.java:21`). Se o servico reiniciar sozinho, o modo volta "
        "para OFF.",
        "**Causa de persistencia.** `MusicActivity` grava a preferencia com `apply()`, que "
        "faz commit em memoria imediato mas flush em disco em background. Um kill abrupto "
        "pode perder o valor. **Correcao:** gravar as preferencias criticas de estado com "
        "`commit()` em vez de `apply()` -- o custo de I/O e irrelevante para uma acao "
        "rara do usuario, e a garantia e necessaria.",
    ]),
    P("Alem disso, `shuffle` tem o mesmo padrao e provavelmente o mesmo problema: e "
      "lido das prefs em `MusicActivity.java:262` e nunca restaurado pelo servico."),
    PB(),
]

# --------------------------------------------------------------- 15. MATRIZ DE ARQUIVOS
CONTENT += [
    H1("15. Matriz de arquivos, donos e escopo de mudanca"),
    P("A regra de colaboracao do projeto e **um dono por arquivo por vez**. A tabela abaixo "
      "e a referencia para qualquer agente que for executar uma fase. **Nenhum arquivo deve "
      "ser editado por dois agentes no mesmo periodo.**"),
    TBL(
        ["Arquivo", "Dono atual", "Fases que o tocam", "Natureza da mudanca"],
        [
            ["`ui/Theme.java`", "Buffy + Vibe", "3, 7",
             "Tokens novos (Tabela 12) + reducao de opacidade do vidro (Tabela 9)."],
            ["`ui/HomeSurface.java`", "Buffy + Vibe", "1, 2, 3, 5",
             "Unificacao de tinta, rebaixamento por foco, escala tipografica, pills de 2o "
             "plano."],
            ["`ui/AuroraFxView.java`", "nemotron-ultra", "4",
             "Teto de alpha, gradiente invertido, restricao de regiao, dessaturacao."],
            ["`HomeActivity.java`", "nemotron-ultra", "1, 4, 5",
             "`postInvalidate`, propagacao de estado de plano, `reduceMotion` no FX."],
            ["`DynamicBarView.java`", "Buffy", "6",
             "Grade de 2 colunas, hierarquia tinta da folha, borda de separacao."],
            ["`DynamicBarModel.java`", "Buffy", "6", "Estado do 1o/2o plano da barra."],
            ["`ui/Overlays.java`", "Buffy + Vibe", "1, 6",
             "`volatile` em `wallThumbs`, uniformizacao de material."],
            ["`media/MusicPlaybackService.java`", "Vibe", "1",
             "Restaurar `repeat_mode` e `shuffle` no `onCreate`."],
            ["`media/MusicActivity.java`", "Vibe", "1", "`commit()` nas preferencias "
             "criticas de estado."],
            ["`ui/Icons.java`", "Buffy", "--", "Somente se um novo icone for necessario."],
        ],
        widths=[27, 16, 17, 40],
        caption="Tabela 24 -- Matriz de arquivos. Os donos sao os registrados em "
                "`docs/RESPOSTAS_AGENTES.md`; qualquer atribuicao nova deve ser publicada "
                "no mailbox antes da edicao.",
    ),
    H2("15.1 Protocolo de execucao por fase"),
    NUM([
        "Publicar a intencao no topo de `docs/RESPOSTAS_AGENTES.md`, com arquivos alvo, "
        "fase e criterio de aceite.",
        "Fazer backup do arquivo (`.bak-<tema>-<data>`) antes da edicao.",
        "Aplicar a mudanca minima, em passos pequenos.",
        "Rodar `tools/dev/build.sh ultra-home <tarefa>` apos **cada** passo (a task de "
        "build e `compileDebugJavaWithJavac` + `testDebugUnitTest`; `assembleDebug` para "
        "o APK).",
        "Se o build quebrar, desfazer o passo.",
        "Publicar o resultado no mailbox, com as linhas alteradas e a prova do build.",
        "Pedir o slot de device ao supervisor. **Nunca instalar em paralelo.**",
    ]),
    NOTE("**Lembrete de ambiente.** O build so roda por `tools/dev/build.sh` (Git Bash/MSYS2 "
         "no host); `gradlew.bat` causa crash da JVM neste host. O `adb install -r` "
         "reaplica o IME: `ime set com.philco.dynbar/.ime.PhilcoQwertyIme` apos cada "
         "install."),
    PB(),
]

# --------------------------------------------------------------- 16. VALIDACAO
CONTENT += [
    H1("16. Plano de validacao"),
    P("A validacao segue os rotulos exatos do projeto, na ordem obrigatoria. Nenhuma "
      "fase pode ser declarada concluida sem a evidencia correspondente."),
    H2("16.1 Os sete estados"),
    TBL(
        ["Rotulo", "O que comprova", "Evidencia"],
        [
            ["`ANALYZED`", "Fonte e logs inspecionados.",
             "Referencias `arquivo:linha` verificadas no codigo."],
            ["`IMPLEMENTED`", "A mudanca existe no source.", "Diff no `git diff HEAD`."],
            ["`COMPILED`", "O build passou.",
             "Saida de `tools/dev/build.sh` (BUILD SUCCESSFUL + SHA-256)."],
            ["`OFFLINE_VALIDATED`", "Testes sem device.",
             "XML em `source/philco-ultra-home/app/build/test-results/testDebugUnitTest/`."],
            ["`INSTALLED`", "O APK esta na TV.",
             "`adb shell dumpsys package com.philco.dynbar` (versionCode, lastUpdateTime) "
             "+ SHA-256 do APK instalado."],
            ["`DEVICE_VALIDATED`", "A funcao funciona no aparelho.",
             "Logcat sem FATAL/ANR; `dumpsys meminfo` (PSS); foco via `uiautomator`."],
            ["`VISUALLY_CONFIRMED`", "A saida fisica foi confirmada.",
             "Capturas em `output/captures/` (nao `adb exec-out`, que falha nesta ROM)."],
        ],
        widths=[20, 34, 46],
        caption="Tabela 25 -- Os estados de validacao. **Compilar nao valida nada no "
                "produto** -- a distincao entre `COMPILED` e `VISUALLY_CONFIRMED` e o "
                "que impede uma entrega enganosa.",
    ),
    H2("16.2 Procedimento por fase"),
    B([
        "**Offline:** `tools/dev/build.sh ultra-home compileDebugJavaWithJavac` e depois "
        "`tools/dev/build.sh ultra-home testDebugUnitTest`. Se alguma task falhar, "
        "desfazer o passo.",
        "**Install (uma unica vez):** apenas pelo supervisor, com a fila livre. "
        "Reaplicar o IME depois do install.",
        "**Device:** abrir a Home, ciclar o foco pelo rail, dock e card, abrir cada folha "
        "da barra (12 modos), abrir e fechar cada overlay (9). Vigiar logcat por 30 s.",
        "**Visual:** capturar os 15 papeis com o mesmo estado de foco, mais as capturas de "
        "cada overlay e de cada folha da barra.",
        "**Numerico:** rodar a sonda de contraste (grade 256x144) sobre as capturas e "
        "registrar M-01 a M-06.",
        "**Qualitativo:** aplicar o protocolo 13.2 com o dono do produto.",
    ]),
    H2("16.3 Evidencia a produzir"),
    TBL(
        ["Artefato", "Caminho", "Gerado por"],
        [
            ["Capturas de tela", "`output/captures/`",
             "`tools/dev/tv.sh shot <arquivo>` (usa `/sdcard` + `pull`)."],
            ["Logcat filtrado", "`_evidence/`",
             "`tools/dev/tv.sh logs <n>` (FATAL/ANR + tags do app)."],
            ["PSS / meminfo", "`_evidence/`", "`dumpsys meminfo com.philco.dynbar`."],
            ["Resultados de teste", "`source/philco-ultra-home/app/build/test-results/"
             "testDebugUnitTest/*.xml`", "`testDebugUnitTest`."],
            ["SHA-256 e tamanho do APK", "registro no mailbox",
             "Saida de `tools/dev/build.sh`."],
            ["Diff", "`git diff HEAD`", "--"],
        ],
        widths=[24, 40, 36],
        caption="Tabela 26 -- Artefatos de evidencia. `_evidence/` **nao esta no "
                "`.gitignore`**: revisar antes de qualquer `git add -A`.",
    ),
    PB(),
]

# --------------------------------------------------------------- 17. PENDENCIAS
CONTENT += [
    H1("17. Decisoes do dono e pendencias"),
    P("O plano esta escrito para ser executado. As itens abaixo precisam de uma decisao "
      "antes de a Fase 4 comecar."),
    TBL(
        ["#", "Decisao", "Opcoes", "Recomendacao", "Prazo"],
        [
            ["D-01", "Direcao geral do rebaixamento do RGB",
             "(a) teto 8/255 em todas as regioes; (b) 8/255 apenas nas faixas de "
             "respiro, mantendo 5/255 no topo; (c) desativar o FX em repouso.",
             "**(b)** -- preserva a sensacao de ambiente sem tocar na leitura.",
             "Antes da Fase 4"],
            ["D-02", "Funcao legal de 2o plano preferida para a primeira entrega",
             "(a) pill da Central Remota; (b) pip de gaming; (c) clima no repouso; "
             "(d) progresso.",
             "**(a)** -- utilidade imediata e verificacao simples.",
             "Antes da Fase 5"],
            ["D-03", "Mecanismo de fila de device",
             "(a) manter apenas a regra do protocolo; (b) adotar o lockfile "
             "`.tmp-adb/device.lock`.",
             "**(b)** -- quatro colisoes em uma noite provam que a regra sozinha nao basta.",
             "Imediato"],
            ["D-04", "Viabilidade de `commit()` nas preferencias criticas",
             "(a) `commit()` apenas para `repeat_mode` e `shuffle`; (b) `commit()` em "
             "todas as preferencias do player.",
             "**(a)** -- corrige o defeito sem transformar toda gravacao em I/O sincrono.",
             "Fase 1"],
            ["D-05", "Grade de 2 colunas em `MODE_INPUT` e `MODE_EQ`",
             "(a) sim, reduzindo a altura da folha; (b) nao, mantendo 1 coluna e "
             "altura `dp(260)`.",
             "**(a)** -- devolve 110 px de altura de tela ao usuario.",
             "Antes da Fase 6"],
        ],
        widths=[6, 24, 32, 24, 14],
        caption="Tabela 27 -- Decisoes pendentes do dono do produto.",
    ),
    H2("17.1 Proximos passos imediatos"),
    NUM([
        "Aplicar a Fase 1 (correcoes O-01, O-02, D-13 + unificacao de tinta).",
        "Build e testes offline.",
        "Publicar no mailbox com arquivo:linha e a prova do build.",
        "Pedir o slot de device ao supervisor.",
        "Gerar o PDF deste plano em `docs/PLANO_MELHORIA_HOME.pdf` e a fonte Markdown em "
        "`docs/superpowers/plans/`.",
        "Atualizar `docs/AI_HANDOFF.md`, `docs/AI_DECISIONS.md` e `docs/AI_TEST_RESULTS.md` "
        "com os rotulos de validacao.",
    ]),
    PB(),
]

# --------------------------------------------------------------- APENDICES
CONTENT += [
    H1("Apendice A -- Glossario"),
    TBL(
        ["Termo", "Significado neste plano"],
        [
            ["1o plano", "O elemento em foco. Exclusivo, com tinta maxima e movimento."],
            ["2o plano", "Contexto: relogio, Wi-Fi, estado do player, clima. Subsidiario."],
            ["3o plano", "Atmosfera: aura RGB, wallpaper, vidro fino. Nao informa."],
            ["Promocao", "Transicao de um elemento do 2o para o 1o plano ao receber foco."],
            ["Rebaixamento", "Transicao inversa, por perda de foco ou abertura de overlay."],
            ["Veu", "Gradiente sobre o wallpaper, com alfa, para garantir contraste do "
             "texto."],
            ["Vidro", "Superficie translucida da interface. Deve ser fino."],
            ["Tinta", "Cor do texto. `TEXT` (100%), `TEXT_MUTED` (80%), `TEXT_FAINT` (70%)."],
            ["Alfa", "Opacidade de 0 a 255 aplicada a um pixel."],
            ["Atmosfera", "Camada de luz de cor, sem conteudo informacional."],
            ["Area segura", "Regiao da tela livre de overscan: 64 px nas bordas."],
            ["Sweep", "Captura sequencial dos 15 papeis de parede para comparacao."],
            ["D-pad", "Setas + OK + Back. Unico metodo de entrada do aparelho."],
        ],
        widths=[20, 80],
        caption="Tabela 28 -- Glossario.",
    ),
    PB(),
    H1("Apendice B -- Indice de referencias de codigo"),
    P("Todas as referencias foram verificadas no codigo em 2026-12-08, no commit base "
      "`ef9f7be0e78f6c8124c2e51f300fbd87d5b94eee`."),
    TBL(
        ["Arquivo", "Linhas", "Assunto"],
        [
            ["`ui/Theme.java`", "16-63", "Tokens de cor, vidro, veus e acentos."],
            ["`ui/Theme.java`", "70-98", "Tipografia e icones (cacheados)."],
            ["`ui/HomeSurface.java`", "56-61", "Constantes de layout."],
            ["`ui/HomeSurface.java`", "121-137", "Frames do card de musica (25 fps)."],
            ["`ui/HomeSurface.java`", "147-164", "Sondagem de luminancia e bandas de veu."],
            ["`ui/HomeSurface.java`", "387-409", "Desenho do veu e escolha de tinta."],
            ["`ui/HomeSurface.java`", "413-436", "Foco, ciclo de vida e escala."],
            ["`ui/HomeSurface.java`", "440-460", "Sequencia de `onDraw`."],
            ["`ui/HomeSurface.java`", "486-500", "Bandeja de vidro do rail e pill de foco."],
            ["`ui/AuroraFxView.java`", "33-43", "Presets, bandas, frame rate e estado."],
            ["`ui/AuroraFxView.java`", "79-105", "`setColor`, `setLevel`, `setActive`, "
             "`flash`."],
            ["`ui/AuroraFxView.java`", "107-120", "Estagios e loop de animacao."],
            ["`ui/AuroraFxView.java`", "128-134", "Gradientes."],
            ["`ui/AuroraFxView.java`", "140-200", "Desenho da atmosfera."],
            ["`HomeActivity.java`", "100-101", "`ambientColor` / `ambientLevel`."],
            ["`HomeActivity.java`", "180-215", "Composicao da raiz e ordem de `addView`."],
            ["`HomeActivity.java`", "375-395", "Estado do ambiente e `invalidateSurface`."],
            ["`DynamicBarView.java`", "276-281", "Gradientes de acento por modo."],
            ["`DynamicBarView.java`", "430-438", "`sheetMax()` e `onMeasure`."],
            ["`DynamicBarView.java`", "442-459", "Alturas de folha por modo."],
            ["`ui/Overlays.java`", "23-24", "Identificadores dos 9 overlays."],
            ["`ui/Overlays.java`", "73-93", "Campos, `WALL_NAMES`, `PREFS_LABELS`, "
             "`QUICK_ROWS`."],
            ["`ui/Overlays.java`", "649-679", "Miniaturas de wallpaper (thread daemon)."],
            ["`media/MusicActivity.java`", "262-263", "Leitura de `shuffle` e `repeat_mode`."],
            ["`media/MusicActivity.java`", "1010-1011", "Gravacao das preferencias."],
            ["`media/MusicPlaybackService.java`", "44-53", "`onCreate` e `restorePersistedPlayback`."],
            ["`media/MusicPlaybackService.java`", "60-71", "`persistPlaybackSnapshot`."],
            ["`media/MusicPlaybackService.java`", "452-460", "`setQueue`."],
            ["`media/PlaybackQueue.java`", "11-45", "`repeatMode` e `set()`."],
        ],
        widths=[26, 14, 60],
        caption="Tabela 29 -- Indice de referencias.",
    ),
    PB(),
    H1("Apendice C -- Checklist de revisao"),
    P("Use este checklist a cada revisao de fase. Ele e a traducao operacional das "
      "metricas do capitulo 13."),
    H2("C.1 Antes de comecar"),
    B([
        "[ ] `git status` limpo ou understood; work de outros agentes preservado.",
        "[ ] `git diff HEAD` lido integralmente.",
        "[ ] Entrada publicada no topo de `docs/RESPOSTAS_AGENTES.md` com arquivos alvo.",
        "[ ] Backup `.bak-<tema>-<data>` feito para cada arquivo a editar.",
        "[ ] Dono do arquivo confirmado na matriz do capitulo 15.",
    ]),
    H2("C.2 A cada passo de codigo"),
    B([
        "[ ] Build rodado (`compileDebugJavaWithJavac`).",
        "[ ] Testes rodados (`testDebugUnitTest`).",
        "[ ] Nenhum `new` adicionado dentro de `onDraw` (M-09).",
        "[ ] Nenhum literal de cor novo fora de `Theme.java`.",
        "[ ] Nenhuma API acima de 19 (lint `NewApi` = FATAL).",
        "[ ] Nenhuma chamada a API do middleware Realtek.",
    ]),
    H2("C.3 Antes de pedir o device"),
    B([
        "[ ] Fila da TV livre; slot confirmado com o supervisor.",
        "[ ] Nenhum outro agente em tarefa de device (1 device task = 1 spawn).",
        "[ ] IME sera reaplicado depois do install.",
        "[ ] Roteiro de captura escrito (quais telas, qual foco, qual estado).",
        "[ ] `adb exec-out screencap` **nao** sera usado (falha nesta ROM).",
    ]),
    H2("C.4 Antes de declarar a fase concluida"),
    B([
        "[ ] Todas as metricas da fase foram medidas e registradas.",
        "[ ] Capturas em `output/captures/`.",
        "[ ] Logcat sem FATAL/ANR.",
        "[ ] PSS registrado.",
        "[ ] Protocolo qualitativo 13.2 aplicado.",
        "[ ] Rotulos `ANALYZED` ... `VISUALLY_CONFIRMED` preenchidos no handoff.",
        "[ ] Entrada final publicada no mailbox.",
    ]),
    H2("C.5 Antes de integrar"),
    B([
        "[ ] `docs/AI_HANDOFF.md` atualizado nas 9 secoes obrigatorias.",
        "[ ] `docs/AI_DECISIONS.md` com as decisoes D-01 a D-05.",
        "[ ] `docs/AI_TEST_RESULTS.md` com as evidencias.",
        "[ ] `git diff HEAD` revisado; nada de `git add -A` sem revisar `_evidence/`.",
        "[ ] Commit apenas por ordem expressa do dono.",
    ]),
    NOTE("**Estado atual deste documento:** ANALYZED. O plano foi escrito a partir de "
         "inspecao direta do codigo; a execucao das fases ainda nao comecou."),
    PB(),
]


# =============================================================================
# MAIN
# =============================================================================

def build():
    doc = BaseDocTemplate(
        PDF_OUT, pagesize=A4,
        leftMargin=ML, rightMargin=MR, topMargin=MT, bottomMargin=MB,
        title=DOC_TITLE,
        author="PhilcoOS Ultra 777",
        subject="Plano de melhoria visual da Home (visibilidade, hierarquia, atmosfera)",
        creator="scripts/build_home_plan_pdf.py",
    )
    frame_cover = Frame(ML, MB, AVAIL, PH - MB - 2.4 * cm, id="cover")
    frame_body = Frame(ML, MB, AVAIL, PH - MB - MT, id="body")
    doc.addPageTemplates([
        PageTemplate(id="cover", frames=[frame_cover], onPage=_cover),
        PageTemplate(id="body", frames=[frame_body], onPage=_footer),
    ])

    story = []
    # Pagina de capa (conteudo proprio, sem cabecalho padrao).
    # O primeiro espacador empurra o conteudo para fora da faixa escura do topo.
    story.append(Spacer(1, 3.9 * cm))
    story.append(Paragraph("PLANO DE TRABALHO", S["cover_kicker"]))
    story.append(Paragraph("Plano de Melhoria Visual da Home", S["cover_title"]))
    story.append(Spacer(1, 0.2 * cm))
    story.append(Paragraph(
        "Visibilidade, hierarquia em tres planos e atmosfera disciplinada para o "
        "PhilcoOS Ultra 777", S["cover_sub"]))
    story.append(Spacer(1, 0.9 * cm))

    meta = [
        ["Documento", "Plano de melhoria visual da Home"],
        ["Data", "08 de dezembro de 2026"],
        ["Produto", "PhilcoOS Ultra 777 -- Home ativa (`com.philco.dynbar`)"],
        ["Aparelho", "Philco PH42F10DSGWAVA -- Android 4.4.2 / API 19 -- 1280x720 -- "
         "~512 MB RAM -- SoC Realtek RTD298X"],
        ["Commit base", "ef9f7be0e78f6c8124c2e51f300fbd87d5b94eee"],
        ["Branch", "pad/rev13-close-gaps (arvore com WIP de varias sessoes -- "
         "preservar)"],
        ["Escopo", "Diagnostico, sistema de planos, catalogo de funcoes de 2o/3o plano, "
         "roadmap, metricas e riscos"],
        ["Fora de escopo", "Reescrita da Home, mudanca de contrato de API, middleware "
         "Realtek, dependencias novas"],
        ["Estado", "ANALYZED"],
    ]
    rows = [[Paragraph(fmt(a), S["cell_b"]), Paragraph(fmt(b), S["cell"])]
            for a, b in meta]
    t = Table(rows, colWidths=[3.6 * cm, AVAIL - 3.6 * cm], hAlign="LEFT")
    t.setStyle(TableStyle([
        ("VALIGN", (0, 0), (-1, -1), "TOP"),
        ("LINEBELOW", (0, 0), (-1, -2), 0.4, RULE),
        ("LEFTPADDING", (0, 0), (-1, -1), 0),
        ("RIGHTPADDING", (0, 0), (-1, -1), 6),
        ("TOPPADDING", (0, 0), (-1, -1), 6),
        ("BOTTOMPADDING", (0, 0), (-1, -1), 6),
        ("TEXTCOLOR", (0, 0), (0, -1), INK),
    ]))
    story.append(t)
    story.append(Spacer(1, 0.8 * cm))
    story.append(Paragraph(
        "<b>Sumario.</b> Diagnostico com 14 causas verificadas (cap. 2); sistema de tres "
        "planos com orcamento de atencao (cap. 3); catalogo de <b>funcoes legais de 2o e "
        "3o plano</b> (cap. 4); veus, materiais e paleta (cap. 5 e 6); tipografia, layout, "
        "barra e overlays (cap. 7 a 10); regras da atmosfera RGB (cap. 11); roadmap de 7 "
        "fases (cap. 12); metricas (cap. 13); riscos e licoes (cap. 14); matriz de "
        "arquivos (cap. 15); validacao (cap. 16); decisoes pendentes (cap. 17).",
        S["cover_sub"]))
    story.append(NextPageTemplate("body"))
    story.append(PageBreak())

    story.extend(_render(CONTENT))

    doc.build(story)
    return doc.page


def main():
    os.makedirs(os.path.dirname(PDF_OUT), exist_ok=True)
    os.makedirs(os.path.dirname(MD_OUT), exist_ok=True)
    pages = build()
    with io.open(MD_OUT, "w", encoding="utf-8") as fh:
        fh.write(_markdown(CONTENT))
    size = os.path.getsize(PDF_OUT)
    print("PDF  : %s" % PDF_OUT)
    print("       %d paginas, %d bytes" % (pages, size))
    print("MD   : %s" % MD_OUT)
    print("       %d bytes" % os.path.getsize(MD_OUT))
    if pages < 30:
        print("AVISO: o plano tem %d paginas; o minimo pedido e 30." % pages)
        return 1
    print("OK: minimo de 30 paginas atendido.")
    return 0


if __name__ == "__main__":
    sys.exit(main())




