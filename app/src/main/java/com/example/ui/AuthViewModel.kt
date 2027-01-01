package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ui.screens.AccountRow
import com.example.ui.screens.ExtendRequest
import com.example.ui.screens.SupabaseRealtime
import com.example.ui.screens.accountFromJson
import com.example.ui.screens.accountsFromArray
import com.example.ui.screens.decideExtendRequest
import com.example.ui.screens.durationLabel
import com.example.ui.screens.formatExpiry
import com.example.ui.screens.listExtendRequests
import com.example.ui.screens.planLabel
import com.example.ui.screens.supabaseRpcArray
import com.example.ui.screens.supabaseRpcObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject

sealed interface AuthState {
    data object Checking : AuthState
    data object LoggedOut : AuthState
    data class Pending(val username: String) : AuthState
    data class LoggedIn(val username: String, val plan: String, val expiresAt: Long, val isOwner: Boolean) : AuthState
    data class Expired(val username: String, val plan: String, val expiresAt: Long) : AuthState
}

class AuthViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("auth", Context.MODE_PRIVATE)

    // Kata sandi owner, hanya di memori selama sesi (untuk aksi Panel Owner).
    private var ownerPassword: String? = null
    private var realtime: SupabaseRealtime? = null

    private val _state = MutableStateFlow<AuthState>(AuthState.Checking)
    val state: StateFlow<AuthState> = _state

    private val _loginError = MutableStateFlow<String?>(null)
    val loginError: StateFlow<String?> = _loginError

    private val _registerError = MutableStateFlow<String?>(null)
    val registerError: StateFlow<String?> = _registerError

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy

    private val _accounts = MutableStateFlow<List<AccountRow>>(emptyList())
    val accounts: StateFlow<List<AccountRow>> = _accounts

    // Permintaan perpanjang dari user (owner saja).
    private val _extendRequests = MutableStateFlow<List<ExtendRequest>>(emptyList())
    val extendRequests: StateFlow<List<ExtendRequest>> = _extendRequests

    private val _ownerMessage = MutableStateFlow<String?>(null)
    val ownerMessage: StateFlow<String?> = _ownerMessage

    private val _pendingStatus = MutableStateFlow<String?>(null)
    val pendingStatus: StateFlow<String?> = _pendingStatus

    // Username terakhir yang berhasil login / daftar — dipakai AuthScreen
    // sebagai isi awal field, supaya user tidak mengetik ulang dari nol
    // setelah pending diaktifkan atau setelah aplikasi dibuka lagi.
    // Diisi dari prefs di init{} / restore().
    private val _savedUsername = MutableStateFlow("")
    val savedUsername: StateFlow<String> = _savedUsername

    /**
     * Normalisasi expires_at dari server.
     * - 0 + owner  -> tidak ada tanggal kedaluwarsa dari server; pakai +30 hari
     *   (dulu 0 langsung dianggap kedaluwarsa, jadi owner selalu disuruh
     *   login lagi tiap buka aplikasi).
     * - < 1_000_000_000_000 (detik, bukan milidetik) -> kali 1000.
     *   Tanpa ini, expires dalam detik selalu < System.currentTimeMillis()
     *   (milidetik) dan sesi selalu dianggap habis.
     */
    private fun normalizeExpiry(raw: Long, isOwner: Boolean): Long = when {
        raw <= 0L -> if (isOwner) System.currentTimeMillis() + 30L * 24 * 60 * 60 * 1000 else 0L
        raw < 1_000_000_000_000L -> raw * 1000L
        else -> raw
    }

    init {
        restore()
    }

    private fun saveSession(username: String, plan: String, expiresAt: Long, isOwner: Boolean, status: String) {
        // commit() (sinkron), bukan apply() (asinkron): sesi harus sudah
        // tersimpan di disk SEBELUM state berubah jadi LoggedIn. Dengan
        // apply(), kalau aplikasi langsung dimatikan setelah login, tulis
        // yang masih antre bisa hilang dan user disuruh login lagi.
        // Kata sandi TIDAK pernah disimpan di sini.
        _savedUsername.value = username
        prefs.edit()
            .putString("username", username)
            .putString("plan", plan)
            .putLong("expiresAt", expiresAt)
            .putBoolean("isOwner", isOwner)
            .putString("status", status)
            .commit()
    }

    private fun startPendingWatch(username: String) {
        stopPendingWatch()
        realtime = SupabaseRealtime(viewModelScope, username) {
            checkPendingStatus(username)
        }.also { it.start() }
    }

    private fun stopPendingWatch() {
        realtime?.stop()
        realtime = null
    }

    private fun restore() {
        val username = prefs.getString("username", null)
        val status = prefs.getString("status", null)
        val rawExpiresAt = prefs.getLong("expiresAt", 0L)
        val plan = prefs.getString("plan", "") ?: ""
        val isOwner = prefs.getBoolean("isOwner", false)
        if (username == null || status == null) {
            _state.value = AuthState.LoggedOut
            return
        }
        _savedUsername.value = username
        // Normalisasi satuan (detik vs milidetik, dan 0 untuk owner).
        val expiresAt = normalizeExpiry(rawExpiresAt, isOwner)
        if (expiresAt != rawExpiresAt) {
            // Perbaiki nilai tersimpan yang lama supaya tidak kambuh.
            prefs.edit().putLong("expiresAt", expiresAt).commit()
        }
        if (status == "pending") {
            _state.value = AuthState.Pending(username)
            startPendingWatch(username)
            return
        }
        if (expiresAt <= System.currentTimeMillis()) {
            // Sesi owner yang habis (30 hari) -> masuk lagi; akun biasa -> pop-up habis.
            _state.value = if (isOwner) AuthState.LoggedOut else AuthState.Expired(username, plan, expiresAt)
            return
        }
        _state.value = AuthState.LoggedIn(username, plan, expiresAt, isOwner)
        if (isOwner) return // sesi owner tidak perlu dicek ulang ke server
        viewModelScope.launch {
            runCatching { supabaseRpcObject("account_status", JSONObject().put("p_username", username)) }
                .onSuccess { json ->
                    val row = accountFromJson(json)
                    val serverExpires = normalizeExpiry(row.expiresAt, false)
                    if (row.status == "pending") {
                        _state.value = AuthState.Pending(username)
                        startPendingWatch(username)
                    } else if (row.status != "active") {
                        // Status tak dikenal / kosong: JANGAN tendang user ke
                        // Pending/LoggedOut — tetap pakai sesi tersimpan.
                    } else if (serverExpires <= System.currentTimeMillis()) {
                        _state.value = AuthState.Expired(row.username, row.plan, serverExpires)
                    } else if (serverExpires != expiresAt || row.plan != plan) {
                        saveSession(row.username, row.plan, serverExpires, false, "active")
                        _state.value = AuthState.LoggedIn(row.username, row.plan, serverExpires, false)
                    }
                }
                .onFailure {
                    // JANGAN logout() di sini. Dulu, error apa pun yang
                    // pesannya mengandung "tidak ditemukan" langsung
                    // menghapus sesi tersimpan — padahal itu bisa muncul
                    // saat jaringan / Supabase lagi error sesaat, dan
                    // user jadi disuruh login lagi padahal akunnya masih
                    // aktif. Gagal cek server = tetap pakai sesi tersimpan.
                }
        }
    }

    /** Daftar sendiri -> akun pending, pengguna diminta chat owner. */
    fun register(username: String, password: String) {
        viewModelScope.launch {
            _busy.value = true
            _registerError.value = null
            try {
                val json = supabaseRpcObject(
                    "register_account",
                    JSONObject().put("p_username", username).put("p_password", password),
                )
                val name = json.optString("username", username)
                saveSession(name, "", 0L, false, "pending")
                _pendingStatus.value = "pending"
                _state.value = AuthState.Pending(name)
                startPendingWatch(name)
            } catch (e: Exception) {
                _registerError.value = e.message ?: "Gagal mendaftar"
            }
            _busy.value = false
        }
    }

    fun login(username: String, password: String) {
        viewModelScope.launch {
            _busy.value = true
            _loginError.value = null
            try {
                val json = supabaseRpcObject(
                    "login_account",
                    JSONObject().put("p_username", username).put("p_password", password),
                )
                val exp = normalizeExpiry(json.optLong("expires_at", 0L), json.optBoolean("is_owner", false))
                val plan = json.optString("plan", "")
                val owner = json.optBoolean("is_owner", false)
                if (owner) ownerPassword = password
                saveSession(username, plan, exp, owner, "active")
                _state.value = AuthState.LoggedIn(username, plan, exp, owner)
            } catch (e: Exception) {
                val msg = e.message.orEmpty()
                if (msg.contains("menunggu aktivasi")) {
                    saveSession(username, "", 0L, false, "pending")
                    _pendingStatus.value = "pending"
                    _state.value = AuthState.Pending(username)
                    startPendingWatch(username)
                } else {
                    _loginError.value = msg.ifBlank { "Gagal masuk" }
                }
            }
            _busy.value = false
        }
    }

    /** Cek apakah akun pending sudah diaktifkan owner. Kalau sudah aktif,
     *  langsung kembali ke layar masuk supaya pengguna bisa masuk. */
    fun checkPendingStatus(username: String) {
        viewModelScope.launch {
            runCatching { supabaseRpcObject("account_status", JSONObject().put("p_username", username)) }
                .onSuccess { json ->
                    val status = json.optString("status")
                    _pendingStatus.value = status
                    if (status == "active") backToLogin()
                }
                .onFailure { _pendingStatus.value = "error" }
        }
    }

    fun backToLogin() {
        stopPendingWatch()
        ownerPassword = null
        // Dulu prefs di-clear total di sini, jadi username ikut hilang dan
        // user harus mengetik ulang dari nol setelah pending diaktifkan.
        // Sekarang hanya status/expires yang dihapus; username dipertahankan
        // supaya AuthScreen bisa mengisinya otomatis. Kata sandi tidak
        // pernah disimpan, jadi user tetap perlu memasukkan kata sandi
        // sekali lagi — tapi tidak perlu mengetik username lagi.
        // commit() supaya perubahan ini tidak hilang kalau aplikasi
        // langsung dimatikan.
        prefs.edit()
            .remove("status")
            .remove("expiresAt")
            .remove("plan")
            .remove("isOwner")
            .commit()
        _pendingStatus.value = null
        _state.value = AuthState.LoggedOut
    }

    fun logout() {
        stopPendingWatch()
        ownerPassword = null
        _savedUsername.value = ""
        prefs.edit().clear().commit()
        _state.value = AuthState.LoggedOut
    }

    fun clearLoginError() {
        _loginError.value = null
    }

    fun clearRegisterError() {
        _registerError.value = null
    }

    // ---- Panel owner ----

    private fun requireOwnerPassword(): String? {
        if (ownerPassword.isNullOrBlank()) {
            _ownerMessage.value = "Silakan masuk lagi sebagai owner"
            return null
        }
        return ownerPassword
    }

    fun loadAccounts() {
        val pass = requireOwnerPassword() ?: return
        viewModelScope.launch {
            runCatching {
                accountsFromArray(
                    supabaseRpcArray("list_accounts", JSONObject().put("p_owner_password", pass)),
                )
            }
                .onSuccess { _accounts.value = it }
                .onFailure { _ownerMessage.value = it.message ?: "Gagal memuat daftar akun" }
        }
    }

    fun activateAccount(username: String, unit: String, count: Int) {
        val pass = requireOwnerPassword() ?: return
        viewModelScope.launch {
            _busy.value = true
            try {
                val json = supabaseRpcObject(
                    "activate_account",
                    JSONObject()
                        .put("p_username", username)
                        .put("p_unit", unit)
                        .put("p_count", count)
                        .put("p_owner_password", pass),
                )
                _ownerMessage.value = "Akun $username diaktifkan (${json.optString("plan")}, sampai ${formatExpiry(json.optLong("expires_at"))})"
                loadAccounts()
            } catch (e: Exception) {
                _ownerMessage.value = e.message ?: "Gagal mengaktifkan akun"
            }
            _busy.value = false
        }
    }

    fun extendAccount(username: String, unit: String, count: Int) {
        val pass = requireOwnerPassword() ?: return
        viewModelScope.launch {
            _busy.value = true
            try {
                val json = supabaseRpcObject(
                    "extend_account",
                    JSONObject()
                        .put("p_username", username)
                        .put("p_unit", unit)
                        .put("p_count", count)
                        .put("p_owner_password", pass),
                )
                _ownerMessage.value = "Akun $username diperpanjang (${json.optString("plan")}, sampai ${formatExpiry(json.optLong("expires_at"))})"
                loadAccounts()
            } catch (e: Exception) {
                _ownerMessage.value = e.message ?: "Gagal memperpanjang akun"
            }
            _busy.value = false
        }
    }

    fun deleteAccount(username: String) {
        val pass = requireOwnerPassword() ?: return
        viewModelScope.launch {
            _busy.value = true
            try {
                supabaseRpcObject(
                    "delete_account",
                    JSONObject().put("p_username", username).put("p_owner_password", pass),
                )
                _ownerMessage.value = "Akun $username dihapus"
                loadAccounts()
            } catch (e: Exception) {
                _ownerMessage.value = e.message ?: "Gagal menghapus akun"
            }
            _busy.value = false
        }
    }

    fun clearOwnerMessage() {
        _ownerMessage.value = null
    }

    fun loadExtendRequests() {
        val pass = requireOwnerPassword() ?: return
        viewModelScope.launch {
            runCatching { listExtendRequests(pass) }
                .onSuccess { _extendRequests.value = it }
                .onFailure { _ownerMessage.value = it.message ?: "Gagal memuat permintaan perpanjang" }
        }
    }

    /** Setujui permintaan perpanjang: panggil extend_account yang
     *  sudah ada, lalu tandai permintaan selesai. */
    fun approveExtendRequest(req: ExtendRequest) {
        val pass = requireOwnerPassword() ?: return
        viewModelScope.launch {
            _busy.value = true
            try {
                val json = supabaseRpcObject(
                    "extend_account",
                    JSONObject()
                        .put("p_username", req.username)
                        .put("p_unit", req.unit)
                        .put("p_count", req.count)
                        .put("p_owner_password", pass),
                )
                decideExtendRequest(req.id, true, pass)
                _ownerMessage.value = "Perpanjang ${req.username} disetujui (${json.optString("plan")}, sampai ${formatExpiry(json.optLong("expires_at"))})"
                loadAccounts()
                loadExtendRequests()
            } catch (e: Exception) {
                _ownerMessage.value = e.message ?: "Gagal menyetujui"
            }
            _busy.value = false
        }
    }

    fun rejectExtendRequest(req: ExtendRequest) {
        val pass = requireOwnerPassword() ?: return
        viewModelScope.launch {
            _busy.value = true
            try {
                decideExtendRequest(req.id, false, pass)
                _ownerMessage.value = "Permintaan perpanjang ${req.username} ditolak"
                loadExtendRequests()
            } catch (e: Exception) {
                _ownerMessage.value = e.message ?: "Gagal menolak"
            }
            _busy.value = false
        }
    }

    class Factory(private val app: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = AuthViewModel(app) as T
    }
}
