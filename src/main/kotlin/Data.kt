/** Запись о пользователе. */
data class User(
    val login: String,
    val saltHex: String,
    val passwordHashHex: String
)

/** Описание ресурса (права и лимит объёма). */
data class ResourceNode(
    val name: String,
    val maxVolume: Int
)

object Data {

    /** Пользователи. Пароли хранятся как SHA-256(password + salt), соль — hex. */
    // Пароли (для тестов):
    //   alice  -> qwerty
    //   bob    -> 12345
    //   carol  -> secret
    val users: List<User> = listOf(
        hashUser("alice", "qwerty"),
        hashUser("bob", "12345"),
        hashUser("carol", "secret")
    )

    private fun hashUser(login: String, password: String): User {
        val (salt, hash) = Security.hashPassword(password)
        return User(login, salt, hash)
    }

    fun findUser(login: String): User? = users.find { it.login == login }

    /**
     * Иерархия ресурсов.
     * Ключ — полный путь, например "A", "A.B", "A.B.C".
     * Значение — (максимальный объём, права пользователей).
     */
    data class ResourceDef(
        val maxVolume: Int,
        val permissions: Map<String, Permission>
    )

    val resources: Map<String, ResourceDef> = mapOf(
        // Корень A: alice может читать и писать, bob — только читать.
        "A" to ResourceDef(100, mapOf(
            "alice" to Permission(read = true, write = true),
            "bob" to Permission(read = true)
        )),
        // A.B: наследник A, добавляет права alice на execute.
        "A.B" to ResourceDef(50, mapOf(
            "alice" to Permission(execute = true)
        )),
        // A.B.C: максимальный объём 10, права наследуются.
        "A.B.C" to ResourceDef(10, emptyMap()),
        // D: доступен только carol.
        "D" to ResourceDef(200, mapOf(
            "carol" to Permission(read = true, write = true, execute = true)
        )),
        // D.E: лимит 20.
        "D.E" to ResourceDef(20, emptyMap())
    )

    /**
     * Возвращает суммарные права пользователя на ресурс с учётом наследования.
     * Права объединяются (OR) от корня к листу.
     * Если ресурса нет — null.
     */
    fun effectivePermission(login: String, path: String): Permission? {
        val segments = path.split(".")
        // Проверяем, что весь путь существует в resources.
        var current = ""
        val defs = mutableListOf<ResourceDef>()
        for (seg in segments) {
            current = if (current.isEmpty()) seg else "$current.$seg"
            val def = resources[current] ?: return null
            defs.add(def)
        }
        // Объединяем права по цепочке (родитель -> потомок).
        var acc = Permission()
        for (def in defs) {
            val p = def.permissions[login] ?: Permission()
            acc = acc.mergeWith(p)
        }
        return acc
    }

    /** Максимальный объём ресурса по пути (лист). */
    fun maxVolume(path: String): Int? = resources[path]?.maxVolume
}