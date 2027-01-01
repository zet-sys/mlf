package com.example.data.remote

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Pendaftaran akun Roblox lewat API resmi (hybrid: form asli di APK,
 * captcha diselesaikan user di WebView).
 *
 * Alur (dicek dari dokumentasi publik alur signup Roblox, 2027-01-02):
 *  1. Warmup: GET www.roblox.com/ + /CreateAccount (cookie + CSRF).
 *  2. POST auth.roblox.com/v1/usernames/validate (ambil x-csrf-token).
 *  3. POST auth.roblox.com/v2/signup
 *     {username, password, birthday ISO, gender, isTosAgreementBoxChecked, locale, assetIds}
 *     - 200/201 -> akun jadi.
 *     - 403 + header rblx-challenge-* -> Roblox minta captcha. Metadata
 *       (base64 JSON) berisi dataExchangeBlob + unifiedCaptchaId.
 *  4. User menyelesaikan FunCaptcha di WebView (widget Arkose dengan
 *     public key WEB_SIGNUP + blob itu) -> dapat token.
 *  5. POST apis.roblox.com/challenge/v1/continue
 *     {challengeId, challengeType, challengeMetadata: "{\"unifiedCaptchaId\":...,\"captchaToken\":...}"}
 *  6. Ulangi POST /v2/signup dengan header rblx-challenge-id/type/metadata.
 *     200 -> akun jadi.
 *
 * Catatan jujur:
 * - Gender: 1 = Perempuan, 2 = Laki-laki, 3 = Tidak disebutkan.
 * - Challenge lain (captchav2 "Press & Hold" / proofofwork) TIDAK
 *   didukung di sini — terlalu rumit (perlu nonce server + tanda
 *   tangan EC). Kalau itu yang muncul, UI akan mengarahkan user ke
 *   form web Roblox biasa (yang selalu bisa).
 * - Token captcha hasil puzzle yang diselesaikan manusia kadang
 *   ditolak Roblox di jalur API ini (Roblox lebih percaya token yang
 *   lewat alur web resminya). Kalau token ditolak, UI menawarkan
 *   daftar lewat form web sebagai cadangan — itu selalu bisa.
 * - Daftar lewat API dari satu IP berkali-kali cepat kena rate limit
 *   (429). Satu akun sekali jalan adalah pemakaian yang wajar.
 */
object RobloxSignupRepository {

    private const val UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    private const val SIGNUP_PKEY = "A2A14B1D-1AF3-C791-9BBC-EE33CC7A0A6F"

