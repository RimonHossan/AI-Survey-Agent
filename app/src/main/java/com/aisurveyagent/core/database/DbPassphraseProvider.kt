package com.aisurveyagent.core.database

import com.aisurveyagent.core.security.SecureStorage
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton

class DatabaseKeyRecoveryException(message: String) : IllegalStateException(message)

@Singleton
class DbPassphraseProvider @Inject constructor(
    private val secureStorage: SecureStorage
) {
    private val passphraseKey = "sqlcipher_db_passphrase"

    fun getPassphraseBytes(databaseExists: Boolean = false): ByteArray {
        val existing = secureStorage.getString(passphraseKey)
        if (!existing.isNullOrBlank()) {
            return existing.toByteArray(Charsets.UTF_8)
        }
        if (databaseExists) {
            throw DatabaseKeyRecoveryException(
                "Encrypted database exists, but its Keystore passphrase is missing or invalidated. Refusing to overwrite with a new key."
            )
        }
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        val generated = bytes.joinToString("") { "%02x".format(it) }
        secureStorage.putString(passphraseKey, generated)
        return generated.toByteArray(Charsets.UTF_8)
    }
}
