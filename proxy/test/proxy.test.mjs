import assert from 'node:assert/strict'
import { test } from 'node:test'
import { handle } from '../lib/proxy.mjs'

const KEY = 'CG-test-key-not-real'
const ENV = { COINGECKO_API_KEY: KEY }
const WALLET = 'Ho5vmods3ZvjAegHJ8mZTnDa1zbp2Rw4HDNy8Ni2bjfU'

/** A stand-in for Coingecko that records what it was asked. */
function upstream(body = '{"ok":true}', init = { status: 200, headers: { 'content-type': 'application/json' } }) {
  const calls = []
  const fetchUpstream = async (url, options) => {
    calls.push({ url: new URL(url), headers: options.headers })
    return new Response(body, init)
  }
  return { calls, fetchUpstream }
}

const get = (pathAndQuery) => new Request('https://proxy.example' + pathAndQuery)

test('forwards an allowed route with the key in a header', async () => {
  const cg = upstream()
  const response = await handle(get('/api/cg?p=rwas/list&include_platform=true'), ENV, cg.fetchUpstream)

  assert.equal(response.status, 200)
  assert.equal(cg.calls.length, 1)
  assert.equal(cg.calls[0].url.href, 'https://pro-api.coingecko.com/api/v3/rwas/list?include_platform=true')
  assert.equal(cg.calls[0].headers['x-cg-pro-api-key'], KEY)
})

test('reads the route from the path when there is no p parameter', async () => {
  const cg = upstream()
  await handle(get('/v1/simple/price?ids=solana&vs_currencies=usd'), ENV, cg.fetchUpstream)

  assert.equal(cg.calls[0].url.href, 'https://pro-api.coingecko.com/api/v3/simple/price?ids=solana&vs_currencies=usd')
})

test('the key never reaches the caller', async () => {
  const cg = upstream(`{"echo":"${KEY}"}`)
  const response = await handle(get('/api/cg?p=rwas/nvidia'), ENV, cg.fetchUpstream)
  const text = await response.text()

  assert.equal(text.includes(KEY), false)
  for (const [, value] of response.headers) assert.equal(value.includes(KEY), false)
  assert.equal(cg.calls[0].url.href.includes(KEY), false)
})

test('a caller cannot pass a key of their own', async () => {
  const cg = upstream()
  await handle(get('/api/cg?p=ping&x_cg_pro_api_key=theirs&x-cg-demo-api-key=theirs'), ENV, cg.fetchUpstream)

  assert.equal(cg.calls[0].url.search, '')
})

test('routes Crumbs does not use are refused without calling Coingecko', async () => {
  const cg = upstream()
  for (const path of ['coins/markets', 'key', 'rwas/nvidia/../../key', 'onchain/wallets/not-an-address/balances', '']) {
    const response = await handle(get('/api/cg?p=' + encodeURIComponent(path)), ENV, cg.fetchUpstream)
    assert.equal(response.status, 404, path)
  }
  assert.equal((await handle(get('/somewhere/else'), ENV, cg.fetchUpstream)).status, 404)
  assert.equal(cg.calls.length, 0)
})

test('wallet and token routes take Solana addresses', async () => {
  const cg = upstream()
  const paths = [
    `onchain/wallets/${WALLET}/balances`,
    `onchain/networks/solana/wallets/${WALLET}/transfers`,
    `onchain/networks/solana/tokens/${WALLET}/pools`,
    `onchain/simple/networks/solana/token_price/${WALLET},${WALLET}`,
  ]
  for (const path of paths) {
    assert.equal((await handle(get('/api/cg?p=' + path), ENV, cg.fetchUpstream)).status, 200, path)
  }
  assert.equal(cg.calls.length, paths.length)
})

test('only GET is allowed', async () => {
  const cg = upstream()
  const response = await handle(new Request('https://proxy.example/api/cg?p=ping', { method: 'POST' }), ENV, cg.fetchUpstream)

  assert.equal(response.status, 405)
  assert.equal(cg.calls.length, 0)
})

test('says so when no key is configured', async () => {
  const cg = upstream()
  const response = await handle(get('/api/cg?p=ping'), {}, cg.fetchUpstream)

  assert.equal(response.status, 500)
  assert.equal(cg.calls.length, 0)
})

test('good answers are cached for as long as the route allows', async () => {
  const cg = upstream()
  const list = await handle(get('/api/cg?p=rwas/list'), ENV, cg.fetchUpstream)
  const price = await handle(get('/api/cg?p=simple/price&ids=solana&vs_currencies=usd'), ENV, cg.fetchUpstream)

  assert.match(list.headers.get('cache-control'), /s-maxage=21600/)
  assert.match(price.headers.get('cache-control'), /s-maxage=30\b/)
})

test('errors from Coingecko are passed on and never cached', async () => {
  const cg = upstream('{"status":{"error_code":429}}', { status: 429, headers: { 'retry-after': '7' } })
  const response = await handle(get('/api/cg?p=rwas/list'), ENV, cg.fetchUpstream)

  assert.equal(response.status, 429)
  assert.equal(response.headers.get('cache-control'), 'no-store')
  assert.equal(response.headers.get('retry-after'), '7')
})

test('answers 502 when Coingecko cannot be reached', async () => {
  const response = await handle(get('/api/cg?p=ping'), ENV, async () => {
    throw new Error('getaddrinfo ENOTFOUND')
  })

  assert.equal(response.status, 502)
  assert.deepEqual(await response.json(), { error: 'Coingecko did not answer.' })
})

test('a demo key uses the public host and its own header', async () => {
  const cg = upstream()
  await handle(get('/api/cg?p=ping'), { ...ENV, COINGECKO_PLAN: 'demo' }, cg.fetchUpstream)

  assert.equal(cg.calls[0].url.href, 'https://api.coingecko.com/api/v3/ping')
  assert.equal(cg.calls[0].headers['x-cg-demo-api-key'], KEY)
})
