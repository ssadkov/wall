# Wall (working name)

> A simple, private wallet for people who know nothing about blockchains.
> Shielded ZEC at the center, a private AI that explains every action in plain words.

Fork of [Unstoppable Wallet (Android)](https://github.com/horizontalsystems/unstoppable-wallet-android) by Horizontal Systems, MIT License. See [`docs/UPSTREAM_README.md`](docs/UPSTREAM_README.md) for the original README. The product name, icon and theme are placeholders and will change.

The [Zerek brand kit](docs/brand/zerek/README.md) contains the logo artwork, palette and typography for the light and dark designs.

Hackathon: Zcash Build Weekend (buildz.cash), Dec 19-20, 2026.
Category: to be chosen at submission (Payments, Finance & Commerce, or Unstoppable Open-Source Challenge).

> **Status:** active hackathon build (Dec 19–20, 2026). Features marked **Implemented** are built in this branch; items in **Roadmap** are planned next steps. See section 7 for exact status.

## 1. Team

- Name: Sergei (ssadkov)
- Role: everything (solo)

## 2. Project Description

**Problem.** Existing multi-chain wallets show chains, tokens, swaps, markets and watchlists. A normal person only wants to know: how much do I have, what is it worth in dollars and tenge, and how do I send or receive money safely.

**Who it is for.** Non-technical users, first of all in Kazakhstan (KZT prices, Kazakh and Russian UI).

**How it works (Implemented so far).**
1. **Simple home screen & 4-tab navigation.** ZEC pinned at the top, balance in USD and KZT (live National Bank of Kazakhstan rate + fallback), simplified 4-tab bar (*Balance*, *Activity*, *AI*, *Settings*), Swap and Markets removed from the main tabs.
2. **Kazakh (`kk`) + Russian (`ru`) + English (`en`) UI.** Kazakh localization and flag added cleanly into `LocaleHelper` and `values-kk/strings.xml`.
3. **Private cross-chain payout via NEAR Intents 1Click (`NearIntentSendPage`).** From *Send → Pay to Another Blockchain* (or from the AI tab), users pay Solana (`USDC`, `SOL`, `USDT`), Base/Optimism/Polygon/BSC (`USDC`), or NEAR (`USDC`) directly from Shielded ZEC using the permissionless `1click.chaindefuser.com/v0` API with live quote preview, local order history, and status polling.
4. **Local AI address check (`AiAssistantScreen`).** Offline format/privacy classification (Zcash Unified vs Sapling vs Transparent, EVM, Solana, NEAR, Bitcoin) + local contacts lookup.
5. **One wallet from a passkey.** Inherited from Unstoppable: a passkey creates a standard 24-word BIP-39 wallet (ZEC, EVM, Solana, NEAR and others share one seed).

### Roadmap (Planned)
1. **AI pre-check & Q&A before sending.** Before signing any transfer or cross-chain payout, the Private AI explains what will happen in plain language (amounts in `$` and `₸`, destination network, privacy impact) and lets the user ask follow-up questions.
2. **Screenshot & image input in Private AI.** Users can attach screenshots (payment requests, QR codes, chat invoices, or unfamiliar dApp screens) directly inside the Private AI chat — like a private ChatGPT inside the wallet — so non-technical users don't have to copy-paste raw hex strings.
3. **On-chain risk & frequency screening.** Explorer/RPC lookups for public chains (address age, tx count, verified contract status, bursty frequency / dust signals).
4. **Private AI billing from Shielded ZEC.** Hackathon MVP provides a free daily allowance (e.g., 10 free AI requests/day per wallet); on the roadmap, extra credits are topped up privately from Shielded ZEC via NEAR Intents without a card or account.

### AI address screening (planned)

When a user pastes or scans an address that is not in their address book:

1. **Detect the chain locally** from the address format (Zcash unified/shielded/transparent, EVM `0x…`, Solana base58, NEAR account, Bitcoin). No network call is needed for this step.
2. **Ask the user to confirm the chain** if the format is ambiguous (for example, an EVM address works on many networks).
3. **Look up public history** on that chain through an explorer or RPC:
   - age of the address and number of transactions;
   - whether it is a contract, and whether the contract is verified;
   - whether this wallet has ever interacted with it (local address book and local transaction history);
   - simple risk signals: very new address, very high or bursty transaction frequency, many tiny incoming transfers, no history at all.
4. **Show a plain-language verdict** with the reasons: "new address, 0 transactions, you have never sent money here" or "known contract, verified, you used it twice".
5. **Never block the user.** The result is a warning, not a decision. The user always has the final say.

Risk scoring starts as transparent rules. A small ML model (for example, logistic regression on transaction-frequency features) is a possible later step, only if there is time and it can be explained honestly.

**What screening cannot do.** Shielded Zcash addresses have no public history by design, so there is nothing to look up. For them the AI can only say "shielded address, history is private" and compare against the local address book. This is a limitation, not a bug, and the UI must say it.

**Relation to NEAR Intents.** NEAR Intents is used for moving value across chains (for example, ZEC to USDC on Solana). It is a transport, not an address-screening service. Unstoppable's swap code already has an `amlPrecheck` hook per provider; whether we can reuse it is still to be checked.

## 3. Zcash Integration

- **How it uses Zcash:** shielded ZEC is the main asset of the home screen. The wallet inherits Unstoppable's Zcash support, built on the Zcash Android SDK (Horizontal Systems' build of the Zodl SDK).
- **Tools and libraries:** Zcash Android wallet SDK (via Unstoppable), direct NEAR Intents 1Click API (`https://1click.chaindefuser.com/v0`, implemented for Shielded ZEC → Solana/EVM/NEAR payouts), ZIP-321 payment requests (planned).
- **What stays private:** shielded balance, shielded transaction history and amounts stay private by Zcash's design.
- **Who can access it:** only the holder of the seed or viewing keys.
- **What does not stay private (be honest):**
  - the AI explainer and the address screening need some input. The default design sends only the minimum (address and chain), never keys, seed or balances.
  - if a cloud or TEE-based AI provider is used, the user must trust that provider's hardware and operator. This is a different trust model from Zcash's cryptography and will be documented in the app.
  - explorer or RPC lookups reveal to that service which address the user asked about.

