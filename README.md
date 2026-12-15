# Crumbs

Round-ups in the company you just paid.

**[Watch the demo video (2:28)](https://youtu.be/Ig9KSnuqu4Q)**

| A payment becomes a crumb | The sweep receipt | The shelf | The widget |
|---|---|---|---|
| ![A crumb](docs/screens/1-crumb.png) | ![The sweep receipt](docs/screens/2-sweep.png) | ![The shelf](docs/screens/4-shelf.png) | ![The widget](docs/screens/5-widget.png) |

Google Play charges you $7.49, and 51¢ gets set aside for Alphabet. Lunch at McDonald's puts 70¢
toward McDonald's. The corner shop isn't a listed company, so its 75¢ goes into an S&P 500 jar.
When the crumbs are worth buying, you sign once in your Solana wallet and they're swept into
tokenized stock.

I built Crumbs for the Seeker Mobile Apps track of the Long Tail hackathon (Coingecko API x
Superteam). It's a native Android app for the Solana Seeker, and it has to be one: it starts from
the payment notification on your phone, the sweep is a single tap in your wallet, and what you hold
sits in a widget on your home screen.

Before you install it, know that this build runs on Solana devnet with practice tokens. Nothing is
spent and no real stock token is bought. The data is real: every price and every decision on the
sweep receipt comes from live mainnet data.

Data by Coingecko API.

There are two more screenshots in `docs/screens`: [the receipt after signing](docs/screens/3-swept.png)
and [the 90-day replay](docs/screens/6-replay.png). And here is a sweep that went through on
11 Dec 2026, signed in the Fake Wallet with 0 SOL in it while Crumbs paid the fee:
[Rsnv5S…zf6B on Solana Explorer](https://explorer.solana.com/tx/Rsnv5SVkzoArqrwgb2YuCFmGKKTekoaqFd5H5TEAwGbgHVPyxPCj1ymQ7WrhaYjAFutCo349KuE9t5nieS5zf6B?cluster=devnet).

## Try it

[Download crumbs-1.0.apk](https://github.com/Fianko-codes/crumbs/releases/download/v1.0/crumbs-1.0.apk)
(it's on the [v1.0 release](https://github.com/Fianko-codes/crumbs/releases/tag/v1.0)).

1. Install it on a Seeker, or on any phone or emulator running Android 8 or later.
2. You need a wallet that speaks Mobile Wallet Adapter. The Seeker's own wallet works. On an
   emulator, install the Fake Wallet from the
   [mobile-wallet-adapter](https://github.com/solana-mobile/mobile-wallet-adapter) repository.
3. Open Crumbs and press **Simulate a payment**. It posts a real notification on the phone. The
   keys hold three practice payments: Google Play, McDonald's and a corner shop.
4. Press **Sweep these crumbs**. The receipt checks today's prices and prints what each crumb buys,
   and why.
5. Press **Sign in wallet** and approve. Your wallet signs but pays nothing.
6. Press **See the shelf**. From there you can add the home-screen widget and open the transaction
   on Solana Explorer.
7. Back on the first receipt, **Replay the last 90 days** shows what these crumbs would have come
   to as a weekly habit.

You can skip notification access. Without it, Simulate hands the same text straight to the parser,
and the receipt tells you which path ran. If you want Crumbs to hear payments from your other apps,
follow the steps printed on the receipt. Android makes this harder for an app installed from a
browser, and I wrote down exactly what happens in
[docs/restricted-settings.md](docs/restricted-settings.md).

## How Coingecko API is used

Coingecko decides everything on the sweep receipt. The app never calls it directly. Requests go
through the small proxy in `proxy/`, which holds the key, so there is no key in the app or in this
repository.

| What Crumbs needs to know | Endpoint | Where |
|---|---|---|
| Which companies have a tokenized stock on Solana | `/rwas/list`, `/rwas/{id}?tokens=true` | `tools/brand_table.py` builds the bundled brand table from the live list |
| Every issuer's token for one company, and the price across them all | `/rwas/{id}?tokens=true&tokenized_market_data=true` | `market/ProxyMarket.kt` |
| The price of the share itself | `/derivatives/underlyings?underlying_type=rwa&rwa_ids=` | `market/ProxyMarket.kt` |
| How deep each token's pool is, whether it traded today, and its price there | `/onchain/networks/solana/tokens/{mint}/pools` | `market/ProxyMarket.kt` |
| What a token account costs in dollars | `/simple/price?ids=solana` | `market/ProxyMarket.kt` |
| 90 days of prices for the replay | `/rwas/{id}/market_chart?days=90` | `market/ProxyMarket.kt`, `replay/Replay.kt` |

`sweep/Sweep.kt` takes those answers and works through each company that has crumbs.

It first picks a token: of the issuers' tokens with a healthy pool, the one priced closest to the
share. A healthy pool holds at least $50,000 and has traded in the last 24 hours. A company without
one has its crumbs moved to the S&P 500 jar.

Then the token has to be within 1.5% of the share price. If it isn't, the crumbs are held back, and
the receipt says whether the US market was shut at the time.

Last, the crumbs have to be worth three times what a new token account costs at today's SOL price.

The receipt prints each of these checks (TOKEN, POOL, FAIR, SIZE) and then the verdict: buy, held
back, or moved to the jar, with the reason in a sentence.

The shelf prices each holding at the real token's deepest pool, and the widget shows the total.

## How Solana Mobile is used

The project started from Solana Mobile's `kotlin-compose-minimal` template. The first commit is from
8 Dec 2026, so everything here was built during the hackathon.

The wallet code is in `MainViewModel.kt` and uses the Seeker Connect SDK over Mobile Wallet Adapter.
It connects on `solana:devnet`, restores the cached authorization on launch, signs a message, and
signs the sweep with `signTransactions`.

A sweep is one transaction and one signature. The proxy builds it: for each company it opens your
token account and mints the practice tokens, and it adds a memo that lists what was swept, with you
as its signer. Crumbs' own devnet key is the fee payer, which is why a wallet with no funds can
finish the whole loop. The proxy only sends transactions it built itself.

Crumbs is non-custodial. The phone holds no key, and the proxy's key is devnet-only: it can mint
practice tokens and nothing else.

The shelf is read back from your wallet on devnet, so it's still right after a reinstall.

The parts that need a phone are the `NotificationListenerService` that hears payments, the parsing
done on the device, and the home-screen widget.

The app's wallet identity is the proxy's domain, which serves Digital Asset Links for the release
certificate (`proxy/lib/assetlinks.json`).

## What's real and what's practice

Real:

- the notification listener and the parser
- every price, pool and decision on the sweep receipt (live mainnet data)
- the wallet connection and the signature
- the transaction, which you can open on Solana Explorer

Practice:

- the three payments on the keys are samples
- the tokens minted are practice tokens on devnet, worth nothing
- Crumbs pays the devnet fees
- no swap happens on mainnet

## Privacy

Notifications are read and matched on your phone, against the bundled brand table. Nothing about a
purchase is sent anywhere. What does leave the phone: token ids and mints, to get prices, and your
wallet address, so the proxy can read your shelf from devnet and build the sweep.

## Build it yourself

You need JDK 17 and the Android SDK.

```
./gradlew :app:testDebugUnitTest      # unit tests
./gradlew :app:assembleDebug          # debug APK lands in app/build/outputs/apk/debug
```

The app talks to my deployed proxy, at the address in `PROXY_BASE`
(`app/src/main/java/com/crumbs/market/ProxyMarket.kt`). To run your own:

```
cd proxy
npm install
npm test                              # needs no key and no network
cp .env.example .env.local            # then fill in your own values
vercel deploy --prod
```

`proxy/.env.example` lists the three settings: your Coingecko key, the plan, and a devnet-only
keypair funded from the [devnet faucet](https://faucet.solana.com). The routes are described in
`proxy/README.md`.

To rebuild the brand table from Coingecko's current list:

```
python3 tools/brand_table.py
```

A signed release needs your own keystore. Its path and passwords come from Gradle properties or the
environment (`crumbsKeystorePath` and the others at the top of `app/build.gradle.kts`), never from a
file in the tree.

## Where things are

```
app/src/main/java/com/crumbs/
  payments/                 listener, parser, brand table, the ledger
  sweep/                    the sweep rules and the US market clock
  market/                   the proxy clients: prices and practice tokens
  shelf/ replay/ widget/    shelf, replay and the home-screen widget
  ui/                       the receipts
proxy/                      the serverless proxy: Coingecko routes and practice tokens
tools/                      the brand table generator and its list of companies
docs/                       screenshots, the restricted-settings record, the video script
```

## What it doesn't do yet

- It only handles practice tokens. Swapping on mainnet isn't built.
- I fund the proxy's devnet key by hand from the faucet. If it runs dry, the receipt says so and
  nothing is sent. The practice routes have no rate limit.
- The market clock knows weekdays and New York hours, but not US holidays.
- The parser reads dollar amounts and a small set of payment phrasings, in English.
- The brand table has 57 companies with a token on Solana. The app prints the date it was checked.
- The replay counts no fees, and it uses Coingecko's price across all of a company's tokens.
- The Fake Wallet shows "Verification failed" for Crumbs on its consent sheet, even though the
  asset links are served. Connecting and signing work regardless. I haven't found the cause.
- Crumbs isn't in the Solana dApp Store yet.

## Credits

Data by Coingecko API. The fonts are Caprasimo and IBM Plex Mono, both under the SIL Open Font
License (see `licenses/`). The app is built on Solana Mobile's Kotlin Compose template and Seeker
Connect SDK.
