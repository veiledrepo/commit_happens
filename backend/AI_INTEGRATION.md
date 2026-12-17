# Optional Spring AI assistant (Phase 6)

The API stays server-side and read-only. Spring AI 2.1.0 supports the existing
Spring Boot 4.2 stack. The BOM manages both explicit Spring AI libraries;
no model starter is auto-configured. The SpringAiGateway is constructed only
when AI is enabled, so the normal backend needs neither a model nor an API key.

## Enable locally (PowerShell)

Supply the normal DB variables first, then enter the following in the same
backend terminal:

```powershell
$env:AI_ENABLED="true"
$env:AI_API_KEY="<your provider key>"
$env:AI_MODEL="gpt-4o-mini"
$env:AI_BASE_URL="https://api.openai.com/v1"
.\mvnw.cmd spring-boot:run
```

Set AI_ENABLED=false (default) and restart to disable. The base URL includes
the provider's OpenAI-compatible API prefix (often /v1). Other compatible
providers can use their own key, model and URL; support for the exact Chat
Completions parameters and model must be tested. Only HTTPS or loopback HTTP
is accepted. Do not commit credentials, put them in Vite env, or share them.
A ChatGPT subscription does not itself provide OpenAI API credits.

## REST contract

- GET /api/ai/status: { "enabled": false, "available": false, "state": "DISABLED" }.
  READY means a client is configured, not that a paid provider connectivity
  check has been made. Missing/invalid config produces NOT_CONFIGURED.
- POST /api/ai/ask: JSON { "question": "Which products need restocking?" }.
  Optional positive productId restricts detailed context to that product;
  overall KPI counts remain global.
- POST /api/ai/insights: no body; asks for top operational risks and actions.
- Successful POST returns answer, snapshotAt, generatedAt, productId,
  includedProducts, includedAlerts, contextTruncated.
- 400 invalid input, 404 missing product, 429 two calls already running on this
  instance, 502 empty/provider error, 503 disabled or not configured.
  Normal CRUD/analytics endpoints do not depend on the AI provider.

## Data boundaries and architecture

Controller -> AiService -> AnalyticsService (read-only DB snapshot, transaction
ends) -> AiContextBuilder -> AiGateway -> SpringAiGateway -> ChatClient.
No LLM tool execution, SQL, memory, changes to the database, automatic orders,
or background requests. Answers are untrusted advisory text, not business
decisions; render as text in the frontend, never unsanitized HTML. The backend
uses the deterministic Phase 5 calculations for all numbers.

At most 20 risk-ordered products and 20 severity-ordered alerts are submitted
per question. Product IDs, catalogue labels, calculated numbers, alert types and
IDs, global KPIs and the question may leave the application. Personal/customer/
supplier/fleet contact details, locations/GPS, free-text operational notes and
credentials are not fetched into the model context. Catalogue labels and the
question are user-controlled text; keep sensitive information out of them.
No prompt or provider body is intentionally logged. This is a single-turn
assistant with a 20-second provider timeout, zero application/SDK retries,
an 800-token completion cap, and at most two simultaneous AI calls per instance.

**Private/local demo only:** the project's REST APIs are not authenticated.
CORS is not authentication. Do not expose a paid or sensitive AI endpoint to
untrusted clients until authentication, authorization and a proper per-user
rate/spend limit are implemented.

The conversation and recommendation are not persisted; no new DB migrations.
The frontend can hide AI UI when /api/ai/status is not READY. It should only
invoke POST routes on deliberate user actions, not every dashboard poll.

Reference: https://spring.io/blog/2026/11/20/spring-ai-2-1-0-GA-available-now/
