// The only door between the Crumbs app and Coingecko.
//
// The API key lives in this function's environment and is added here, so the app never holds it.
// Only the routes Crumbs uses are let through, and each answer is cached at the edge so a busy
// day cannot spend the call budget.

const PLANS = {
  pro: { base: 'https://pro-api.coingecko.com/api/v3', header: 'x-cg-pro-api-key' },
  demo: { base: 'https://api.coingecko.com/api/v3', header: 'x-cg-demo-api-key' },
}

const ID = '[a-z0-9][a-z0-9._-]{0,99}' // a Coingecko id
const ADDRESS = '[1-9A-HJ-NP-Za-km-z]{32,44}' // a Solana address
const UPSTREAM_TIMEOUT_MS = 8_000

/** Every route the app may call, and for how many seconds an answer may be reused. First match wins. */
export const ROUTES = [
  { pattern: /^\/ping$/, maxAge: 60 },
  // The brand table: which companies have a tokenized stock at all.
  { pattern: /^\/rwas\/list$/, maxAge: 6 * 3600 },
  { pattern: /^\/rwas\/markets$/, maxAge: 300 },
  // Which token for this company, and whether its price is fair right now.
  { pattern: new RegExp(`^/rwas/${ID}$`), maxAge: 30 },
  { pattern: new RegExp(`^/rwas/${ID}/tickers$`), maxAge: 60 },
  { pattern: /^\/derivatives\/underlyings$/, maxAge: 30 },
  // What the habit has been worth.
  { pattern: new RegExp(`^/rwas/${ID}/market_chart$`), maxAge: 900 },
  // Whether the pool is healthy enough.
  { pattern: new RegExp(`^/onchain/networks/solana/tokens/${ADDRESS}/pools$`), maxAge: 60 },
  { pattern: new RegExp(`^/onchain/simple/networks/solana/token_price/${ADDRESS}(,${ADDRESS}){0,29}$`), maxAge: 30 },
  // Whether a sweep is worth a transaction (the price of SOL).
  { pattern: /^\/simple\/price$/, maxAge: 30 },
  // What the user holds, and the payments their wallet made onchain.
  { pattern: new RegExp(`^/onchain/wallets/${ADDRESS}/balances$`), maxAge: 15 },
  { pattern: new RegExp(`^/onchain/networks/solana/wallets/${ADDRESS}/transfers$`), maxAge: 15 },
]

/**
 * Answers one request from the app.
 *
 * The Coingecko path comes from the `p` query parameter (how the rewrite in vercel.json passes it)
 * or from the request path after `/v1`. Everything else in the query string is forwarded.
 */
export async function handle(request, env = process.env, fetchUpstream = fetch) {
  if (request.method !== 'GET') return json(405, { error: 'Only GET is allowed.' }, { allow: 'GET' })

  const url = new URL(request.url)
  const path = coingeckoPath(url)
  const route = path === null ? undefined : ROUTES.find((r) => r.pattern.test(path))
  if (!route) return json(404, { error: 'Crumbs does not use this Coingecko route.' })

  const key = env.COINGECKO_API_KEY
  if (!key) return json(500, { error: 'The proxy has no Coingecko key configured.' })
  const plan = PLANS[env.COINGECKO_PLAN] ?? PLANS.pro

  const target = new URL(plan.base + path)
  for (const [name, value] of url.searchParams) {
    // `p` is ours. Anything that looks like a key is dropped, so a caller cannot swap in another.
    if (name === 'p' || /api[_-]?key/i.test(name)) continue
    target.searchParams.append(name, value)
  }

  let upstream
  let body
  try {
    upstream = await fetchUpstream(target, {
      headers: { accept: 'application/json', [plan.header]: key },
      signal: AbortSignal.timeout(UPSTREAM_TIMEOUT_MS),
    })
    body = await upstream.text()
  } catch {
    return json(502, { error: 'Coingecko did not answer.' })
  }

  // Coingecko has no reason to echo the key, but if it ever did it must not travel on to the app.
  const safeBody = body.split(key).join('[redacted]')
  const headers = {
    'content-type': upstream.headers.get('content-type') ?? 'application/json; charset=utf-8',
    'cache-control': upstream.ok
      ? `public, max-age=${Math.min(route.maxAge, 60)}, s-maxage=${route.maxAge}, stale-while-revalidate=${route.maxAge * 2}`
      : 'no-store',
  }
  const retryAfter = upstream.headers.get('retry-after')
  if (retryAfter) headers['retry-after'] = retryAfter
  return new Response(safeBody, { status: upstream.status, headers })
}

function coingeckoPath(url) {
  const fromQuery = url.searchParams.getAll('p')
  if (fromQuery.length > 0) return '/' + fromQuery.join('/').replace(/^\/+/, '')
  const fromPath = url.pathname.match(/^\/v1(\/.*)$/)
  return fromPath ? fromPath[1] : null
}

function json(status, value, extraHeaders = {}) {
  return new Response(JSON.stringify(value), {
    status,
    headers: { 'content-type': 'application/json; charset=utf-8', 'cache-control': 'no-store', ...extraHeaders },
  })
}
