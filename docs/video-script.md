# Crumbs: three-minute video

Target length 2:50. Record the phone screen (a Seeker, or the emulator with the Fake Wallet) with a
voice-over. Before recording: fresh install, notification access on, wallet not yet connected, no
crumbs, the widget already on the home screen. Check that the proxy's fee payer has devnet SOL at
`https://crumbs-proxy.vercel.app/v1/practice/status`.

Say "practice tokens on devnet" out loud once, early. Every screen also shows the stamp.

| Time | On screen | Say |
|---|---|---|
| 0:00 | Home screen with the Crumbs widget showing $0.00. | "Every payment you make ends in spare change. Crumbs puts that change into the company you just paid." |
| 0:10 | Open Crumbs. The empty receipt. Tap **Connect with Seeker**, approve in the wallet. | "It's a native Android app for the Solana Seeker. I connect my wallet with Mobile Wallet Adapter. This build runs on devnet with practice tokens, so nothing is spent." |
| 0:25 | Tap **Simulate a payment** with Google Play selected. The notification drops down, the receipt prints "51¢ for Alphabet". | "A payment notification arrives. Crumbs hears it on the phone, reads $7.49 to Google Play, and sets aside 51 cents for Alphabet. The notification never leaves the phone." |
| 0:42 | Select McDonald's, simulate. Then Corner shop, simulate. Scroll to "CRUMBS SO FAR $1.96". | "Lunch at McDonald's, 70 cents for McDonald's. A corner shop isn't a listed company, so its 75 cents goes to my S&P 500 jar." |
| 0:58 | Point at the line "PATH: NOTIFICATION LISTENER". | "The receipt always says how it heard the payment. Without notification access it still works, straight through the parser." |
| 1:05 | Tap **Sweep these crumbs**. The sweep receipt prints. | "Now the sweep. This is where Coingecko decides everything, live." |
| 1:12 | Scroll slowly through one company block: TOKEN, POOL, FAIR, SIZE. | "For each company: which issuer's token is closest to the real share price, whether its pool is deep enough and traded today, how far the token sits from the share, and whether the crumbs are worth more than the cost of a token account." |
| 1:32 | Stop on the HELD BACK block. | "McDonald's is held back. Its token is trading more than one and a half percent above the share, so those crumbs wait for a fair price." |
| 1:42 | Stop on a BUY block, then the totals and the rules line. | "Alphabet and the jar pass every check. The rules are printed at the bottom, with today's minimum." |
| 1:52 | Tap **Sign in wallet**. The wallet sheet opens. Approve. The receipt prints SWEPT and the transaction. | "One signature. Crumbs' own fee payer covers the fee, so my wallet pays nothing. That's a real transaction on devnet." |
| 2:07 | Tap **See it on Solana Explorer** for two seconds, come back. Tap **See the shelf**. | "And here's the shelf, read back from my wallet: fractions of the companies I actually pay, priced today by Coingecko." |
| 2:20 | Press home. The widget now shows the crumbs waiting and the shelf's worth with its monograms. | "It lives on my home screen." |
| 2:27 | Back in the app, tap **Replay the last 90 days**. The chart draws. | "Last, the replay. The same crumbs every week for the last 90 days, each bought at that day's price. It's a look back, not a forecast." |
| 2:40 | Scroll to "DATA BY COINGECKO API". | "Prices, pools and history are all Coingecko API, through a small proxy, so no key is in the app." |
| 2:47 | The first receipt, "* * * KEEP THE CHANGE * * *". | "Crumbs. Keep the change." |

## If something goes differently on the day

- **Nothing is held back.** Prices move. If every company passes, say "today everything passes" at
  1:32 and move on. Outside US market hours the gap is usually wider and a hold is more likely.
- **A company moves to the jar.** That is the thin-pool rule. Say "this company's pool is too thin,
  so its crumbs go to the jar instead".
- **The sweep says the fee payer is out of practice SOL.** Fund the address shown by the status
  route from https://faucet.solana.com and try again.
