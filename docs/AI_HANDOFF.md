## 2026-11-29

- **Código:** rascunha isolada dos comentários mock em `source/philco-home/src/com/philco/ultra777/home/MainActivity.java`.
- **Revisão feita:** nenhuma revisão de funcionalidade nesta rodada. Apenas um marcador de rascunha foi inserido para que os comentários mock fiquem separados do commit de revisão de olhos-frescos da Home.
- **Destino decidido:** o trecho mock não entra no commit de Home. Fica como rascunha isolada, fora do commit de revisão da Home (dock/legenda/jogo/player/música/menu/layout).

### Commit de rascunha
- Hash: `ba5ff0fe8887a8c182a58dc3e364c55931e2be4c`
- Branch: `main`
- Mensagem: `rascunha: isolar comentários mock_review em MainActivity.java`
- Arquivo da rascunha: `source/philco-home/src/com/philco/ultra777/home/MainActivity.java`
- Escopo pretendido: comentário only; sem dock, legenda, jogo, player, música, menu ou layout.

### Próximo limite claro
- Próximo commit adicional (revisão de olhos-frescos da Home) não pode incluir o trecho mock.
- Se surgir qualquer dúvida sobre o que vai no commit de Home, usar este registro como referência.
