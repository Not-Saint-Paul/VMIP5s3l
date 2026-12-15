/** Действия над ресурсом. */
enum class Action {
    READ, WRITE, EXECUTE;

    companion object {
        fun fromString(s: String): Action? = when (s.lowercase()) {
            "read" -> READ
            "write" -> WRITE
            "execute" -> EXECUTE
            else -> null
        }
    }
}

/** Права доступа пользователя к конкретному ресурсу. */
data class Permission(
    val read: Boolean = false,
    val write: Boolean = false,
    val execute: Boolean = false
) {
    fun allows(action: Action): Boolean = when (action) {
        Action.READ -> read
        Action.WRITE -> write
        Action.EXECUTE -> execute
    }

    fun mergeWith(child: Permission): Permission = Permission(
        read = read || child.read,
        write = write || child.write,
        execute = execute || child.execute
    )
}