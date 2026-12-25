package app.peko.focus

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.EditText
import android.view.Gravity
import android.graphics.Typeface
import java.util.concurrent.TimeUnit

class MainActivity : Activity() {
    private lateinit var engine: FocusEngine
    private lateinit var status: TextView
    private lateinit var clock: TextView
    private lateinit var focusInput: EditText
    private lateinit var breakInput: EditText
    private lateinit var cyclesInput: EditText
    private val handler = Handler(Looper.getMainLooper())

    private val ticker = object : Runnable {
        override fun run() {
            engine.sync()
            render()
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        engine = FocusEngine(this)
        buildUi()
        handleBridgeIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleBridgeIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        handler.removeCallbacks(ticker)
        handler.post(ticker)
    }

    override fun onPause() {
        handler.removeCallbacks(ticker)
        super.onPause()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 36, 28, 24)
        }

        fun label(value: String, size: Float = 16f): TextView =
            TextView(this).apply {
                text = value
                textSize = size
                setPadding(0, 10, 0, 8)
            }

        root.addView(label("PEKO FOCUS", 28f).apply {
            setTypeface(null, Typeface.BOLD)
        })

        status = label("Ready", 20f)
        root.addView(status)

        clock = label("00:00", 42f)
        root.addView(clock)

        focusInput = EditText(this).apply {
            hint = "Focus minutes (25)"
            setText("25")
            inputType = 2
        }

        breakInput = EditText(this).apply {
            hint = "Break minutes (5)"
            setText("5")
            inputType = 2
        }

        cyclesInput = EditText(this).apply {
            hint = "Number of focus sessions (4)"
            setText("4")
            inputType = 2
        }

        root.addView(focusInput)
        root.addView(breakInput)
        root.addView(cyclesInput)

        root.addView(actionButton("Allow DND permission") {
            startActivity(
                Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            )
        })

        root.addView(actionButton("Start focus plan") { startPlan() })
        root.addView(actionButton("Pause") { engine.pause(); render() })
        root.addView(actionButton("Resume") { engine.resume(); render() })
        root.addView(actionButton("Skip phase") { engine.skip(); render() })
        root.addView(actionButton("Stop session") { engine.stop(); render() })

        root.addView(label(
            "PEKO Focus controls Do Not Disturb only while a focus phase is active."
        ))

        setContentView(root)
    }

    private fun actionButton(text: String, action: () -> Unit): Button =
        Button(this).apply {
            this.text = text
            setOnClickListener { action() }
        }

    private fun startPlan() {
        if (!engine.hasDndPermission()) {
            startActivity(
                Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            )
            return
        }

        val focus = focusInput.text.toString().toLongOrNull() ?: 25L
        val breakTime = breakInput.text.toString().toLongOrNull() ?: 5L
        val cycles = (cyclesInput.text.toString().toIntOrNull() ?: 4)
            .coerceIn(1, 20)

        if (focus !in 1..1440 || breakTime !in 1..1440) {
            status.text = "Enter durations from 1 to 1440 minutes"
            return
        }

        val plan = mutableListOf<Phase>()

        repeat(cycles) { index ->
            plan += Phase(TimeUnit.MINUTES.toMillis(focus), true)

            if (index != cycles - 1) {
                plan += Phase(TimeUnit.MINUTES.toMillis(breakTime), false)
            }
        }

        engine.start(plan)
        render()
    }

    private fun render() {
        val s = engine.load()

        status.text = engine.displayStatus()

        val remaining = when {
            s.running -> (s.endAt - System.currentTimeMillis())
                .coerceAtLeast(0L)
            s.paused -> s.remainingMs
            else -> 0L
        }

        val minutes = TimeUnit.MILLISECONDS.toMinutes(remaining)
        val seconds = TimeUnit.MILLISECONDS.toSeconds(remaining) % 60

        clock.text = "%02d:%02d".format(minutes, seconds)
    }

    private fun handleBridgeIntent(intent: Intent?) {
        if (intent?.data?.scheme != "peko") return

        when (intent.data?.host) {
            "focus" -> {
                val action = intent.data?.pathSegments?.firstOrNull()

                when (action) {
                    "start" -> startPlan()
                    "pause" -> engine.pause()
                    "resume" -> engine.resume()
                    "stop" -> engine.stop()
                    "skip" -> engine.skip()
                }

                render()
            }
        }
    }
}
