package com.kkulevel.kkulevel.core.session

import android.content.Context
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.crypto.tink.Aead
import com.google.crypto.tink.integration.android.AndroidKeystoreKmsClient
import java.security.GeneralSecurityException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

private val Context.sessionDataStore by preferencesDataStore(name = "kkulevel_session")

class EncryptedTokenPersistence(context: Context) : TokenPersistence {
    private val application = context.applicationContext
    private val data = application.sessionDataStore

    private val aead: Aead by lazy {
        AndroidKeystoreKmsClient.getOrGenerateNewAeadKey("android-keystore://kkulevel_session_key")
    }

    override suspend fun read(): String? {
        val encrypted = data.data.first()[TOKEN] ?: return null
        val token = try {
            withContext(Dispatchers.IO) {
                aead.decrypt(Base64.decode(encrypted, Base64.NO_WRAP), TOKEN_CONTEXT).decodeToString()
            }
        } catch (_: GeneralSecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
        if (token == null) clear()
        return token
    }

    override suspend fun save(token: String) {
        val encrypted = withContext(Dispatchers.IO) { aead.encrypt(token.encodeToByteArray(), TOKEN_CONTEXT) }
        data.edit { it[TOKEN] = Base64.encodeToString(encrypted, Base64.NO_WRAP) }
    }

    override suspend fun clear() {
        data.edit { it.remove(TOKEN) }
    }

    private companion object {
        val TOKEN = stringPreferencesKey("encrypted_token")
        val TOKEN_CONTEXT = "com.kkulevel.kkulevel:session:v1".encodeToByteArray()
    }
}
