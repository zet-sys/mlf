package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ui.screens.AccountRow
import com.example.ui.screens.SupabaseRealtime
import com.example.ui.screens.accountFromJson
import com.example.ui.screens.accountsFromArray
import com.example.ui.screens.formatExpiry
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

    private val _ownerMessage = MutableStateFlow<String?>(null)
    val ownerMessage: StateFlow<String?> = _ownerMessage

    private val _pendingStatus = MutableStateFlow<String?>(null)
    val pendingStatus: StateFlow<String?> = _pendingStatus

    init {
        restore()
    }

    private fun saveSession(username: String, plan: String, expiresAt: Long, isOwner: Boolean, status: String) {
        prefs.edit()
            .putString("username", username)
            .putString("plan", plan)
            .putLong("expiresAt", expiresAt)
            .putBoolean("isOwner", isOwner)
            .putString("status", status)
            .apply()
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
        val expiresAt = prefs.getLong("expiresAt", 0L)
        val plan = prefs.getString("plan", "") ?: ""
        val isOwner = prefs.getBoolean("isOwner", false)
        if (username == null || status == null) {
            _state.value = AuthState.LoggedOut
            return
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
                    if (row.status != "active") {
                        _state.value = AuthState.Pending(username)
                        startPendingWatch(username)
                    } else if (row.expiresAt <= System.currentTimeMillis()) {
                        _state.value = AuthState.Expired(row.username, row.plan, row.expiresAt)
                    } else if (row.expiresAt != expiresAt || row.plan != plan) {
                        saveSession(row.username, row.plan, row.expiresAt, false, "active")
                        _state.value = AuthState.LoggedIn(row.username, row.plan, row.expiresAt, false)
                    }
                }
                .onFailure { e ->
                    if (e.message.orEmpty().contains("tidak ditemukan")) logout()
                    // Gagal jaringan / Supabase belum diisi: tetap pakai sesi tersimpan.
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
                val exp = json.optLong("expires_at", 0L)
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
        prefs.edit().clear().apply()
        _pendingStatus.value = null
        _state.value = AuthState.LoggedOut
    }

    fun logout() {
        stopPendingWatch()
        ownerPassword = null
        prefs.edit().clear().apply()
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

    class Factory(private val app: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = AuthViewModel(app) as T
    }
}
