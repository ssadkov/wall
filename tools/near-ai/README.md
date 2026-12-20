# Android NEAR AI verifier

Run `npm ci --ignore-scripts` and `npm run build` in this directory after changing the adapter or its SDK version. The build writes the offline WebView bundle and dependency notices into `walletkit/src/main/assets/near-ai` so Gradle can build every variant without Node installed.

The browser SDK checks gateway and model attestation reports directly against NEAR AI and Intel/NVIDIA, encrypts chat on-device to the attested model key, forwards E2EE inference and signature receipt calls through the blind proxy (`https://yieldai.app/agent/api/near/v1`) via Android's native OkHttp bridge, and verifies a `provider_tee`-signed receipt before releasing the reply to Android.
