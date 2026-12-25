package app.peko.focus

data class Phase(
    val durationMs: Long,
    val isFocus: Boolean
)

data class Session(
    val phases: List<Phase>,
    var index: Int = 0,
    var running: Boolean = false,
    var paused: Boolean = false,
    var endAt: Long = 0L,
    var remainingMs: Long = 0L
) {

    fun start(now: Long) {
        if (phases.isEmpty()) {
            finish()
            return
        }

        index = 0
        running = true
        paused = false
        remainingMs = 0L
        endAt = now + phases[index].durationMs
    }

    fun pause(now: Long) {
        if (!running) return

        remainingMs = (endAt - now).coerceAtLeast(0L)
        running = false
        paused = true
        endAt = 0L
    }

    fun resume(now: Long) {
        if (!paused) return

        if (remainingMs <= 0L) {
            advance(now)
            return
        }

        running = true
        paused = false
        endAt = now + remainingMs
        remainingMs = 0L
    }

    fun advance(now: Long) {
        if (!running) return

        index++

        if (index >= phases.size) {
            finish()
            return
        }

        endAt = now + phases[index].durationMs
        remainingMs = 0L
    }

    fun skip(now: Long) {
        if (!running && !paused) return

        if (paused) {
            running = true
            paused = false
        }

        endAt = now
        remainingMs = 0L
        advance(now)
    }

    fun finish() {
        running = false
        paused = false
        index = phases.size
        endAt = 0L
        remainingMs = 0L
    }
}
