/**
 * Teste das regras do plugin global model-fallback.
 *
 *   node tools/dev/check-model-fallback.ts
 *
 * Usa os erros REAIS observados no log do servidor
 * (~/.local/share/opencode/log/opencode.log).
 */
import {
  base,
  errorText,
  isRecoverable,
  isSafetyRejection,
  pickNextHealthy,
  pickSameProviderAlternative,
  type Ref,
} from "file:///C:/Users/novog/.config/opencode/local-plugins/model-fallback/rules.ts"

let fails = 0
const ok = (m: string) => console.log("OK    " + m)
const bad = (m: string) => {
  fails += 1
  console.log("FALHA " + m)
}
const check = (cond: boolean, m: string) => (cond ? ok(m) : bad(m))

// --- 1) Rejeicao real do filtro de seguranca (tipo provider.invalid-request)
const safetyError = {
  type: "provider.invalid-request",
  message: "input rejected by content safety screening",
  status: 400,
}
check(isSafetyRejection(safetyError), "detecta rejeicao por content safety screening (mensagem)")
check(isRecoverable(safetyError), "rejeicao de seguranca e recuperavel (troca de modelo)")

// --- 2) Mesmo erro vindo so no corpo da resposta HTTP
const safetyBodyOnly = {
  type: "provider.invalid-request",
  status: 400,
  response: { body: '{"error":{"message":"input rejected by content safety screening","type":"invalid_request_error"}}' },
}
check(isSafetyRejection(safetyBodyOnly), "detecta rejeicao pelo corpo da resposta")
check(isRecoverable(safetyBodyOnly), "rejeicao no corpo da resposta e recuperavel")

// --- 3) Variacoes de texto do mesmo filtro
for (const text of [
  "content_safety",
  "Content filter triggered",
  "blocked by our safety system",
  "prohibited content",
]) {
  check(isSafetyRejection({ type: "provider.invalid-request", message: text }), `detecta variante: "${text}"`)
}

// --- 4) Nao deve classificar como seguranca (falso positivo)
const notSafety = { type: "provider.invalid-request", status: 400, message: "malformed request body" }
check(!isSafetyRejection(notSafety), "nao confunde invalid-request comum com seguranca")
check(!isRecoverable(notSafety), "invalid-request comum nao troca de modelo (evita giro)")

// --- 5) Erros ja tratados antes continuam iguais
const freeLimit = { type: "provider.free-limit", status: 429, message: "Free usage limit reached." }
check(isRecoverable(freeLimit) && !isSafetyRejection(freeLimit), "free-limit (429) recuperavel, nao e seguranca")

const rateLimit = { type: "provider.rate-limit", status: 429, message: "Rate limit exceeded: free-models-per-day" }
check(isRecoverable(rateLimit), "rate-limit recuperavel")

const auth = { type: "provider.unauthorized", status: 401, message: "invalid api key" }
check(isRecoverable(auth), "401 recuperavel")

const server = { type: "provider.server-error", status: 503, message: "upstream unavailable" }
check(isRecoverable(server), "5xx recuperavel")

const overflow = { type: "provider.invalid-request", status: 400, message: "context length exceeded" }
check(!isRecoverable(overflow), "estouro de contexto nao troca de modelo (compactacao)")

// --- 6) Cadeia real (mesma do opencode.jsonc global)
const chain: Ref[] = [
  { providerID: "kilo", id: "baidu/ernie-5.5-flash-preview:free", variant: "high" },
  { providerID: "openrouter", id: "baidu/ernie-5.5-flash-preview:free", variant: "high" },
  { providerID: "nvidia", id: "thinkingmachines/inkling-2-small", variant: "max" },
  { providerID: "nvidia", id: "minimaxai/minimax-m3.1-flash", variant: "thinking" },
  { providerID: "kilo", id: "nvidia/nemotron-3-ultra-550b-a55b:free", variant: "high" },
  { providerID: "opencode", id: "nemotron-3.5-super-vl-free", variant: "high" },
  { providerID: "kilo", id: "nvidia/nemotron-3.5-lightning:free", variant: "high" },
]
const inkling = chain[2]
const minimax = chain[3]

const alt = pickSameProviderAlternative(chain, inkling, () => false)
check(!!alt && base(alt) === base(minimax), "reroteia Inkling -> MiniMax (mesmo provedor nvidia)")

const altBlocked = pickSameProviderAlternative(chain, inkling, (ref) => base(ref) === base(minimax))
check(altBlocked === undefined, "sem alternativa do mesmo provendor quando todas estao bloqueadas")

const altErnie = pickSameProviderAlternative(chain, chain[0], () => false)
check(!!altErnie && altErnie.providerID === "kilo", "ERNIE Kilo -> proximo do provedor kilo (nemotron 3 ultra)")

const cooled = new Set([base(chain[3]), base(chain[4])])
const next = pickNextHealthy(chain, inkling, (ref) => cooled.has(base(ref)))
check(!!next && base(next) === base(chain[5]), "pula modelos em cooldown e escolhe o proximo saudavel")

const nextFromPrimary = pickNextHealthy(chain, { providerID: "opencode", id: "deepseek-v4.1-flash-free" }, () => false)
check(!!nextFromPrimary && base(nextFromPrimary) === base(chain[0]), "primario fora da cadeia -> usa chain[0]")

// --- 7) errorText junta mensagem + corpo + causa
const combined = errorText({
  message: "wrapper",
  response: { body: "input rejected by content safety screening" },
  cause: { message: "inner" },
})
check(combined.includes("screening") && combined.includes("inner"), "errorText junta mensagem, corpo e causa")

console.log(`\n${fails === 0 ? "TUDO VÁLIDO" : fails + " FALHA(S)"}`)
process.exit(fails === 0 ? 0 : 1)
