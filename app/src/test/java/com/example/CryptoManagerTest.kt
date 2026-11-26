package com.example

import com.example.model.RoomType
import com.example.model.WireEnvelope
import com.example.model.WirePacketType
import com.example.security.CryptoManager
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CryptoManagerTest {

  private val crypto = CryptoManager()

  @Test
  fun `invite code generation produces valid unique 10-char formatted codes`() {
    val c1 = crypto.generateSecureInviteCode()
    val c2 = crypto.generateSecureInviteCode()
    assertTrue(crypto.isValidInviteCodeFormat(c1))
    assertTrue(crypto.isValidInviteCodeFormat(c2))
    assertNotEquals(c1, c2)
    assertFalse(crypto.isValidInviteCodeFormat("SHORT"))
    assertFalse(crypto.isValidInviteCodeFormat("12345-0000I")) // '0' and 'I' excluded
  }

  @Test
  fun `aes gcm encryption round trip and aad tamper detection`() {
    val code = crypto.generateSecureInviteCode()
    val salt = crypto.generateRandomSaltBase64()
    val key = crypto.deriveRoomKeyBytes(code, salt)
    val aad = "room_1|sender_1|msg_1"
    val encrypted = crypto.encryptMessage("Meet at Sector 4", key, aad)

    val decrypted =
      crypto.decryptMessage(encrypted.ciphertextBase64, encrypted.ivBase64, key, aad)
    assertEquals("Meet at Sector 4", decrypted)

    // Wrong AAD must fail authentication
    val tampered =
      crypto.decryptMessage(
        encrypted.ciphertextBase64,
        encrypted.ivBase64,
        key,
        "room_1|attacker|msg_1",
      )
    assertNull(tampered)
  }

  @Test
  fun `hmac challenge response proof verifies valid code and rejects wrong code`() {
    val realCode = crypto.generateSecureInviteCode()
    val wrongCode = crypto.generateSecureInviteCode()
    val salt = crypto.generateRandomSaltBase64()
    val nonce = crypto.generateChallengeNonce()

    val joinerKey = crypto.deriveRoomKeyBytes(realCode, salt)
    val proof = crypto.computeJoinProof(joinerKey, "room_x", nonce, "member_a")

    val hostKey = crypto.deriveRoomKeyBytes(realCode, salt)
    assertTrue(crypto.verifyJoinProof(hostKey, "room_x", nonce, "member_a", proof))

    val wrongKey = crypto.deriveRoomKeyBytes(wrongCode, salt)
    assertFalse(crypto.verifyJoinProof(wrongKey, "room_x", nonce, "member_a", proof))
  }

  @Test
  fun `ecdsa signature detects payload tampering`() {
    val pubKey = crypto.getOrCreateIdentityPublicKeyBase64()
    val sig =
      crypto.signEnvelopeCanonical(
        messageId = "m1",
        roomId = "r1",
        senderId = "s1",
        timestamp = 123456L,
        packetTypeName = WirePacketType.CHAT_MESSAGE.name,
        payloadBody = "cipher_text",
      )
    val validEnv =
      WireEnvelope(
        messageId = "m1",
        roomId = "r1",
        roomType = RoomType.GROUP,
        senderId = "s1",
        senderName = "Alice",
        senderPublicKey = pubKey,
        timestamp = 123456L,
        packetType = WirePacketType.CHAT_MESSAGE,
        encryptedPayload = "cipher_text",
        iv = "iv",
        signature = sig,
      )
    assertTrue(crypto.verifyEnvelopeSignature(validEnv))

    val tamperedEnv = validEnv.copy(senderId = "impersonator")
    assertFalse(crypto.verifyEnvelopeSignature(tamperedEnv))
  }

  @Test
  fun `safe file resolution blocks path traversal`() {
    val base = File(System.getProperty("java.io.tmpdir"), "om_safe_test_${System.nanoTime()}")
    val resolved = crypto.resolveSafeFile(base, "../../etc/passwd")
    assertNotNull(resolved)
    assertTrue(resolved.canonicalFile.toPath().startsWith(base.canonicalFile.toPath()))
    assertFalse(resolved.name.contains(".."))
    base.deleteRecursively()
  }
}
