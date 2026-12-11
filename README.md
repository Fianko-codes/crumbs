# Crumbs

Round-ups in the company you just paid.

Google Play charges you $7.49, so 51¢ is set aside for Alphabet. Lunch at McDonald's, 70¢ for
McDonald's. A corner shop with no listed company, 75¢ for an S&P 500 jar. When the crumbs are worth
buying, one signature in your Solana wallet sweeps them into tokenized stock.

Crumbs is a native Android app for the Solana Seeker, built for the Seeker Mobile Apps track of the
Long Tail hackathon (Coingecko API x Superteam). It only makes sense on a phone: the trigger is the
payment notification in the shade, the sweep is one tap in the wallet, and the result sits on the
home screen as a widget.

**This build uses practice tokens on Solana devnet. Nothing is spent and no real stock token is
bought.** Every price and every decision on the sweep receipt is live mainnet data.

Data by Coingecko API.

| A payment becomes a crumb | The sweep receipt | The shelf | The widget |
|---|---|---|---|
| ![A crumb](docs/screens/1-crumb.png) | ![The sweep receipt](docs/screens/2-sweep.png) | ![The shelf](docs/screens/4-shelf.png) | ![The widget](docs/screens/5-widget.png) |

More in `docs/screens`: [the receipt after signing](docs/screens/3-swept.png) and
[the 90-day replay](docs/screens/6-replay.png).

