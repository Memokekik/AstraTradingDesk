# IRIS-AI Android integration

The AI chat screen connects to the independent IRIS-AI service over HTTPS.

## Configure on device
1. Open the IRIS AI screen and tap the gear button.
2. The deployed service URL is prefilled: `https://iris-ai-mh5j.onrender.com`.
3. Paste the value of the Render `IRIS_API_TOKEN` environment variable into the access-token field. Do not put this value in source control or share it in chat.
4. Tap **Bağlantıyı Test Et** to check the public `/health` endpoint and protected `/v1/identity` authentication. The dialog closes after the test; reopen settings and tap **Kaydet** to store the values.

The app stores the URL and token through the existing Android Keystore-backed secret store. The app sends the token as an HTTP Bearer header to `POST /v1/chat`. The chat conversation ID is retained locally so the backend can continue the same conversation.

## Behavior and boundaries
- General chat requests use IRIS-AI when configured.
- Existing Binance Spot analysis, local Qwen, and demo portfolio commands remain available.
- The app falls back to local Qwen for general chat when the cloud service is not configured.
- Only HTTPS endpoints are accepted.
- No provider key, server token, or Render secret is hardcoded in the APK or committed here.
- This integration does not add live trading, order placement, or autonomous financial actions.
