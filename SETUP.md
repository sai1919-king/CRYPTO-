# CryptoScope AI setup

## Android
Open this repository in Android Studio or run the GitHub Actions workflow. Download the artifact named CryptoScope-AI-debug-APK from a successful run.

## Cloud background agent
1. Create a Cloudflare KV namespace: `wrangler kv namespace create CRYPTO_REPORTS`.
2. Replace the placeholder namespace ID in wrangler.toml.
3. Configure a Workers AI binding named AI in Cloudflare.
4. Install Wrangler and deploy: `npm install -g wrangler`, then `wrangler deploy`.
5. Check /health and /latest on the deployed Worker URL.
6. In the app's AI Reports tab, enter the Worker base URL and save it.

The Worker Cron Trigger runs every 30 minutes independently of the phone. Android WorkManager also checks periodically, but Android can defer it under battery/battery-saver conditions. Cloud reports are stored in KV; this starter does not include remote push notifications.

## Notes
Market data uses CoinGecko public endpoints. Rate limits, access to historical endpoints and terms may change. Keep private credentials out of source control. This app is for educational historical analysis, not personalized investment advice or trading.
