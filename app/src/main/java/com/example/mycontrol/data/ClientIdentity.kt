package com.example.mycontrol.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.interfaces.RSAPublicKey
import java.util.Date
import javax.net.ssl.KeyManager
import javax.net.ssl.KeyManagerFactory
import javax.security.auth.x500.X500Principal

object ClientIdentity {
    private const val ALIAS = "mycontrol_client_v2"
    private const val OLD_ALIAS = "mycontrol_client"
    private const val PROVIDER = "AndroidKeyStore"

    private fun keyStore(): KeyStore = KeyStore.getInstance(PROVIDER).apply { load(null) }

    private fun ensureKey() {
        val ks = keyStore()

        // Remove a chave antiga (criada sem o padding necessário)
        if (ks.containsAlias(OLD_ALIAS)) ks.deleteEntry(OLD_ALIAS)
        if (ks.containsAlias(ALIAS)) return

        val spec = KeyGenParameterSpec.Builder(
            ALIAS,
            KeyProperties.PURPOSE_SIGN or
                    KeyProperties.PURPOSE_VERIFY or
                    KeyProperties.PURPOSE_ENCRYPT or
                    KeyProperties.PURPOSE_DECRYPT
        )
            .setKeySize(2048)
            .setDigests(
                KeyProperties.DIGEST_NONE,
                KeyProperties.DIGEST_SHA1,
                KeyProperties.DIGEST_SHA256,
                KeyProperties.DIGEST_SHA384,
                KeyProperties.DIGEST_SHA512
            )
            .setSignaturePaddings(
                KeyProperties.SIGNATURE_PADDING_RSA_PKCS1,
                KeyProperties.SIGNATURE_PADDING_RSA_PSS
            )
            .setEncryptionPaddings(
                KeyProperties.ENCRYPTION_PADDING_NONE,
                KeyProperties.ENCRYPTION_PADDING_RSA_PKCS1
            )
            .setRandomizedEncryptionRequired(false)
            .setCertificateSubject(X500Principal("CN=MyControl"))
            .setCertificateSerialNumber(BigInteger.ONE)
            .setCertificateNotBefore(Date())
            .setCertificateNotAfter(Date(System.currentTimeMillis() + 20L * 365 * 24 * 3600 * 1000))
            .build()

        KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_RSA, PROVIDER)
            .apply { initialize(spec) }
            .generateKeyPair()
    }

    fun publicKey(): RSAPublicKey {
        ensureKey()
        return keyStore().getCertificate(ALIAS).publicKey as RSAPublicKey
    }

    fun keyManagers(): Array<KeyManager> {
        ensureKey()
        val factory = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
        factory.init(keyStore(), null)
        return factory.keyManagers
    }
}