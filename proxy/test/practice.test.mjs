import assert from 'node:assert/strict'
import { test } from 'node:test'
import { Keypair, PublicKey, Transaction } from '@solana/web3.js'
import { TOKEN_PROGRAM_ID, getAssociatedTokenAddressSync } from '@solana/spl-token'
import { BadRequest, OutOfFunds, buildSweep, practiceMint, sendSweep, shelf } from '../lib/practice.mjs'

const payer = Keypair.generate()
const user = Keypair.generate()
const BLOCKHASH = 'GfVcyD4kkTrj4bKc7WA9sZCin9JDbdT4Zkd3EittNR1W'

/** A stand-in for devnet that records what it was sent. */
function fakeDevnet({ existingMints = [], tokenAccounts = [], balance = 2_000_000_000 } = {}) {
  const sent = []
  return {
    sent,
    getMultipleAccountsInfo: async (keys) => keys.map((k) => (existingMints.includes(k.toBase58()) ? { lamports: 1 } : null)),
    getMinimumBalanceForRentExemption: async () => 1_461_600,
    getBalance: async () => balance,
    getLatestBlockhash: async () => ({ blockhash: BLOCKHASH, lastValidBlockHeight: 1000 }),
    sendRawTransaction: async (raw) => {
      sent.push(Transaction.from(raw))
      return 'sig' + sent.length
    },
    confirmTransaction: async () => ({ value: { err: null } }),
    getParsedTokenAccountsByOwner: async () => ({ value: tokenAccounts }),
  }
}

const lines = [
  { ticker: 'GOOGL', cents: 51, units: 0.001909 },
  { ticker: 'SPY', cents: 75, units: 0.001066 },
]

async function mintsFor(...tickers) {
  return Promise.all(tickers.map(async (t) => (await practiceMint(payer.publicKey, t)).toBase58()))
}

test('the sweep mints each line into the user and only the user still has to sign', async () => {
  const connection = fakeDevnet({ existingMints: await mintsFor('GOOGL', 'SPY') })
  const built = await buildSweep({ owner: user.publicKey.toBase58(), lines }, { connection, payer })
  const transaction = Transaction.from(Buffer.from(built.transaction, 'base64'))

  assert.equal(connection.sent.length, 0) // both mints exist, so nothing was sent on the user's behalf
  assert.ok(transaction.feePayer.equals(payer.publicKey))
  assert.equal(transaction.instructions.length, 5) // two lines of (open account, mint) and the memo
  assert.equal(built.memo, 'Crumbs practice sweep: GOOGL 51c, SPY 75c')

  const bySigner = Object.fromEntries(transaction.signatures.map((s) => [s.publicKey.toBase58(), s.signature]))
  assert.ok(bySigner[payer.publicKey.toBase58()], 'Crumbs has signed')
  assert.equal(bySigner[user.publicKey.toBase58()], null, 'the user has not signed yet')

  const googl = new PublicKey(built.mints[0].mint)
  const mintTo = transaction.instructions[1]
  assert.ok(mintTo.programId.equals(TOKEN_PROGRAM_ID))
  assert.ok(mintTo.keys[1].pubkey.equals(getAssociatedTokenAddressSync(googl, user.publicKey)))
  assert.equal(mintTo.data.readBigUInt64LE(1), 1_909_000n) // 0.001909 at nine decimals

  assert.ok(transaction.serialize({ requireAllSignatures: false }).length < 1232)
})

test('mints that do not exist yet are created by Crumbs first', async () => {
  const connection = fakeDevnet({ existingMints: await mintsFor('GOOGL') })
  await buildSweep({ owner: user.publicKey.toBase58(), lines }, { connection, payer })

  assert.equal(connection.sent.length, 1)
  const created = connection.sent[0]
  assert.equal(created.instructions.length, 2) // create the account, make it a mint
  assert.ok(created.verifySignatures(true))
  assert.ok(created.instructions[0].keys[1].pubkey.equals(await practiceMint(payer.publicKey, 'SPY')))
})

test('a signed sweep is sent, and anything else is refused', async () => {
  const connection = fakeDevnet({ existingMints: await mintsFor('GOOGL', 'SPY') })
  const context = { connection, payer }
  const built = await buildSweep({ owner: user.publicKey.toBase58(), lines }, context)

  await assert.rejects(sendSweep(built, context), BadRequest) // the user has not signed

  const transaction = Transaction.from(Buffer.from(built.transaction, 'base64'))
  transaction.partialSign(user)
  const signed = transaction.serialize().toString('base64')
  assert.deepEqual(await sendSweep({ transaction: signed, lastValidBlockHeight: 1000 }, context), { signature: 'sig1' })

  const foreign = new Transaction({ feePayer: user.publicKey, recentBlockhash: BLOCKHASH })
  foreign.add(transaction.instructions[4])
  foreign.sign(user)
  await assert.rejects(sendSweep({ transaction: foreign.serialize().toString('base64') }, context), /not built by Crumbs/)
  await assert.rejects(sendSweep({ transaction: 'not base64 at all' }, context), BadRequest)
})

test('an empty fee payer says so before anything is built', async () => {
  const connection = fakeDevnet({ balance: 1_000_000 })
  await assert.rejects(buildSweep({ owner: user.publicKey.toBase58(), lines }, { connection, payer }), OutOfFunds)
  assert.equal(connection.sent.length, 0)
})

test('bad requests are named', async () => {
  const context = { connection: fakeDevnet(), payer }
  const owner = user.publicKey.toBase58()
  const bad = [
    [{ owner: 'nobody', lines }, /owner is not a Solana address/],
    [{ owner, lines: [] }, /between 1 and 6 lines/],
    [{ owner, lines: [{ ticker: 'googl', cents: 51, units: 0.001 }] }, /no practice token for/],
    [{ owner, lines: [{ ticker: 'ZZZZ', cents: 51, units: 0.001 }] }, /no practice token for/],
    [{ owner, lines: [lines[0], lines[0]] }, /appears twice/],
    [{ owner, lines: [{ ticker: 'GOOGL', cents: 0, units: 0.001 }] }, /cents is out of range/],
    [{ owner, lines: [{ ticker: 'GOOGL', cents: 51, units: 5000 }] }, /units is out of range/],
    [{ owner, lines: [{ ticker: 'GOOGL', cents: 51, units: 1e-12 }] }, /too small to mint/],
  ]
  for (const [request, message] of bad) await assert.rejects(buildSweep(request, context), message)
})

test('the shelf lists the practice tokens a wallet holds and nothing else', async () => {
  const [googl] = await mintsFor('GOOGL')
  const account = (mint, amount, uiAmountString) => ({ account: { data: { parsed: { info: { mint, tokenAmount: { amount, uiAmountString } } } } } })
  const connection = fakeDevnet({
    tokenAccounts: [account(googl, '1909000', '0.001909'), account(Keypair.generate().publicKey.toBase58(), '5', '5'), account((await mintsFor('SPY'))[0], '0', '0')],
  })
  const result = await shelf({ owner: user.publicKey.toBase58(), tickers: 'GOOGL,SPY,bad ticker' }, { connection, payer })

  assert.deepEqual(result.holdings, [{ ticker: 'GOOGL', mint: googl, units: '0.001909' }])
})
