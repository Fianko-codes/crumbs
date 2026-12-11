// Practice tokens on Solana devnet.
//
// Crumbs has its own devnet key. It creates one practice mint per company, pays every fee and
// every token-account rent, and mints the practice tokens a sweep buys. The user's wallet signs
// the sweep (it is a signer of the memo that lists what was swept) but never pays, so a wallet
// with no funds completes the whole loop. Nothing here can touch mainnet: the endpoint is fixed.

import {
  Connection,
  Keypair,
  PublicKey,
  SystemProgram,
  Transaction,
  TransactionInstruction,
} from '@solana/web3.js'
import {
  MINT_SIZE,
  TOKEN_PROGRAM_ID,
  createAssociatedTokenAccountIdempotentInstruction,
  createInitializeMint2Instruction,
  createMintToInstruction,
  getAssociatedTokenAddressSync,
} from '@solana/spl-token'

import tickers from './tickers.json' with { type: 'json' }

/** The companies in the app's brand table and the default jar. Written by tools/brand_table.py. */
const TICKERS = new Set(tickers)

export const DEVNET_RPC = 'https://api.devnet.solana.com'
export const DECIMALS = 9
const MEMO_PROGRAM = new PublicKey('MemoSq4gqABAXKb96qnH8TysNcWxMyWCqXgDLGmfcHr')
const MAX_LINES = 6
const MAX_CENTS = 100_000
const MAX_UNITS = 1_000
const MINTS_PER_TRANSACTION = 5

/** A request the caller got wrong. The message is safe to send back. */
export class BadRequest extends Error {}

/** Crumbs' devnet key cannot pay for another sweep. The message is safe to send back. */
export class OutOfFunds extends Error {}

// Enough for a sweep of six new companies: six mints, six token accounts and the fees.
const LOWEST_BALANCE = 25_000_000

export function devnet() {
  return new Connection(DEVNET_RPC, 'confirmed')
}

/** Crumbs' devnet key: fee payer, and mint authority of every practice token. */
export function feePayer(env = process.env) {
  if (!env.CRUMBS_DEVNET_KEY) throw new Error('CRUMBS_DEVNET_KEY is not set')
  return Keypair.fromSecretKey(Uint8Array.from(JSON.parse(env.CRUMBS_DEVNET_KEY)))
}

/** The practice mint for a ticker. Derived from the key and the ticker, so nothing has to be stored. */
export function practiceMint(payer, ticker) {
  return PublicKey.createWithSeed(payer, `crumbs-practice-${ticker}`, TOKEN_PROGRAM_ID)
}

function publicKey(value, name) {
  try {
    return new PublicKey(value)
  } catch {
    throw new BadRequest(`${name} is not a Solana address.`)
  }
}

function checkedLines(lines) {
  if (!Array.isArray(lines) || lines.length === 0 || lines.length > MAX_LINES) {
    throw new BadRequest(`A sweep has between 1 and ${MAX_LINES} lines.`)
  }
  const seen = new Set()
  return lines.map((line) => {
    const ticker = String(line?.ticker ?? '')
    const cents = Number(line?.cents)
    const units = Number(line?.units)
    if (!TICKERS.has(ticker)) throw new BadRequest('A line names a company Crumbs has no practice token for.')
    if (seen.has(ticker)) throw new BadRequest(`${ticker} appears twice.`)
    seen.add(ticker)
    if (!Number.isInteger(cents) || cents < 1 || cents > MAX_CENTS) throw new BadRequest(`${ticker}: cents is out of range.`)
    if (!(units > 0) || units > MAX_UNITS) throw new BadRequest(`${ticker}: units is out of range.`)
    const amount = BigInt(Math.round(units * 10 ** DECIMALS))
    if (amount <= 0n) throw new BadRequest(`${ticker}: the amount is too small to mint.`)
    return { ticker, cents, amount }
  })
}

/** Creates the practice mints that do not exist yet. Crumbs signs and pays; the user is not involved. */
async function ensureMints(connection, payer, mints) {
  const accounts = await connection.getMultipleAccountsInfo(mints.map((m) => m.address))
  const missing = mints.filter((_, i) => accounts[i] === null)
  if (missing.length === 0) return 0
  const rent = await connection.getMinimumBalanceForRentExemption(MINT_SIZE)
  for (let i = 0; i < missing.length; i += MINTS_PER_TRANSACTION) {
    const transaction = new Transaction()
    for (const mint of missing.slice(i, i + MINTS_PER_TRANSACTION)) {
      transaction.add(
        SystemProgram.createAccountWithSeed({
          fromPubkey: payer.publicKey,
          basePubkey: payer.publicKey,
          seed: `crumbs-practice-${mint.ticker}`,
          newAccountPubkey: mint.address,
          lamports: rent,
          space: MINT_SIZE,
          programId: TOKEN_PROGRAM_ID,
        }),
        createInitializeMint2Instruction(mint.address, DECIMALS, payer.publicKey, null),
      )
    }
    const latest = await connection.getLatestBlockhash()
    transaction.feePayer = payer.publicKey
    transaction.recentBlockhash = latest.blockhash
    transaction.sign(payer)
    const signature = await connection.sendRawTransaction(transaction.serialize())
    const result = await connection.confirmTransaction({ signature, ...latest }, 'confirmed')
    if (result.value.err) throw new Error('Creating practice mints failed: ' + JSON.stringify(result.value.err))
  }
  return missing.length
}

