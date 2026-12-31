package com.example.integrations

import com.example.BuildConfig

data class IntegrationStatus(
    val id: String,
    val title: String,
    val isConfigured: Boolean,
    val fallbackBehavior: String
)

object ExternalServiceHooks {
    fun inspectAll(): List<IntegrationStatus> = listOf(
        IntegrationStatus(
            id = "firebase_ai_logic",
            title = "Firebase AI Logic (TikTok AI & Auto-Captions)",
            isConfigured = true,
            fallbackBehavior = "Live via App Check (${if (BuildConfig.DEBUG) "Debug" else "reCAPTCHA"})"
        ),
        IntegrationStatus(
            id = "hls_cdn",
            title = "Adaptive HLS / CDN (Cloudflare Stream / Mux / Cloudinary)",
            isConfigured = false,
            fallbackBehavior = "Playback supports .m3u8 & .mp4 directly in ExoPlayer; server auto-transcoding needs MUX_TOKEN_ID / CLOUDINARY_CLOUD_NAME."
        ),
        IntegrationStatus(
            id = "live_broadcast",
            title = "WebRTC Live Ingest (LiveKit / Agora / Mux Live)",
            isConfigured = false,
            fallbackBehavior = "LIVE rooms, live chat, viewer counts & coin gifting are live via Firestore; hardware WebRTC broadcast ingest needs LIVEKIT_WS_URL or AGORA_APP_ID."
        ),
        IntegrationStatus(
            id = "stt_captions",
            title = "Speech-to-Text (OpenAI Whisper / Google STT)",
            isConfigured = false,
            fallbackBehavior = "WebVTT auto-caption generation uses Firebase AI Logic; raw audio transcription requires Whisper/Cloud STT backend key."
        ),
        IntegrationStatus(
            id = "payouts",
            title = "Monetization Payouts (Razorpay India / Stripe)",
            isConfigured = false,
            fallbackBehavior = "UPI / Razorpay / Stripe account linking & virtual coins wallet save live; INR/USD bank settlement requires RAZORPAY_KEY_ID / STRIPE_SECRET_KEY."
        ),
        IntegrationStatus(
            id = "rate_limit_moderation",
            title = "Upstash Redis Rate-Limit & Video Moderation Webhook",
            isConfigured = false,
            fallbackBehavior = "Firestore zero-trust rules & human reporting queue are active; automated media scanning requires webhook API credentials."
        )
    )
}
