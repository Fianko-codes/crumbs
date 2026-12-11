import { BadRequest, OutOfFunds, buildSweep, devnet, feePayer, sendSweep, shelf, status } from '../lib/practice.mjs'

// GET  /v1/practice/status              who pays the devnet fees, and its balance
// GET  /v1/practice/shelf?owner=&tickers=   the practice tokens a wallet holds
// POST /v1/practice/sweep  {owner, lines}   a sweep transaction for the wallet to sign
// POST /v1/practice/send   {transaction}    send the signed sweep

function reply(status, value) {
  return new Response(JSON.stringify(value), {
    status,
    headers: { 'content-type': 'application/json; charset=utf-8', 'cache-control': 'no-store' },
  })
}

async function run(request, actions) {
  const url = new URL(request.url)
  const action = url.searchParams.get('action') ?? url.pathname.split('/').pop()
  const handler = actions[action]
  if (!handler) return reply(404, { error: 'Crumbs has no such practice route.' })
  try {
    return reply(200, await handler(url, { connection: devnet(), payer: feePayer() }))
  } catch (error) {
    if (error instanceof BadRequest) return reply(400, { error: error.message })
    if (error instanceof OutOfFunds) return reply(503, { error: error.message })
    console.error(error)
    return reply(502, { error: 'Devnet did not accept that. Try again in a moment.' })
  }
}

export function GET(request) {
  return run(request, {
    status: (_url, context) => status(context),
    shelf: (url, context) =>
      shelf({ owner: url.searchParams.get('owner'), tickers: url.searchParams.get('tickers') }, context),
  })
}

export async function POST(request) {
  let body
  try {
    body = await request.json()
  } catch {
    return reply(400, { error: 'The body is not JSON.' })
  }
  return run(request, {
    sweep: (_url, context) => buildSweep(body, context),
    send: (_url, context) => sendSweep(body, context),
  })
}
