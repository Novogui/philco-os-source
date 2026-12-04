# PhilcoOS Ultra 777 — Plano revisado (Lotes A e B)

Data: 27/11/2026. Espelhamento de tela (Miracast) removido do escopo por decisao do dono.

## Escopo mantido
- Lote A: bug do favorito (P0) + Gaming Mode com Moonlight.
- Lote B: transferencia de arquivos por Wi-Fi, noticias (RSS), fotos proprias como wallpaper.
- Miracast, playlists completas, barra/overlay sobre apps de terceiros: fora do escopo.

## Lote A — 3.1 Bug do favorito (P0)
Diagnostico antes de corrigir. Hipotese principal: contraste (botao recolorido a cada tick ~1s, pilula creme clara com texto ouro/salmao ilegivel), nao estado.
Passos: capturar matriz de estados (favoritado/nao, focado/nao, durante seek, apos troca de faixa); log de atualizacoes visuais por 2 min; so entao corrigir.
Modelo de estados: camadas independentes (Favoritado=forma do glifo; Focado=container; Pressionado=escurecimento; Desabilitado=alpha). Um unico metodo recebe (favoritado, focado, habilitado) e reaplica so quando muda. Proibido atualizar no tick periodico. Contraste >= 4.5:1.
Aceitacao: glifo legivel em todos os estados; 10 min focado no favorito sem mudanca espuria; nenhuma atualizacao sem mudanca de estado (verificavel em log).

## Lote A — 3.2 Gaming Mode com Moonlight
Moonlight v11 instalado, mas validar sessao real (H.264 HW, 10 min) antes de integrar.
Fluxo: tile "Jogos" na Home; Dynamic Bar "Preparando"; host via IP informado pelo usuario (PhilcoOS nao le configs do Moonlight); teste TCP (porta 47989, 3 amostras, timeout 1.5s) + Wi-Fi; classificar bom/aceitavel/ruim (limiares 20/50 ms, calibrar na TV); resultado informa, nunca bloqueia.
Musica: pausar e liberar player, guardar faixa/posicao/estado; retomar so com confirmacao do usuario ("Retomar musica?" 10s).
Parar trabalho periodico proprio; liberar bitmaps. Chip "Gaming" na Dynamic Bar enquanto ativo; abrir Moonlight por intent explicita.
Saida: ao voltar Home com modo ativo, limpar estado e remover chip. Se app morto ou reboot, limpar marca no proximo boot.
Fora do escopo: monitorar latencia/bitrate durante o jogo, limpar RAM, matar processos.
Aceitacao: musica suspensa <=1s; chip visivel em todas as telas; retorno sem restos; 10 min sem travar; teste de conexao com dados reais.

## Lote B — 4.1 Transferencia de arquivos por Wi-Fi
Servidor sob demanda (so enquanto modulo aberto, encerra ao sair e apos 5 min sem atividade). PIN de 4-6 digitos por sessao exibido na TV; envio sem PIN recusado. Uma conexao por vez. Aviso: HTTP, so rede local confiavel. Indicador na Dynamic Bar.
Seguranca: sanitizar nome (remover ../, barras, invalidos, vazios); gravar em .part e renomear ao concluir; nunca acumular body na RAM (TV ~512MB); limite por arquivo (inicial 1 GB, configuravel) + verificacao de espaco livre; aceitar apenas tipos esperados (foto, video, musica) por extensao/cabecalho.
Armazenamento: memória interna compartilhada (/sdcard/PhilcoOS). Android 4.4 nao grava livremente em USB. Declarar WRITE_EXTERNAL_STORAGE no manifest (verificar se ja existe; pedir aprovacao se nao). Apos upload, indexar via MediaScanner para aparecer na biblioteca de Musica.
Aceitacao: envio de foto/video (<=500MB)/musica do celular; memoria sem crescimento proporcional; envio sem PIN ou nome malicioso recusado; servidor desligado apos 5 min; arquivos no gerenciador e musica na biblioteca.

## Lote B — 4.2 Noticias
Feed RSS leve, atualizacao manual, cache local (padrao do clima). Reutilizar fabrica TLS 1.2 existente. Resumos curtos; imagens (se houver) sob demanda e reduzidas; sem atualizacao em background; Home funciona sem internet. Se feed sem imagem, card mostra titulo/fonte/horario (nao baixar paginas inteiras).
Aceitacao: atualizacao manual preenche cache; sem rede mostra cache + mensagem; memoria estavel apos 20 atualizacoes.

## Lote B — 4.3 Fotos proprias como wallpaper
Consultar MediaStore.Images fora da thread principal (mais barato, cobre USB). Decodificar com reducao de amostragem para 1280x720; miniaturas pequenas no seletor; liberar bitmaps ao sair. Escolha guardada, sem processamento contínuo.
Aceitacao: seletor lista sem travar; foto 12MP aplicada sem estourar memoria; escolha mantida apos reiniciar.

## Pontos a esclarecer (GLM)
1. PadRawInput: como le /dev/input, qual permissao, mecanismo; se funciona com outro app em foreground.
2. Evidencia "0 FATAL/ANR": periodo e cenario medido.
3. Estados "Pronto" (Standby, Centro de Controle, boot): ultimo teste na TV e duracao.
4. Comandos para registrar hardware: ro.product.cpu.abi, /proc/bus/input/devices, /dev/input/, pm list features, dumpsys wifi.

## Evidencias exigidas em cada entrega
Arquivos alterados + motivo + como desfazer. Resultado de build e analise estatica. Capturas de tela. Logs e medicoes de memoria (dumpsys meminfo) antes/depois. Testes na TV com resultado real. Estado de cada item na escala (nao iniciado / em analise / implementado / compilado / instalado / testado na TV / aprovado). SHA-256 do APK final (pacote, versionCode, assinatura preservados). Nenhum commit sem autorizacao.

## Ordem de execucao
1. Lote A: diagnostico+correcao do favorito (3.1) + teste sessao real Moonlight em paralelo; depois integracao Gaming Mode (3.2).
2. Lote B: transferencia (4.1), noticias (4.2), fotos wallpaper (4.3).
3. Cada lote so avanca apos smoke test: Home abre, Musica toca, volume/mute funcionam, Standby entra/sai, 30 min sem falha.
