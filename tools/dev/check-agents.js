#!/usr/bin/env node
/**
 * Verifica a configuração do time de agentes do OpenCode.
 *
 *   node tools/dev/check-agents.js
 *
 * Checa: agentes (model + prompt), comandos (frontmatter + agent existente),
 * skills (SKILL.md) e a consistência da cadeia de fallback entre os papéis.
 * Exit 0 = tudo válido; exit 1 = há falha.
 */
const fs = require("fs");
const os = require("os");
const path = require("path");

const ROOT = path.resolve(__dirname, "..", "..");
const GLOBAL = path.join(os.homedir(), ".config", "opencode");
const CMD_DIR = path.join(GLOBAL, "commands");
const SKILL_DIR = path.join(GLOBAL, "skills");
const ROLES = ["nemotron-ultra", "reviewer", "architect", "tester", "vision", "docs", "simplifier"];

let fails = 0;
const ok = (m) => console.log("OK    " + m);
const bad = (m) => { fails += 1; console.log("FALHA " + m); };

const cfg = JSON.parse(fs.readFileSync(path.join(ROOT, "opencode.json"), "utf8"));
const agents = cfg.agent || {};

// 1) agentes
for (const id of Object.keys(agents)) {
  const a = agents[id];
  if (!a.model) bad(`${id} sem model`);
  if (!a.prompt) { bad(`${id} sem prompt`); continue; }
  const rel = a.prompt.replace(/^\{file:\.\/(.+)\}$/, "$1");
  if (!fs.existsSync(path.join(ROOT, rel))) bad(`${id} prompt inexistente: ${rel}`);
}
ok(`${Object.keys(agents).length} agentes com model+prompt válidos`);

// 2) comandos
const cmds = fs.readdirSync(CMD_DIR).filter((f) => f.endsWith(".md"));
for (const f of cmds) {
  const t = fs.readFileSync(path.join(CMD_DIR, f), "utf8");
  const fm = (t.match(/^---\r?\n([\s\S]*?)\r?\n---/) || [])[1];
  if (!fm || !/^description:/m.test(fm)) { bad(`commands/${f} sem description`); continue; }
  const agent = (fm.match(/^agent:\s*(.+)$/m) || [])[1];
  if (agent && !agents[agent]) bad(`commands/${f} agent inexistente: ${agent}`);
  else ok(`commands/${f}${agent ? " -> " + agent : ""}`);
}

// 3) skills
const skills = fs.readdirSync(SKILL_DIR).filter((d) => fs.existsSync(path.join(SKILL_DIR, d, "SKILL.md")));
ok(`${skills.length} skills com SKILL.md`);

// 4) cadeia de fallback idêntica entre os papéis de texto (vision tem cadeia VL-first, por design)
const TEXT_ROLES = ["nemotron-ultra", "reviewer", "architect", "tester", "docs", "simplifier"];
const chains = TEXT_ROLES.map((r) => Array.from({ length: 7 }, (_, i) => agents[`${r}-fallback-${i + 1}`]?.model || "AUSENTE").join("|"));
if (chains.every((c) => c === chains[0])) ok("cadeia de fallback idêntica nos papéis de texto");
else bad("cadeias de fallback divergentes entre papéis");

console.log(`\nagentes=${Object.keys(agents).length} comandos=${cmds.length} skills=${skills.length}`);
console.log(fails === 0 ? "TUDO VÁLIDO" : fails + " FALHA(S)");
process.exit(fails === 0 ? 0 : 1);