## 4. Installation

Prerequisites:
- Windows, macOS or Linux
- Android Studio (includes JDK 21 and the Android SDK)
- An Android device (tested on Solana Seeker) or an emulator with Google Play
- About 10 GB of free disk space for Gradle caches

Dependencies are resolved by Gradle. Gradle 9.6.0 is downloaded by the wrapper automatically.

```
git clone https://github.com/ssadkov/wall.git
cd wall
```

## 5. Running the Project

Configuration: none is required for a debug build. The upstream debug build already contains the keys Unstoppable uses for its public builds. For any public release these must be replaced with your own keys.

```
.\gradlew.bat assembleBaseDebug
adb install -r app\build\outputs\apk\base\debug\app-base-debug.apk
```

The first build took about 22 minutes on the author's machine (dependency download). Later builds are faster.

The debug package is `io.horizontalsystems.bankwallet.dev`.

## 6. Testing

1. Open the app and create a wallet with a passkey.
2. Check that the 24-word recovery phrase can be viewed.
3. Check that the Zcash balance screen loads.
4. Planned: paste an unfamiliar address and check the AI verdict.

Notes from real testing:
- On Android devices with several users (found on Solana Seeker), the passkey screen-lock prompt asks for the PIN of the *current* user. If the PIN is rejected, switch to the user whose PIN you know.
- Passkeys need a Google Play system image on an emulator.

## 7. Project Limitations

- Incomplete: AI Q&A and screenshot understanding on Send confirmation, on-chain explorer risk lookups, and ZEC-funded AI billing (hackathon MVP targets 10 free AI requests/day per wallet).
- Known issues: Android only. Brand, icon and theme are placeholders. Swaps in the upstream base screens go through Unstoppable's own backend (USwap); our new cross-chain payout screen talks directly to NEAR Intents 1Click without USwap.
- Note on ZEC refund address: 1Click API currently validates transparent `t1...` refund addresses for ZEC `refundTo`; our client uses the wallet's `t1...` refund address while sending from Shielded ZEC.
- No iOS version: the author has no Mac.

### What was built before the event and what is reused

- Reused (not written by the author): the whole Unstoppable Wallet codebase (wallet core, passkey, Zcash, EVM, Solana, NEAR, WalletConnect, UI). It is MIT licensed, and the license file is kept.
- Built during the event: listed in the commit history after the `morok-dev` branch starts. Before the event, only the repository fork and the first test build were done.
- AI: AI coding tools are used for planning and writing code. The author reviews and explains the code.

## 8. Demo

- Video: to be added
- Application: Android debug APK, built from this repository

## License

MIT, same as upstream. Copyright of the original code belongs to Horizontal Systems. See [`LICENSE`](LICENSE).
