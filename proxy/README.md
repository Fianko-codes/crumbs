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

## Settings

Set these in the host's environment. Never commit them.

| Name | Value |
|---|---|
| `COINGECKO_API_KEY` | The key. |
| `COINGECKO_PLAN` | `pro` (default: `pro-api.coingecko.com`) or `demo` (`api.coingecko.com`). |

## Test

    npm test

The tests use a stand-in for Coingecko, so they need no key and no network.
