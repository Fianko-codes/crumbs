# Crumbs proxy

The Crumbs app never talks to Coingecko directly and never holds the API key. It calls this small
serverless function, which adds the key and passes on only the routes Crumbs uses.

Data by Coingecko API.

## What it does

- `GET /v1/<coingecko path>?<query>` is forwarded to Coingecko with the key in a header.
- Only the routes in `lib/proxy.mjs` are let through. Anything else is a 404 and Coingecko is not called.
- A key in the query string is dropped, and the key is stripped from anything sent back.
- Good answers are cached at the edge (15 seconds for a wallet, 6 hours for the list of tokenized
  assets). Errors are never cached.

## Practice tokens

The same deployment makes the practice tokens the app sweeps into, on Solana devnet only.

- `POST /v1/practice/sweep` with `{owner, lines: [{ticker, cents, units}]}` returns a transaction that
  mints practice tokens to `owner`. The proxy's devnet key has already signed it as fee payer and mint
  authority. The owner's wallet signs it too, as the signer of a memo that lists what was swept.
- `POST /v1/practice/send` with `{transaction}` sends that transaction once the wallet has signed it.
  Anything the proxy did not build is refused.
- `GET /v1/practice/shelf?owner=&tickers=` lists the practice tokens a wallet holds.
- `GET /v1/practice/status` shows the fee payer's address and devnet balance.

There is one practice mint per company, derived from the key and the ticker, so nothing is stored.
Only the tickers in `lib/tickers.json` (the app's brand table) are accepted. There is no rate limit:
the key holds devnet SOL only, and when it runs out the app says so.

`public/.well-known/assetlinks.json` ties this domain to the app's signing certificate, so a wallet
can verify the name on its consent sheet.

## Settings

Set these in the host's environment. Never commit them. `.env.example` lists them.

| Name | Value |
|---|---|
| `COINGECKO_API_KEY` | The key. |
| `COINGECKO_PLAN` | `pro` (default: `pro-api.coingecko.com`) or `demo` (`api.coingecko.com`). |
| `CRUMBS_DEVNET_KEY` | A devnet-only keypair as a JSON array. Pays fees and mints practice tokens. |

## Test

    npm test

The tests use a stand-in for Coingecko, so they need no key and no network.