A sweep signed in the Fake Wallet on 11 Dec 2026, with the wallet at 0 SOL and Crumbs paying the fee:
[Rsnv5S…zf6B on Solana Explorer](https://explorer.solana.com/tx/Rsnv5SVkzoArqrwgb2YuCFmGKKTekoaqFd5H5TEAwGbgHVPyxPCj1ymQ7WrhaYjAFutCo349KuE9t5nieS5zf6B?cluster=devnet).

## Try it

**[Download the APK (crumbs-1.0.apk)](https://github.com/Fianko-codes/crumbs/releases/download/v1.0/crumbs-1.0.apk)**, from the [v1.0 release](https://github.com/Fianko-codes/crumbs/releases/tag/v1.0).

1. Install the APK on a Seeker, or any phone or emulator with Android 8 or later.
2. Have a wallet that speaks Mobile Wallet Adapter. The Seeker's own wallet works. On an emulator,
   install the Fake Wallet from the
   [mobile-wallet-adapter](https://github.com/solana-mobile/mobile-wallet-adapter) repository.
3. Open Crumbs and press **Simulate a payment**. It posts a real notification on the phone. Three
   practice payments are on the keys: Google Play, McDonald's and a corner shop.
4. Press **Sweep these crumbs**. The receipt checks today's prices and prints what each crumb buys and why.
5. Press **Sign in wallet** and approve. Your wallet signs and pays nothing.
6. Press **See the shelf**. From there you can add the home-screen widget and open the transaction
   on Solana Explorer.
7. Back on the first receipt, **Replay the last 90 days** shows what these crumbs would have come to
   as a weekly habit.

You do not need notification access to try it. Without it, Simulate hands the same text straight to
the parser, and the receipt says which path ran. To let Crumbs hear payments from other apps, follow
the steps printed on the receipt. After a browser install Android adds a detour, which
[docs/restricted-settings.md](docs/restricted-settings.md) records step by step.

## How Coingecko API is used

Coingecko decides everything on the sweep receipt. The app calls it through the proxy in `proxy/`,
which holds the key. No key is in the app or in this repository.

| What Crumbs needs to know | Endpoint | Where |
|---|---|---|
| Which companies have a tokenized stock on Solana | `/rwas/list`, `/rwas/{id}?tokens=true` | `tools/brand_table.py` builds the bundled brand table from the live list |
| Every issuer's token for one company, and the price across them all | `/rwas/{id}?tokens=true&tokenized_market_data=true` | `market/ProxyMarket.kt` |
| The price of the share itself | `/derivatives/underlyings?underlying_type=rwa&rwa_ids=` | `market/ProxyMarket.kt` |
| How deep each token's pool is, whether it traded today, and its price there | `/onchain/networks/solana/tokens/{mint}/pools` | `market/ProxyMarket.kt` |
| What a token account costs in dollars | `/simple/price?ids=solana` | `market/ProxyMarket.kt` |
| 90 days of prices for the replay | `/rwas/{id}/market_chart?days=90` | `market/ProxyMarket.kt`, `replay/Replay.kt` |

For each company with crumbs, `sweep/Sweep.kt` makes these decisions and the receipt prints each one:

1. **Token.** Of the issuers' tokens with a healthy pool, the one priced closest to the share.
2. **Pool.** The pool must hold $50,000 and have traded in the last 24 hours. A company with no
   such pool has its crumbs moved to the S&P 500 jar.
3. **Fair.** The token must be within 1.5% of the share price. If not, the crumbs are held back,
   and the receipt says whether the US market was shut at the time.
4. **Size.** The crumbs must be worth three times what a new token account costs, at today's SOL price.
5. **Verdict.** Buy, held back, or moved to the jar, with the reason in a sentence.

The shelf prices each holding at the real token's deepest pool, and the widget shows the total.

## How Solana Mobile is used

- The project started from Solana Mobile's `kotlin-compose-minimal` template.
- **Seeker Connect SDK and Mobile Wallet Adapter** (`MainViewModel.kt`): connect on `solana:devnet`,
  restore the cached authorization on launch, sign a message, and sign the sweep transaction with
  `signTransactions`.
- **The sweep is one transaction and one signature.** The proxy builds it: for each company it opens
  the user's token account and mints the practice tokens, and a memo lists what was swept with the
  user as its signer. Crumbs' own devnet key is the fee payer, so a wallet with no funds completes
  the whole loop. The proxy sends only transactions it built.
- **Non-custodial.** The phone holds no key. The proxy's key is devnet-only and can mint practice
  tokens, nothing else.
- **The shelf is read back from the wallet** on devnet, so it is right after a reinstall.
- **Phone-only parts**: a `NotificationListenerService` that hears payments, parsing on the device,
  and a home-screen widget.
- The app's wallet identity is the proxy's domain, which serves Digital Asset Links for the release
  certificate (`proxy/lib/assetlinks.json`).

## What is real and what is practice

| Real | Practice |
|---|---|
| The notification listener and the parser | The three payments on the keys are samples |
| Every price, pool and decision on the sweep receipt (live mainnet data) | The tokens minted are practice tokens on devnet, worth nothing |
| The wallet connection and the signature | Crumbs pays the devnet fees |
| The transaction, which you can open on Solana Explorer | No swap happens on mainnet |

## Privacy

Notifications are read and matched on the phone against the bundled brand table. Nothing about a
purchase is sent anywhere. The app sends only token ids and mints to the proxy to get prices, and
your wallet address to devnet to read the shelf.

## Build it yourself

The app needs JDK 17 and the Android SDK.

    ./gradlew :app:testDebugUnitTest      # unit tests
    ./gradlew :app:assembleDebug          # debug APK in app/build/outputs/apk/debug

The app talks to the deployed proxy at the address in `PROXY_BASE`
(`app/src/main/java/com/crumbs/market/ProxyMarket.kt`). To run your own:

    cd proxy
    npm install
    npm test                              # needs no key and no network
    cp .env.example .env.local            # then fill in your own values
    vercel deploy --prod

`proxy/.env.example` lists the three settings: your Coingecko key, the plan, and a devnet-only
keypair funded from the [devnet faucet](https://faucet.solana.com). `proxy/README.md` has the routes.

To rebuild the brand table from Coingecko's current list:

    python3 tools/brand_table.py

A signed release needs your own keystore. Its path and passwords come from Gradle properties or the
environment (`crumbsKeystorePath` and the others at the top of `app/build.gradle.kts`), never from a
file in the tree.

## Layout

| Path | What is there |
|---|---|
| `app/src/main/java/com/crumbs/payments` | Listener, parser, brand table, the ledger |
| `app/src/main/java/com/crumbs/sweep` | The sweep rules and the US market clock |
| `app/src/main/java/com/crumbs/market` | The proxy clients: prices and practice tokens |
| `app/src/main/java/com/crumbs/shelf`, `replay`, `widget` | Shelf, replay and the home-screen widget |
| `app/src/main/java/com/crumbs/ui` | The receipts |
| `proxy` | The serverless proxy: Coingecko routes and practice tokens |
| `tools` | The brand table generator and its list of companies |
| `docs` | Screenshots, the restricted-settings record, the video script |

## Limits

- Practice tokens only. Swapping on mainnet is not built.
- The proxy's devnet key is funded by hand from the faucet. If it runs dry, the receipt says so and
  nothing is sent. The practice routes have no rate limit.
- The market clock knows weekdays and New York hours, not US holidays.
- The parser reads dollar amounts and a small set of payment phrasings in English.
- The brand table has 57 companies with a token on Solana, checked on the date the app prints.
- The replay counts no fees and uses Coingecko's price across all of a company's tokens.
- The Fake Wallet still shows "Verification failed" for Crumbs on its consent sheet, although the
  asset links are served. Connecting and signing are not affected. The cause is not found yet.
- Crumbs is not in the Solana dApp Store yet.

## Credits

- Data by Coingecko API.
- Fonts: Caprasimo and IBM Plex Mono, both under the SIL Open Font License (`licenses/`).
- Built on Solana Mobile's Kotlin Compose template and Seeker Connect SDK.
