package noonewastaken.klock.commands

fun readMasterPassword(): CharArray? {
    val console = System.console()
    if (console != null) return console.readPassword("Enter master password: ")

    print("Enter master password: ")
    System.out.flush()
    return readlnOrNull()?.toCharArray()
}
