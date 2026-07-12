package noonewastaken.klock.ANSI

private const val RESET = "\u001B[0m"

private const val BOLD = "\u001B[1m"
private const val DIM = "\u001B[2m"
private const val UNDERLINE = "\u001B[4m"
private const val STRIKE = "\u001B[9m"

private const val RED = "\u001B[31m"
private const val GREEN = "\u001B[32m"
private const val YELLOW = "\u001B[33m"
private const val BLUE = "\u001B[34m"
private const val MAGENTA = "\u001B[35m"
private const val CYAN = "\u001B[36m"
private const val WHITE = "\u001B[37m"

private const val BRIGHT_RED = "\u001B[91m"
private const val BRIGHT_GREEN = "\u001B[92m"
private const val BRIGHT_YELLOW = "\u001B[93m"
private const val BRIGHT_CYAN = "\u001B[96m"
private const val BRIGHT_WHITE = "\u001B[97m"

fun red(text: String) = "$RED$text$RESET"
fun green(text: String) = "$GREEN$text$RESET"
fun yellow(text: String) = "$YELLOW$text$RESET"
fun blue(text: String) = "$BLUE$text$RESET"
fun magenta(text: String) = "$MAGENTA$text$RESET"
fun cyan(text: String) = "$CYAN$text$RESET"
fun white(text: String) = "$WHITE$text$RESET"

fun brightRed(text: String) = "$BRIGHT_RED$text$RESET"
fun brightGreen(text: String) = "$BRIGHT_GREEN$text$RESET"
fun brightYellow(text: String) = "$BRIGHT_YELLOW$text$RESET"
fun brightCyan(text: String) = "$BRIGHT_CYAN$text$RESET"
fun brightWhite(text: String) = "$BRIGHT_WHITE$text$RESET"

fun bold(text: String) = "$BOLD$text$RESET"
fun dim(text: String) = "$DIM$text$RESET"
fun underline(text: String) = "$UNDERLINE$text$RESET"
fun strike(text: String) = "$STRIKE$text$RESET"