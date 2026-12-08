#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""Verifica o PDF do plano: paginas, texto extraido e sinais de defeito."""

import os
import re
import sys

from pypdf import PdfReader

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PDF = os.path.join(ROOT, "docs", "PLANO_MELHORIA_HOME.pdf")

reader = PdfReader(PDF)
pages = len(reader.pages)
texts = [p.extract_text() or "" for p in reader.pages]
full = "\n".join(texts)

print("paginas          : %d" % pages)
print("bytes            : %d" % os.path.getsize(PDF))
print("caracteres texto : %d" % len(full))

# paginas praticamente vazias (indicador de layout quebrado).
# A ultima pagina pode ser curta: e o fechamento normal de um documento.
thin = [i + 1 for i, t in enumerate(texts)
        if len(t.strip()) < 220 and i < len(texts) - 1]
print("paginas razoaveis: %s" % (thin if thin else "nenhuma"))
print("ultima pagina     : %d chars (fechamento permitido)" % len(texts[-1].strip()))

# marcadores de markup que escaparam do parser do reportlab.
# '<' e '&' sao legitos (comparacoes em prosa e em blocos de codigo).
bad = {
    "<b>": "tag bold visivel",
    "</b>": "tag bold visivel",
    "<font": "tag font visivel",
    "<i>": "tag italico visivel",
    "**": "negrito markdown cru",
    "__CONTENT__": "sentinela nao substituida",
    "\ufffd": "caractere nao decodificavel",
}
found = False
for token, why in bad.items():
    n = full.count(token)
    if n:
        found = True
        print("!! %-14s %-28s %d ocorrencia(s)" % (token, why, n))
if not found:
    print("marcadores       : nenhum defeito de markup encontrado")

# nao-ASCII suspeito (CJK/grego/ideogramas que nao pertencem ao documento)
cjk = re.findall(r"[\u4e00-\u9fff\u0370-\u03ff]", full)
if cjk:
    print("!! caracteres CJK/grego encontrados: %r" % sorted(set(cjk)))
else:
    print("caracteres CJK   : nenhum")

# confere os capitulos 1..17 e os apendices
expected = [
    "Sumario executivo",
    "1. Escopo",
    "2. Diagnostico",
    "3. Sistema de planos",
    "4. Funcoes legais de destaque",
    "5. Sistema de veus",
    "6. Paleta e tokens",
    "7. Tipografia",
    "8. Layout e grade",
    "9. A barra dinamica",
    "10. Overlays",
    "11. Atmosfera RGB",
    "12. Roadmap por fases",
    "13. Metricas de aceitacao",
    "14. Riscos",
    "15. Matriz de arquivos",
    "16. Plano de validacao",
    "17. Decisoes do dono",
    "Apendice A -- Glossario",
    "Apendice B -- Indice de referencias",
    "Apendice C -- Checklist de revisao",
]
missing = [e for e in expected if e not in full]
print("capitulos        : %s" % ("TODOS presentes" if not missing else
                                "FALTANDO %s" % missing))

# tabelas numeradas
tabs = sorted(set(int(m) for m in re.findall(r"Tabela (\d+) ", full)))
print("tabelas          : %d (%s)" % (len(tabs), ",".join(str(t) for t in tabs)))
gaps = [i for i in range(1, max(tabs) + 1) if i not in tabs] if tabs else []
print("numeracao        : %s" % ("sequencial" if not gaps else "lacunas %s" % gaps))

# trechos de codigo
tr = sorted(set(int(m) for m in re.findall(r"Trecho (\d+) ", full)))
print("trechos de codigo: %d (%s)" % (len(tr), ",".join(str(t) for t in tr)))

ok = (pages >= 30 and not thin and not missing and not found and not cjk)
print()
print("RESULTADO: %s" % ("PASS" if ok else "FAIL"))
sys.exit(0 if ok else 1)
