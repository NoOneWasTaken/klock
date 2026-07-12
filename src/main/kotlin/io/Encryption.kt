package noonewastaken.klock.io

import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters

import java.util.Base64
import javax.crypto.Cipher
import java.security.SecureRandom
import javax.crypto.spec.SecretKeySpec
import javax.crypto.spec.GCMParameterSpec

object Argon2Config {
    const val POW_OF_TWO = 16
    const val ITERATIONS = 3
    const val PARALLELISM = 4
}

fun deriveKey(password: CharArray, salt: ByteArray, memoryPowOfTwo: Int, iterations: Int, parallelism: Int): ByteArray {
    val params = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
        .withSalt(salt)
        .withMemoryPowOfTwo(memoryPowOfTwo)
        .withIterations(iterations)
        .withParallelism(parallelism)
        .build()

    val generator = Argon2BytesGenerator()
    generator.init(params)

    val result = ByteArray(32)
    generator.generateBytes(password, result)

    return result
}

fun generateSalt(): ByteArray {
    val salt = ByteArray(16)
    SecureRandom().nextBytes(salt)
    return salt
}

// Character set for generated passwords: A-Z, a-z, 0-9, and a handful of symbols.
private val PASSWORD_ALPHABET =
    ("ABCDEFGHIJKLMNOPQRSTUVWXYZ" +
            "abcdefghijklmnopqrstuvwxyz" +
            "0123456789" +
            "!@#%^&*()-_=+?").toCharArray()

fun generatePassword(length: Int = 20): String {
    val random = SecureRandom()
    return buildString {
        repeat(length) {
            append(PASSWORD_ALPHABET[random.nextInt(PASSWORD_ALPHABET.size)])
        }
    }
}

fun generateNonce(): ByteArray {
    val nonce = ByteArray(12)
    SecureRandom().nextBytes(nonce)
    return nonce
}

fun encodeBase64(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)
fun decodeBase64(str: String): ByteArray = Base64.getDecoder().decode(str)

fun encrypt(plaintext: ByteArray, key: ByteArray, nonce: ByteArray): ByteArray {
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    val secretKey = SecretKeySpec(key, "AES")

    val gcmSpec = GCMParameterSpec(128, nonce)
    cipher.init(Cipher.ENCRYPT_MODE, secretKey, gcmSpec)
    return cipher.doFinal(plaintext)
}

fun decrypt(ciphertext: ByteArray, key: ByteArray, nonce: ByteArray): ByteArray {
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    val secretKey = SecretKeySpec(key, "AES")

    val gcmSpec = GCMParameterSpec(128, nonce)
    cipher.init(Cipher.DECRYPT_MODE, secretKey, gcmSpec)
    return cipher.doFinal(ciphertext)
}