/**
 * Builds the sweep transaction for the wallet to sign.
 *
 * For each line it opens the user's token account if needed and mints the practice tokens into it.
 * A memo lists what was swept and names the user as a signer, which is what their wallet signs.
 * Crumbs has already signed as fee payer and mint authority.
 */
export async function buildSweep({ owner, lines }, { connection, payer }) {
  const user = publicKey(owner, 'owner')
  const checked = checkedLines(lines)
  if ((await connection.getBalance(payer.publicKey)) < LOWEST_BALANCE) {
    throw new OutOfFunds("Crumbs' devnet fee payer has run out of practice SOL, so it cannot pay for this sweep. Nothing was sent.")
  }
  const mints = await Promise.all(
    checked.map(async (line) => ({ ...line, address: await practiceMint(payer.publicKey, line.ticker) })),
  )
  await ensureMints(connection, payer, mints)

  const transaction = new Transaction()
  for (const mint of mints) {
    const account = getAssociatedTokenAddressSync(mint.address, user, true)
    transaction.add(
      createAssociatedTokenAccountIdempotentInstruction(payer.publicKey, account, user, mint.address),
      createMintToInstruction(mint.address, account, payer.publicKey, mint.amount),
    )
  }
  const memo = 'Crumbs practice sweep: ' + checked.map((l) => `${l.ticker} ${l.cents}c`).join(', ')
  transaction.add(
    new TransactionInstruction({
      programId: MEMO_PROGRAM,
      keys: [{ pubkey: user, isSigner: true, isWritable: false }],
      data: Buffer.from(memo, 'utf8'),
    }),
  )

  const latest = await connection.getLatestBlockhash()
  transaction.feePayer = payer.publicKey
  transaction.recentBlockhash = latest.blockhash
  transaction.lastValidBlockHeight = latest.lastValidBlockHeight
  transaction.partialSign(payer)

  return {
    transaction: transaction.serialize({ requireAllSignatures: false }).toString('base64'),
    lastValidBlockHeight: latest.lastValidBlockHeight,
    memo,
    mints: mints.map((m) => ({ ticker: m.ticker, mint: m.address.toBase58() })),
  }
}

/**
 * Sends a sweep the wallet has signed.
 *
 * Only transactions Crumbs built are sent: the fee payer must be Crumbs and every signature must
 * verify, and Crumbs' own signature covers the whole message, so nothing in it can have changed.
 */
export async function sendSweep({ transaction, lastValidBlockHeight }, { connection, payer }) {
  let signed
  try {
    signed = Transaction.from(Buffer.from(String(transaction ?? ''), 'base64'))
  } catch {
    throw new BadRequest('transaction is not a Solana transaction.')
  }
  if (!signed.feePayer?.equals(payer.publicKey)) throw new BadRequest('This transaction was not built by Crumbs.')
  if (!signed.verifySignatures(true)) throw new BadRequest('A signature is missing or wrong.')

  const signature = await connection.sendRawTransaction(signed.serialize())
  const height = Number.isInteger(lastValidBlockHeight)
    ? lastValidBlockHeight
    : (await connection.getLatestBlockhash()).lastValidBlockHeight
  const result = await connection.confirmTransaction(
    { signature, blockhash: signed.recentBlockhash, lastValidBlockHeight: height },
    'confirmed',
  )
  if (result.value.err) throw new Error('The sweep failed on devnet: ' + JSON.stringify(result.value.err))
  return { signature }
}

/** The practice tokens a wallet holds, for the tickers asked about. */
export async function shelf({ owner, tickers }, { connection, payer }) {
  const user = publicKey(owner, 'owner')
  const wanted = [...new Set(String(tickers ?? '').split(',').filter((t) => TICKERS.has(t)))]
  const byMint = new Map()
  for (const ticker of wanted) byMint.set((await practiceMint(payer.publicKey, ticker)).toBase58(), ticker)

  const accounts = await connection.getParsedTokenAccountsByOwner(user, { programId: TOKEN_PROGRAM_ID })
  const holdings = []
  for (const { account } of accounts.value) {
    const info = account.data.parsed.info
    const ticker = byMint.get(info.mint)
    if (!ticker || info.tokenAmount.amount === '0') continue
    holdings.push({ ticker, mint: info.mint, units: info.tokenAmount.uiAmountString })
  }
  return { owner: user.toBase58(), holdings }
}

/** Who pays, and whether it can still pay. */
export async function status({ connection, payer }) {
  const lamports = await connection.getBalance(payer.publicKey)
  return { network: 'devnet', feePayer: payer.publicKey.toBase58(), sol: lamports / 1e9 }
}
