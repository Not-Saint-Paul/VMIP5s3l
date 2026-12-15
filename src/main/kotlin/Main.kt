import kotlinx.cli.*
import kotlin.system.exitProcess

object ExitCodes {
    const val OK = 0
    const val HELP = 1
    const val BAD_PASSWORD = 2
    const val BAD_LOGIN = 3
    const val UNKNOWN_ACTION = 4
    const val NO_ACCESS = 5
    const val NO_RESOURCE = 6
    const val BAD_FORMAT = 7
    const val VOLUME_EXCEEDED = 8
}

private val RESOURCE_NAME_REGEX = Regex("^[A-Za-z0-9_]{1,20}$")

fun main(args: Array<String>) {
    val code = run(args)
    exitProcess(code)
}

fun run(args: Array<String>): Int {
    // Если передан -h/--help — показываем справку и код 1.
    if (args.contains("-h") || args.contains("--help")) {
        printHelp()
        return ExitCodes.HELP
    }

    val parser = ArgParser("lab1")
    val login by parser.option(ArgType.String, shortName = "l", fullName = "login", description = "Логин пользователя")
    val password by parser.option(ArgType.String, shortName = "p", fullName = "password", description = "Пароль")
    val actionStr by parser.option(ArgType.String, shortName = "a", fullName = "action", description = "Действие: read | write | execute")
    val resource by parser.option(ArgType.String, shortName = "r", fullName = "resource", description = "Путь до ресурса (A.B.C)")
    val volume by parser.option(ArgType.Int, shortName = "v", fullName = "volume", description = "Запрашиваемый объём (целое число)")

    try {
        parser.parse(args)
    } catch (e: Exception) {
        printHelp()
        return ExitCodes.BAD_FORMAT
    }

    // Все параметры обязательны.
    if (login == null || password == null || actionStr == null || resource == null || volume == null) {
        printHelp()
        return ExitCodes.BAD_FORMAT
    }

    // Проверка формата ресурса.
    val path = resource!!
    if (!isValidResourcePath(path)) {
        return ExitCodes.BAD_FORMAT
    }

    // Проверка объёма (неотрицательный).
    val vol = volume!!
    if (vol < 0) {
        return ExitCodes.BAD_FORMAT
    }

    // Проверка действия.
    val action = Action.fromString(actionStr!!)
        ?: return ExitCodes.UNKNOWN_ACTION

    // Проверка логина.
    val user = Data.findUser(login!!)
        ?: return ExitCodes.BAD_LOGIN

    // Проверка пароля.
    if (!Security.verify(password!!, user.saltHex, user.passwordHashHex)) {
        return ExitCodes.BAD_PASSWORD
    }

    // Проверка существования ресурса.
    val maxVol = Data.maxVolume(path)
        ?: return ExitCodes.NO_RESOURCE

    // Проверка прав доступа (с учётом наследования).
    val permission = Data.effectivePermission(user.login, path)
        ?: return ExitCodes.NO_RESOURCE

    if (!permission.allows(action)) {
        return ExitCodes.NO_ACCESS
    }

    // Проверка объёма.
    if (vol > maxVol) {
        return ExitCodes.VOLUME_EXCEEDED
    }

    return ExitCodes.OK
}

/** Проверяет корректность пути: A.A8B.C.f_d */
private fun isValidResourcePath(path: String): Boolean {
    if (path.isEmpty()) return false
    val segments = path.split(".")
    if (segments.any { it.isEmpty() }) return false
    return segments.all { RESOURCE_NAME_REGEX.matches(it) }
}

fun printHelp() {
    println(
        """
        |Использование: java -jar app.jar --login <login> --password <password> --action <read|write|execute> --resource <A.B.C> --volume <N>
        |
        |Параметры:
        |  -l, --login     Логин пользователя
        |  -p, --password  Пароль пользователя
        |  -a, --action    Действие над ресурсом: read, write, execute
        |  -r, --resource  Путь до ресурса (сегменты через точку, каждый <= 20 символов: A-Za-z0-9_)
        |  -v, --volume    Запрашиваемый объём ресурса (целое число >= 0)
        |  -h, --help      Показать эту справку
        |
        |Коды ответа:
        |  0 - успешное выполнение
        |  1 - запрошена справка
        |  2 - неверный пароль
        |  3 - неверный логин
        |  4 - неизвестное действие над ресурсом
        |  5 - нет доступа
        |  6 - несуществующий ресурс
        |  7 - некорректный формат ресурса или объёма
        |  8 - превышение максимального объёма
        """.trimMargin()
    )
}