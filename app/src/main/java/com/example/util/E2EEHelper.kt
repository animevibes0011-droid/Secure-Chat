package com.example.util

import android.util.Base64
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher

object E2EEHelper {
    /**
     * Generates a pair of RSA 2048-bit keys as Base64 strings: Pair(PublicKey, PrivateKey)
     */
    fun generateRSAKeyPair(): Pair<String, String> {
        return try {
            val kpg = KeyPairGenerator.getInstance("RSA")
            kpg.initialize(2048)
            val kp = kpg.genKeyPair()
            val publicKeyBytes = kp.public.encoded
            val privateKeyBytes = kp.private.encoded
            
            val publicKeyString = Base64.encodeToString(publicKeyBytes, Base64.NO_WRAP)
            val privateKeyString = Base64.encodeToString(privateKeyBytes, Base64.NO_WRAP)
            Pair(publicKeyString, privateKeyString)
        } catch (e: Exception) {
            Pair("", "")
        }
    }

    /**
     * Encrypts plain text using the recipient's public key (Base64 string).
     */
    fun encrypt(plainText: String, publicKeyStr: String): String {
        if (publicKeyStr.trim().isEmpty()) return plainText
        return try {
            val publicBytes = Base64.decode(publicKeyStr, Base64.NO_WRAP)
            val keySpec = X509EncodedKeySpec(publicBytes)
            val keyFactory = KeyFactory.getInstance("RSA")
            val pubKey = keyFactory.generatePublic(keySpec)
            
            val cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding")
            cipher.init(Cipher.ENCRYPT_MODE, pubKey)
            val encryptedBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            Base64.encodeToString(encryptedBytes, Base64.NO_WRAP)
        } catch (e: Exception) {
            // Return plain text as fallback or a marked error
            "ENCRYPT_ERR:$plainText"
        }
    }

    /**
     * Decrypts cipher text using the private key (Base64 string).
     */
    fun decrypt(cipherText: String, privateKeyStr: String): String {
        if (cipherText.startsWith("ENCRYPT_ERR:")) {
            return cipherText.removePrefix("ENCRYPT_ERR:")
        }
        if (privateKeyStr.trim().isEmpty()) return cipherText
        return try {
            val privateBytes = Base64.decode(privateKeyStr, Base64.NO_WRAP)
            val keySpec = PKCS8EncodedKeySpec(privateBytes)
            val keyFactory = KeyFactory.getInstance("RSA")
            val privKey = keyFactory.generatePrivate(keySpec)
            
            val cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding")
            cipher.init(Cipher.DECRYPT_MODE, privKey)
            val decryptedBytes = cipher.doFinal(Base64.decode(cipherText, Base64.NO_WRAP))
            String(decryptedBytes, Charsets.UTF_8)
        } catch (e: Exception) {
            "Error: Decryption Private Key Mismatch"
        }
    }
}