    private val cookieStore = mutableMapOf<String, MutableList<Cookie>>()
    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .cookieJar(object : CookieJar {
                override fun saveFromResponse(url: okhttp3.HttpUrl, cookies: List<Cookie>) {
                    cookieStore.getOrPut(url.host) { mutableListOf() }.apply {
                        cookies.forEach { c ->
                            removeAll { it.name == c.name }
                            add(c)
                        }
                    }
                }

                override fun loadForRequest(url: okhttp3.HttpUrl): List<Cookie> {
                    return cookieStore[url.host].orEmpty()
                }
            })
            .build()
    }

    private var csrfToken: String? = null

    data class SignupRequest(
        val username: String,
        val password: String,
        val birthdayIso: String, // "yyyy-MM-dd'T'00:00:00.000Z"
        val gender: Int, // 1 = Perempuan, 2 = Laki-laki, 3 = Tidak disebutkan
    )

    data class Challenge(
        val id: String,
        val type: String,
        val metadataB64: String,
        val unifiedCaptchaId: String?,
        val dataExchangeBlob: String?,
    )

    sealed class SignupResult {
        data class Success(val username: String) : SignupResult()
        data class NeedsCaptcha(val challenge: Challenge) : SignupResult()
        data class Failed(val message: String) : SignupResult()
    }

    /** Public key Arkose untuk signup web Roblox. */
    fun signupPublicKey(): String = SIGNUP_PKEY

    private var lastRequest: SignupRequest? = null
    private var lastChallenge: Challenge? = null

    private fun jsonBody(json: String) =
        json.toRequestBody("application/json".toMediaType())

    private fun Request.Builder.common(referer: String): Request.Builder =
        header("User-Agent", UA)
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")
            .header("Origin", "https://www.roblox.com")
            .header("Referer", referer)
            .apply { csrfToken?.let { header("x-csrf-token", it) } }

    // POST dengan retry CSRF sekali. 403 challenge TIDAK di-retry di sini
    // (itu ditangani pemanggil), tapi token CSRF baru tetap disimpan.
    private fun postJson(
        url: String,
        json: String,
        extraHeaders: Map<String, String> = emptyMap(),
        referer: String = "https://www.roblox.com/CreateAccount",
    ): Response {
        fun build(): Request {
            val b = Request.Builder().url(url).post(jsonBody(json)).common(referer)
            extraHeaders.forEach { (k, v) -> b.header(k, v) }
            return b.build()
        }
        var resp = client.newCall(build()).execute()
        val token = resp.header("x-csrf-token")
        if (token != null) csrfToken = token
        if (resp.code == 403 && resp.header("rblx-challenge-id") == null && token != null) {
            resp.close()
            resp = client.newCall(build()).execute()
            resp.header("x-csrf-token")?.let { csrfToken = it }
        }
        return resp
    }

    private fun get(url: String): Response {
        val req = Request.Builder().url(url).get()
            .header("User-Agent", UA)
            .header("Accept", "text/html,application/xhtml+xml")
            .build()
        return client.newCall(req).execute()
    }

    private fun errorMessage(body: String): String {
        return try {
            val errors = JSONObject(body).optJSONArray("errors")
            if (errors != null && errors.length() > 0) {
                errors.getJSONObject(0).optString("message", "Gagal daftar.")
            } else {
                JSONObject(body).optString("message", "Gagal daftar.")
            }
        } catch (_: Exception) {
            "Gagal daftar."
        }
    }

    private fun parseChallenge(resp: Response): Challenge? {
        val id = resp.header("rblx-challenge-id") ?: return null
        val type = resp.header("rblx-challenge-type") ?: return null
        val metaB64 = resp.header("rblx-challenge-metadata") ?: return null
        var unified: String? = null
        var blob: String? = null
        try {
            val decoded = String(Base64.decode(metaB64, Base64.DEFAULT), Charsets.UTF_8)
            val obj = JSONObject(decoded)
            unified = obj.optString("unifiedCaptchaId").takeIf { it.isNotBlank() }
            blob = obj.optString("dataExchangeBlob").takeIf { it.isNotBlank() }
        } catch (_: Exception) {
        }
        return Challenge(id, type, metaB64, unified, blob)
    }

    private fun signupBody(req: SignupRequest): String {
        val obj = JSONObject()
        obj.put("username", req.username)
        obj.put("password", req.password)
        obj.put("birthday", req.birthdayIso)
        obj.put("gender", req.gender)
        obj.put("isTosAgreementBoxChecked", true)
        obj.put("locale", "en_us")
        obj.put("assetIds", org.json.JSONArray())
        return obj.toString()
    }

    private fun doSignup(req: SignupRequest, challenge: Challenge?): Response {
        val headers = if (challenge != null) {
            mapOf(
                "rblx-challenge-id" to challenge.id,
                "rblx-challenge-type" to challenge.type,
                "rblx-challenge-metadata" to challenge.metadataB64,
            )
        } else {
            emptyMap()
        }
        return postJson(
            "https://auth.roblox.com/v2/signup",
            signupBody(req),
            extraHeaders = headers,
        )
    }

    /** Daftar akun. Dipanggil dari Dispatchers.IO. */
    suspend fun signup(req: SignupRequest): SignupResult = withContext(Dispatchers.IO) {
        lastRequest = req
        lastChallenge = null
        try {
            // 1) Warmup — cookie + CSRF (best effort).
            runCatching { get("https://www.roblox.com/").close() }
            runCatching { get("https://www.roblox.com/CreateAccount").close() }

            // 2) Cek username (sekalian panen CSRF). 403 di sini
            //    diabaikan — signup langsung yang akan memunculkan
            //    challenge kalau memang ada.
            val validateBody = JSONObject().apply {
                put("username", req.username)
                put("birthday", req.birthdayIso)
            }.toString()
            runCatching {
                postJson(
                    "https://auth.roblox.com/v1/usernames/validate",
                    validateBody,
                ).use { resp ->
                    if (resp.isSuccessful) {
                        val obj = JSONObject(resp.body?.string().orEmpty())
                        val code = obj.optInt("code", 0)
                        if (code != 0) {
                            return@withContext SignupResult.Failed(
                                obj.optString("message", "Username tidak bisa dipakai.")
                            )
                        }
                    }
                }
            }

            // 3) Signup.
            doSignup(req, null).use { resp ->
                if (resp.code == 200 || resp.code == 201) {
                    return@withContext SignupResult.Success(req.username)
                }
                if (resp.code == 403) {
                    val challenge = parseChallenge(resp)
                    if (challenge != null) {
                        lastChallenge = challenge
                        return@withContext SignupResult.NeedsCaptcha(challenge)
                    }
                }
                if (resp.code == 429) {
                    return@withContext SignupResult.Failed(
                        "Roblox membatasi pendaftaran dari koneksi ini (rate limit). " +
                            "Tunggu beberapa saat atau coba daftar lewat form web."
                    )
                }
                return@withContext SignupResult.Failed(
                    errorMessage(resp.body?.string().orEmpty()) +
                        " (HTTP ${resp.code})"
                )
            }
        } catch (e: Exception) {
            SignupResult.Failed("Gagal terhubung ke Roblox: ${e.message}")
        }
    }

    /**
     * Lanjutan setelah user menyelesaikan captcha di WebView.
     * POST /challenge/v1/continue, lalu ulang signup dengan header
     * challenge. Dipanggil dari Dispatchers.IO.
     */
    suspend fun continueWithCaptcha(captchaToken: String): SignupResult =
        withContext(Dispatchers.IO) {
            val req = lastRequest ?: return@withContext SignupResult.Failed(
                "Data pendaftaran hilang, ulangi dari awal."
            )
            val challenge = lastChallenge ?: return@withContext SignupResult.Failed(
                "Data challenge hilang, ulangi dari awal."
            )
            try {
                val metaObj = JSONObject().apply {
                    challenge.unifiedCaptchaId?.let { put("unifiedCaptchaId", it) }
                    put("captchaToken", captchaToken)
                }
                val continueBody = JSONObject().apply {
                    put("challengeId", challenge.id)
                    put("challengeType", challenge.type)
                    put("challengeMetadata", metaObj.toString())
                }.toString()
                val headers = mapOf(
                    "rblx-challenge-id" to challenge.id,
                    "rblx-challenge-type" to challenge.type,
                    "rblx-challenge-metadata" to challenge.metadataB64,
                )
                postJson(
                    "https://apis.roblox.com/challenge/v1/continue",
                    continueBody,
                    extraHeaders = headers,
                ).use { resp ->
                    // Continue tidak harus 200 untuk lanjut — yang
                    // menentukan adalah signup ulang di bawah.
                }
                doSignup(req, challenge).use { resp ->
                    if (resp.code == 200 || resp.code == 201) {
                        return@withContext SignupResult.Success(req.username)
                    }
                    if (resp.code == 403) {
                        val again = parseChallenge(resp)
                        if (again != null) {
                            lastChallenge = again
                            return@withContext SignupResult.NeedsCaptcha(again)
                        }
                        return@withContext SignupResult.Failed(
                            "Roblox menolak token captcha-nya. " +
                                "Coba daftar lewat form web sebagai cadangan."
                        )
                    }
                    return@withContext SignupResult.Failed(
                        errorMessage(resp.body?.string().orEmpty()) +
                            " (HTTP ${resp.code})"
                    )
                }
            } catch (e: Exception) {
                SignupResult.Failed("Gagal terhubung ke Roblox: ${e.message}")
            }
        }
}
