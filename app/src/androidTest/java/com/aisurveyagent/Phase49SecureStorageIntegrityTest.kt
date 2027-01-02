package com.aisurveyagent

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.aisurveyagent.core.security.KeystoreSecureStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator

@RunWith(AndroidJUnit4::class)
class Phase49SecureStorageIntegrityTest {

    @Test
    fun rm14_roundTripsUnicodeAndEmptyValues() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val storage = KeystoreSecureStorage(context)
        val key = "phase49-roundtrip"

        storage.putString(key, "বাংলা survey ✓")
        assertEquals("বাংলা survey ✓", storage.getString(key))

        storage.putString(key, "")
        assertEquals("", storage.getString(key))
        storage.remove(key)
        assertNull(storage.getString(key))
    }

    @Test
    fun rm14_ciphertextCannotBeMovedToAnotherPreferenceKey() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val storage = KeystoreSecureStorage(context)
        val prefs = context.getSharedPreferences("ai_survey_secure_prefs", 0)
        val firstKey = "phase49-source-key"
        val secondKey = "phase49-destination-key"

        storage.putString(firstKey, "source-secret")
        storage.putString(secondKey, "destination-secret")
        val sourceCiphertext = prefs.getString(firstKey, null)
        prefs.edit().putString(secondKey, sourceCiphertext).commit()

        assertNull("Ciphertext must authenticate its preference key", storage.getString(secondKey))
        assertEquals("source-secret", storage.getString(firstKey))
        storage.remove(firstKey)
        storage.remove(secondKey)
    }

    @Test
    fun rm14_malformedOrTamperedVersionedCiphertextFailsClosed() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val storage = KeystoreSecureStorage(context)
        val prefs = context.getSharedPreferences("ai_survey_secure_prefs", 0)
        val key = "phase49-tampered-value"

        prefs.edit().putString(key, "v2:${Base64.encodeToString(ByteArray(8), Base64.NO_WRAP)}").commit()
        assertNull(storage.getString(key))

        storage.putString(key, "protected-value")
        val encoded = prefs.getString(key, null) ?: error("Expected stored ciphertext")
        val combined = Base64.decode(encoded.removePrefix("v2:"), Base64.NO_WRAP)
        combined[combined.lastIndex] = (combined.last().toInt() xor 0x01).toByte()
        val tampered = "v2:" + Base64.encodeToString(combined, Base64.NO_WRAP)
        prefs.edit().putString(key, tampered).commit()
        assertNull(storage.getString(key))
        storage.remove(key)
    }

    @Test
    fun rm14_legacyCiphertextIsReadableAndMigratedToVersionedFormat() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val storage = KeystoreSecureStorage(context)
        val prefs = context.getSharedPreferences("ai_survey_secure_prefs", 0)
        val key = "phase49-legacy-value"
        val secret = "legacy database passphrase"

        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val secretKey = (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
            ?: run {
                val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
                generator.init(
                    KeyGenParameterSpec.Builder(
                        KEY_ALIAS,
                        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                    )
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setKeySize(256)
                        .build()
                )
                generator.generateKey()
            }

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val legacyCiphertext = Base64.encodeToString(cipher.iv + cipher.doFinal(secret.toByteArray()), Base64.NO_WRAP)
        prefs.edit().putString(key, legacyCiphertext).commit()

        assertEquals(secret, storage.getString(key))
        assertTrue("Legacy values must be rewritten in the versioned format",
            prefs.getString(key, null)?.startsWith("v2:") == true)
        assertEquals(secret, storage.getString(key))
        storage.remove(key)
    }

    private companion object {
        const val KEY_ALIAS = "ai_survey_agent_master_key"
    }
}
