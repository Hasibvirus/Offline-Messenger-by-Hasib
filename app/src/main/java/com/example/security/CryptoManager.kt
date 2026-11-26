package com.example.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.model.WireEnvelope
import java.io.File
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class CryptoManager {

  companion object {
    private const val KEYSTORE_ALIAS = "offline_messenger_identity_ec_v1"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val INVITE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private const val PBKDF2_ITERATIONS = 10_000
    private const val AES_KEY_BITS = 256
    private const val GCM_IV_BYTES = 12
    private const val GCM_TAG_BITS = 128
  }

  private val secureRandom = SecureRandom()

  // Used only when AndroidKeyStore is unavailable (e.g., pure JVM/Robolectric test environments)
  @Volatile private var fallbackKeyPair: KeyPair? = null

  fun generateSecureInviteCode(): String {
    val chars = CharArray(10)
    for (i in chars.indices) {
      chars[i] = INVITE_ALPHABET[secureRandom.nextInt(INVITE_ALPHABET.length)]
    }
    val raw = String(chars)
    return "${raw.substring(0, 5)}-${raw.substring(5, 10)}"
  }

  fun normalizeInviteCode(code: String): String {
    return code.trim().uppercase().replace("-", "").replace(" ", "")
  }

  fun isValidInviteCodeFormat(code: String): Boolean {
    val clean = normalizeInviteCode(code)
    return clean.length == 10 && clean.all { it in INVITE_ALPHABET }
  }

  fun generateRandomSaltBase64(): String {
    val salt = ByteArray(16)
    secureRandom.nextBytes(salt)
    return encodeBase64(salt)
  }

  fun generateChallengeNonce(): String {
    val nonce = ByteArray(24)
    secureRandom.nextBytes(nonce)
    return encodeBase64(nonce)
  }

  fun generateMemberId(): String {
    val bytes = ByteArray(12)
    secureRandom.nextBytes(bytes)
    return "om_" + bytes.joinToString("") { "%02x".format(it) }
  }

  fun deriveRoomKeyBytes(inviteCode: String, roomSaltBase64: String): ByteArray {
    val normalized = normalizeInviteCode(inviteCode)
    val salt = decodeBase64(roomSaltBase64)
    val spec = PBEKeySpec(normalized.toCharArray(), salt, PBKDF2_ITERATIONS, AES_KEY_BITS)
    val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
    return factory.generateSecret(spec).encoded
  }

  fun computeJoinProof(
    roomKeyBytes: ByteArray,
    roomId: String,
    challengeNonce: String,
    memberId: String,
  ): String {
    val mac = Mac.getInstance("HmacSHA256")
    mac.init(SecretKeySpec(roomKeyBytes, "HmacSHA256"))
    val input = "$roomId|$challengeNonce|$memberId".toByteArray(StandardCharsets.UTF_8)
    return encodeBase64(mac.doFinal(input))
  }

  fun verifyJoinProof(
    roomKeyBytes: ByteArray,
    roomId: String,
    challengeNonce: String,
    memberId: String,
    proofBase64: String,
  ): Boolean {
    val expected = decodeBase64(computeJoinProof(roomKeyBytes, roomId, challengeNonce, memberId))
    val actual = runCatching { decodeBase64(proofBase64) }.getOrNull() ?: return false
    return MessageDigest.isEqual(expected, actual)
  }

  data class EncryptedData(val ciphertextBase64: String, val ivBase64: String)

  fun encryptMessage(
    plaintext: String,
    roomKeyBytes: ByteArray,
    aadContext: String,
  ): EncryptedData {
    val iv = ByteArray(GCM_IV_BYTES)
    secureRandom.nextBytes(iv)
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    val keySpec = SecretKeySpec(roomKeyBytes, "AES")
    cipher.init(Cipher.ENCRYPT_MODE, keySpec, GCMParameterSpec(GCM_TAG_BITS, iv))
    cipher.updateAAD(aadContext.toByteArray(StandardCharsets.UTF_8))
    val ciphertext = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
    return EncryptedData(encodeBase64(ciphertext), encodeBase64(iv))
  }

  fun decryptMessage(
    ciphertextBase64: String,
    ivBase64: String,
    roomKeyBytes: ByteArray,
    aadContext: String,
  ): String? {
    return runCatching {
        val ciphertext = decodeBase64(ciphertextBase64)
        val iv = decodeBase64(ivBase64)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val keySpec = SecretKeySpec(roomKeyBytes, "AES")
        cipher.init(Cipher.DECRYPT_MODE, keySpec, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(aadContext.toByteArray(StandardCharsets.UTF_8))
        val plainBytes = cipher.doFinal(ciphertext)
        String(plainBytes, StandardCharsets.UTF_8)
      }
      .getOrNull()
  }

  fun getOrCreateIdentityPublicKeyBase64(): String {
    val keyPair = getOrCreateIdentityKeyPair()
    return encodeBase64(keyPair.public.encoded)
  }

  fun signEnvelopeCanonical(
    messageId: String,
    roomId: String,
    senderId: String,
    timestamp: Long,
    packetTypeName: String,
    payloadBody: String,
  ): String {
    val privateKey = getOrCreateIdentityKeyPair().private
    val canonical = canonicalString(messageId, roomId, senderId, timestamp, packetTypeName, payloadBody)
    val signer = Signature.getInstance("SHA256withECDSA")
    signer.initSign(privateKey)
    signer.update(canonical.toByteArray(StandardCharsets.UTF_8))
    return encodeBase64(signer.sign())
  }

  fun verifyEnvelopeSignature(envelope: WireEnvelope): Boolean {
    return runCatching {
        val pubBytes = decodeBase64(envelope.senderPublicKey)
        val pubKey: PublicKey =
          KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(pubBytes))
        val payloadBody = envelope.encryptedPayload ?: envelope.plainPayload ?: ""
        val canonical =
          canonicalString(
            envelope.messageId,
            envelope.roomId,
            envelope.senderId,
            envelope.timestamp,
            envelope.packetType.name,
            payloadBody,
          )
        val verifier = Signature.getInstance("SHA256withECDSA")
        verifier.initVerify(pubKey)
        verifier.update(canonical.toByteArray(StandardCharsets.UTF_8))
        verifier.verify(decodeBase64(envelope.signature))
      }
      .getOrDefault(false)
  }

  private fun canonicalString(
    messageId: String,
    roomId: String,
    senderId: String,
    timestamp: Long,
    packetTypeName: String,
    payloadBody: String,
  ): String = "$messageId|$roomId|$senderId|$timestamp|$packetTypeName|$payloadBody"

  @Synchronized
  private fun getOrCreateIdentityKeyPair(): KeyPair {
    val androidKeyStorePair =
      runCatching {
          val ks = KeyStore.getInstance(ANDROID_KEYSTORE)
          ks.load(null)
          val existing = ks.getEntry(KEYSTORE_ALIAS, null) as? KeyStore.PrivateKeyEntry
          if (existing != null) {
            KeyPair(existing.certificate.publicKey, existing.privateKey)
          } else {
            val kpg =
              KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, ANDROID_KEYSTORE)
            val spec =
              KeyGenParameterSpec.Builder(
                  KEYSTORE_ALIAS,
                  KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY,
                )
                .setDigests(KeyProperties.DIGEST_SHA256)
                .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                .build()
            kpg.initialize(spec)
            kpg.generateKeyPair()
          }
        }
        .getOrNull()

    if (androidKeyStorePair != null) return androidKeyStorePair

    // Software fallback strictly for non-KeyStore JVM test environments
    fallbackKeyPair?.let { return it }
    val kpg = KeyPairGenerator.getInstance("EC")
    kpg.initialize(ECGenParameterSpec("secp256r1"), secureRandom)
    return kpg.generateKeyPair().also { fallbackKeyPair = it }
  }

  /** Allows deterministic key injection in unit tests if needed. */
  internal fun setTestKeyPair(encodedPrivatePkcs8: ByteArray, encodedPublicX509: ByteArray) {
    val kf = KeyFactory.getInstance("EC")
    val priv: PrivateKey = kf.generatePrivate(PKCS8EncodedKeySpec(encodedPrivatePkcs8))
    val pub: PublicKey = kf.generatePublic(X509EncodedKeySpec(encodedPublicX509))
    fallbackKeyPair = KeyPair(pub, priv)
  }

  fun sanitizeFileName(rawName: String): String {
    val base = rawName.substringAfterLast('/').substringAfterLast('\\')
    val cleaned =
      base.replace(Regex("[^a-zA-Z0-9._\\- ]"), "_").trim().trimStart('.')
    return cleaned.ifBlank { "received_file_${System.currentTimeMillis()}" }.take(120)
  }

  fun resolveSafeFile(baseDir: File, fileName: String): File {
    if (!baseDir.exists()) baseDir.mkdirs()
    val safeName = sanitizeFileName(fileName)
    var candidate = File(baseDir, safeName)
    var counter = 1
    while (candidate.exists()) {
      val dotIdx = safeName.lastIndexOf('.')
      val nextName =
        if (dotIdx > 0) {
          "${safeName.substring(0, dotIdx)}_${counter}${safeName.substring(dotIdx)}"
        } else {
          "${safeName}_$counter"
        }
      candidate = File(baseDir, nextName)
      counter++
    }
    val baseCanonical = baseDir.canonicalFile.toPath()
    val targetCanonical = candidate.canonicalFile.toPath()
    require(targetCanonical.startsWith(baseCanonical)) {
      "Unsafe file path outside confined directory"
    }
    return candidate
  }

  fun sha256OfStream(inputStream: InputStream): String {
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(8192)
    var read: Int
    while (inputStream.read(buffer).also { read = it } != -1) {
      digest.update(buffer, 0, read)
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
  }

  private fun encodeBase64(bytes: ByteArray): String =
    Base64.encodeToString(bytes, Base64.NO_WRAP)

  private fun decodeBase64(str: String): ByteArray =
    Base64.decode(str, Base64.NO_WRAP)
}
