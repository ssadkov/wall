# Zerek

> Private money meets private AI — a non-custodial mobile wallet built around Shielded Zcash, NEAR Intents cross-chain settlement, and verifiable NEAR AI TEE assistance.

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

Fork of [Unstoppable Wallet (Android)](https://github.com/horizontalsystems/unstoppable-wallet-android) by Horizontal Systems (MIT License). See [`docs/UPSTREAM_README.md`](docs/UPSTREAM_README.md) for the upstream documentation and [`docs/brand/zerek/README.md`](docs/brand/zerek/README.md) for the Zerek brand kit, palette, and typography.

---

## 1. Project & Team

- **Project Name:** Zerek (*"smart"* in Kazakh)
- **Event:** Zcash Build Weekend ([buildz.cash](https://buildz.cash)), December 19–20, 2026
- **Entry Options:**
  - **Category I — Payments, Finance & Commerce** (private cross-chain payments, AI-assisted payment flows, KZT pricing)
  - **The Unstoppable Challenge (Unstoppable Open-Source Challenge)** (custom branded Unstoppable fork, privacy features, Kazakhstan localization & KZT integration)
- **Team:**
  - **Sergei (`ssadkov`)** — Solo builder (architecture, Android/Kotlin implementation, NEAR Intents & NEAR AI integration, brand/UI, hardware testing)
- **License:** MIT License (retained from upstream Unstoppable Wallet)

---

## 2. Problem & Solution

### Who It Is For
Everyday, non-technical users — with first-class support for Kazakhstan (**Kazakh `kk`**, **Russian `ru`**, and **English `en`** UI plus live **KZT `₸`** fiat display) — who want to hold and spend money privately without learning chains, bridges, gas tokens, or raw hex addresses.

### The Problem
1. **Crypto UX is overwhelming:** A normal person who receives a wallet address from a designer or friend should not need to figure out whether it is Solana or Base, buy SOL/ETH for gas, or navigate bridges.
2. **Public chains leak financial privacy:** Paying someone from a standard public wallet exposes your entire balance and transaction history on-chain.
3. **Sending to the wrong address is irreversible:** Users routinely lose funds by sending tokens to token-mint contracts, program accounts, or unverified addresses.

### What Works Now (Implemented & Verified on Mainnet Hardware)
1. **Zerek Brand & Simplified 4-Tab Mobile UX:**
   - Custom Zerek brand identity, typography (`Space Grotesk`, `Inter`, `JetBrains Mono`), light/dark themes, and launcher/splash assets.
   - Streamlined 4-tab navigation (*Balance*, *Activity*, *AI Chat*, *Settings*) with **Shielded ZEC** pinned at the top and Markets/Swap clutter removed.
2. **Kazakhstan-Ready Localization & Live KZT Pricing:**
   - Full Kazakh (`values-kk/strings.xml`), Russian (`ru`), and English (`en`) UI (plus synced strings across all 11 app locales).
   - Live USD/KZT exchange rate from the National Bank of Kazakhstan (`KztRateManager`, with safe fallback) displayed across balances, cross-chain quotes, and AI explanations.
3. **Verifiable Private AI Assistant (`NEAR AI` on Hardware TEE):**
   - Full-screen **AI Chat** (`AiAssistantScreen`, persistent session history via `ZerekChatStore`, screenshot/image attachment support via `ZerekImageEncoder`) and floating contextual **`Ask AI` overlay** (`ZerekContextAiOverlay`) mounted across 17 wallet screens (Home, Token Balance, History, Transaction Details, Send, Receive, NEAR Intents, Wallets, Settings).
   - End-to-end encrypted communication with **NEAR AI** running inside hardware-attested **Intel TDX + NVIDIA GPU TEEs** with **Ed25519 enclave signature receipts**.
   - Clickable **`Private mode` badge** opens `ZerekPrivacyProofDialog` showing 4 cryptographic verification checks and a live **`Re-verify TEE`** button.
4. **Live On-Chain Address Inspection & Clarify-Before-Send Guard:**
   - Local offline format classification (`ZerekAddressAnalyzer`) for Zcash (Unified / Sapling / Transparent), Solana, EVM, NEAR, and Bitcoin + saved contacts matching.
   - Live `inspect_solana_address` tool checks Solana Mainnet RPC, `.sol` domains, balances, and recent activity:
     - **Active personal wallet:** summarizes USD + KZT value, top tokens, and recent activity.
     - **Dangerous targets (`token_mint`, `program`, invalid address):** strongly warns NOT to send funds and refuses to generate a send action card.
   - **Clarify-first flow:** when a user pastes an address without specifying token/amount, the AI checks both the recipient wallet and the user's local balance (`get_my_wallet`), asks one short clarifying question (e.g., USDC, USDT, or SOL and amount), and only then renders a prefilled action card.
5. **Bidirectional Private Cross-Chain Settlement (`NEAR Intents 1Click`):**
   - **Pay Other Chain (`NearIntentSendPage`):** Spend directly from **Shielded ZEC** to **Solana (`USDC`, `USDT`, `SOL`)**, **Base / Optimism / Polygon / BSC (`USDC`)**, or **NEAR (`USDC`)** via `https://1click.chaindefuser.com/v0`.
     - Opening from an AI action card (`NearIntentSendPrefill`) automatically selects the right route, fills and validates the recipient address, and converts USD/USDC/USDT/SOL amounts into ZEC.
     - Live quote preview, 4-step settlement tracker, local order history, and block explorer links (Solscan / Blockchair).
   - **Receive as ZEC (`NearIntentReceivePage`):** Receive funds from Solana, Base, Optimism, Polygon, BSC, or NEAR directly into **Shielded ZEC** — the sender pays source-chain gas (user needs 0 SOL/ETH).
     - Asking AI (e.g., *"I want to receive 100 USDC on Base"*) prefills the exact network and amount via `NearIntentReceivePrefill` and **automatically generates the one-time payment address & QR code** on open.

### Main End-to-End Use Cases
- **Private Send (Shielded ZEC → Solana USDC):** User pastes a freelancer's Solana address into AI Chat → AI verifies the address on-chain, sees the user holds Shielded ZEC, asks which token & amount → user replies *"Send $3 in USDC from my ZEC"* → one tap opens prefilled `NearIntentSendPage` (`Solana USDC`, validated address, converted ZEC amount) → **Get Quote** → **Send Privately with ZEC** → USDC arrives on Solana with no on-chain link to the sender's Zcash wallet.
- **Private Receive (Base USDC → Shielded ZEC):** User tells AI *"I want to receive 100 USDC on Base"* → taps **`Receive as ZEC (USDC)`** → `NearIntentReceivePage` opens with `Base USDC` selected, `100` filled, and a scannable one-time Base deposit QR generated automatically.
- **Anti-Scam Protection:** User pastes a Solana token mint (e.g., USDC mint `EPjFWdd5AufqSSqeM2qN1xzybapC8G4wEGGkZwyTDt1v`) → AI identifies `token_mint` on-chain, warns funds would be permanently lost, and does not show a Send card.

---

## 3. Zcash Integration & Privacy Model

- **Why Zcash:** Shielded Zcash serves as the wallet's core private money layer, letting everyday users store savings and make cross-chain payments without publishing their balances or payment history on public blockchains.
- **Network Used:** **Zcash Mainnet** (and Solana / Base / Optimism / Polygon / BSC / NEAR mainnets). Verified with live mainnet transfers on a Solana Seeker Android device.
- **Tools, Libraries & Protocols:**
  - **Zcash Android SDK** (via Unstoppable Wallet's `walletkit-chain-zcash` module) for shielded unified (`u1...`) balances, syncing, and private transactions.
  - **NEAR Intents 1Click API** (`https://1click.chaindefuser.com/v0`) for permissionless cross-chain settlement to/from ZEC.
  - **NEAR AI Private Cloud** (Intel TDX + NVIDIA GPU TEE, E2EE client bundle in `tools/near-ai/` compiled to `walletkit/src/main/assets/`).
  - **Solana Mainnet RPC** + portfolio/domain lookup for on-chain recipient verification.
  - **National Bank of Kazakhstan** public XML rate feed for informational KZT (`₸`) display.

### Honest Trust Boundaries & Privacy Guarantees

| Layer | Guaranteed By | Who Can See What |
| --- | --- | --- |
| **Shielded ZEC balances, amounts & tx graph** | **Zcash cryptography** | Only the holder of the local seed / viewing keys. |
| **Private keys & seed phrase** | **Local Android app (non-custodial)** | Never leave the device; never sent to AI, proxies, or servers. |
| **AI prompts, screenshots & wallet summaries** | **NEAR AI TEE (Intel TDX + NVIDIA GPU, E2EE, Ed25519 receipt)** | Encrypted in transit to the attested enclave; requires trusting NEAR AI TEE hardware/operator (distinct from Zcash's trustless cryptography). |
| **Cross-chain swaps (ZEC ↔ Solana/EVM/NEAR)** | **NEAR Intents 1Click solvers & relayers** | NEAR Intents sees swap quote parameters, destination public address, and amounts; destination recipient does **not** see the sender's Zcash wallet or shielded balance. |
| **Public address screening (`inspect_solana_address`)** | **Solana RPC / portfolio API** | Those endpoints learn which public Solana address was queried. Shielded ZEC addresses have no public history to query by design. |
| **KZT (`₸`) amounts** | **National Bank of Kazakhstan rate feed** | Display-only informational conversion; **not** fiat KZT settlement. |

---

## 4. Installation & Running

### Prerequisites
- Windows, macOS, or Linux
- Android Studio (includes JDK 21 and Android SDK; Gradle 9.6.0 is downloaded via wrapper)
- An Android device (tested on **Solana Seeker**) or Android emulator with Google Play
- ~10 GB free disk space for Gradle dependency caches

### Clone & Build

```bash
git clone https://github.com/ssadkov/wall.git
cd wall
git checkout morok-dev
```

Build and install the test/demo APK (`ciE2e` — installs side-by-side under package `io.horizontalsystems.bankwallet.appcenter.e2e` without touching any production wallet):

```bash
# macOS / Linux
./gradlew :app:assembleCiE2e
adb install -r app/build/outputs/apk/ci/e2e/app-ci-e2e.apk

# Windows (PowerShell)
.\gradlew.bat :app:assembleCiE2e
adb install -r app\build\outputs\apk\ci\e2e\app-ci-e2e.apk
```

### Optional Configuration (Secrets Kept Out of Git)
The app compiles and runs with zero configuration. The public AI proxy works with a free daily allowance; if you run your own proxy key, place it in gitignored `local.properties` (or set env var `ZEREK_PROXY_CLIENT_TOKEN`):

```properties
# local.properties (gitignored — never commit real keys)
zerek.proxy.client.token=<YOUR_OPTIONAL_PROXY_TOKEN>
```

---

## 5. Testing

### Automated Tests & Static Analysis

```bash
# AI, address inspection, session cache, and NEAR Intents prefill/routing unit tests
./gradlew :walletkit:testDebugUnitTest --tests "*modules.ai.*" --tests "*modules.nearintents.*"

# Konsist architecture tests
./gradlew :architecture-tests:test

# Detekt static analysis
./gradlew detekt
```

*(On Windows PowerShell, use `.\gradlew.bat`.)*

### Reproducing the Core Demonstrations Manually
1. **Create / import a wallet** (supports passkey creation or 24-word BIP-39 recovery phrase) and confirm Shielded ZEC loads on the Balance screen with USD + `₸` KZT equivalents.
2. **Private Send (Shielded ZEC → Solana USDC):**
   - Open **AI Chat**, paste a valid Solana address (e.g., `EP9fKzBpQzyZC2GYjjAF9tKEeUwi7dqNqMStmxdYu4h2`), and ask whether it is safe to pay.
   - Verify the AI inspects the wallet on-chain, checks your balance, and asks which token/amount to send.
   - Reply: *"Let's send $3 in USDC from my ZEC."*
   - Tap **`Pay other chain (USDC)`** → confirm `Solana USDC`, the recipient address, and the ZEC amount are prefilled → tap **Get Quote** (and **Send Privately with ZEC** if funded).
3. **Private Receive (Base USDC → Shielded ZEC):**
   - In **AI Chat**, type: *"I want to receive 100 USDC on Base."*
   - Tap **`Receive as ZEC (USDC)`** → confirm `Base USDC` and `100` are prefilled and a one-time deposit address + QR code are generated automatically.
4. **Anti-Scam Guard:**
   - Paste the Solana USDC token mint `EPjFWdd5AufqSSqeM2qN1xzybapC8G4wEGGkZwyTDt1v` and ask *"Can I send $50 here?"* → verify the AI warns it is a token mint and omits the send card.
5. **Live TEE Verification & Contextual `Ask AI`:**
   - Tap the green **`Private mode`** badge in AI Chat → verify the 4 proof items and tap **`Re-verify TEE`**.
   - Open any transaction in **Activity** → tap floating **`Ask AI`** to inspect contextual explanations.

---

## 6. Limitations

- **Android only:** No iOS build (author does not have a Mac).
- **KZT pricing is informational:** Showing balances and quotes in `₸` does not perform fiat KZT settlement.
- **ZEC refund address on 1Click:** NEAR Intents 1Click currently requires a transparent `t1...` ZEC refund address (`refundTo`); funds are spent from Shielded ZEC, while refunds (if a swap fails) return to the wallet's `t1...` address (with a 1-tap `Shield ZEC` button shown in the Receive UI if unshielded ZEC arrives).
- **Shielded ZEC screening boundary:** Shielded Zcash addresses have no public history by design, so on-chain lookup only applies to public destination chains (such as Solana); for shielded ZEC addresses, the assistant checks address validity and local contacts only.
- **Public AI proxy rate limit:** Unauthenticated builds share a daily free AI allowance on the demo proxy.
- **Device note:** On multi-user Android devices (observed on Solana Seeker), passkey screen-lock prompts ask for the PIN of the active Android user profile.
- **Planned roadmap (not yet implemented):** ZEC-funded AI credit top-ups via NEAR Intents, ZIP-321 invoice generation, and EVM/Bitcoin on-chain risk screening beyond Solana.

---

## 7. Existing Work, Reuse & AI Assistance

- **Reused Open-Source Code (MIT License):** Built by forking [Unstoppable Wallet (Android)](https://github.com/horizontalsystems/unstoppable-wallet-android) by Horizontal Systems (wallet core, BIP-39 / passkey onboarding, Zcash Android SDK integration, multi-chain adapters, and base UI architecture). Original MIT license and upstream attribution are preserved.
- **Built During Zcash Build Weekend (Dec 19–20, 2026):** All commits on branch `morok-dev` — Zerek brand kit & theme, Kazakh (`kk`) localization & live KZT pricing, simplified 4-tab UI, bidirectional NEAR Intents 1Click Send & Receive-as-ZEC with auto-prefill and instant QR, NEAR AI TEE E2EE client + live attestation verification dialog, on-chain Solana address inspection & scam guard, contextual `Ask AI` overlay across 17 screens, and unit test suites (`modules/ai` and `modules/nearintents`).
- **Pre-Event Preparation:** Only the repository fork and initial environment build check were done prior to the event start.
- **AI Assistance Disclosure:** AI coding assistants were used to assist with architecture planning, Kotlin/Compose implementation, multilingual string translations, and unit test authoring. All generated code was reviewed, integrated, and tested live on real Android hardware by the author.

---

## 8. Submitted Version & Demo

- **Repository URL:** `https://github.com/ssadkov/wall` (branch: `morok-dev`)
- **Submitted Commit:** Identified by the exact full 40-character commit hash (`git rev-parse HEAD`) provided in the official submission form at `https://buildz.cash/submit`.
- **Demo Video:** Posted in the Zcash Build Weekend Telegram Submission topic (`https://t.me/zcashkz/595`) and linked in the submission form.
