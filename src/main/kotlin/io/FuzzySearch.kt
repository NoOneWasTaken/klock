package noonewastaken.klock.io

fun fuzzyMatch(query: String, target: String): Boolean {
    var i = 0
    val q = query.lowercase()
    val t = target.lowercase()
    for (char in t) {
        if (i < q.length && char == q[i]) i++
    }
    return i == q.length
}
