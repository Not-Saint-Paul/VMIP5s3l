import java.security.MessageDigest
import java.security.SecureRandom

/** Хэширование паролей: SHA-256 + соль. */
object Security {

    /** Генерирует соль длиной 16 байт и возвращает пару (saltHex, hashHex). */
    fun hashPassword(password: String): Pair<String, String> {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        return Pair(salt.toHex(), hash(password, salt).toHex())
    }

    /** Хэширует пароль с заданной солью (hex-строка соли). */
    fun hashPassword(password: String, saltHex: String): String {
        return hash(password, saltHex.fromHex()).toHex()
    }

    /** Постоянное по времени сравнение хэшей. */
    fun verify(password: String, saltHex: String, expectedHashHex: String): Boolean {
        val actual = hashPassword(password, saltHex)
        return MessageDigest.isEqual(actual.toByteArray(), expectedHashHex.toByteArray())
    }

    private fun hash(password: String, salt: ByteArray): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt)
        digest.update(password.toByteArray(Charsets.UTF_8))
        return digest.digest()
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun String.fromHex(): ByteArray =
        chunked(2).map { it.toInt(16).toByte() }.toByteArray()
}