package per.goweii.wanandroid.core.util.timer

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.os.Message
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit

/**
 * 简易计时器（原 `Timer.java` 的 Kotlin 化）。
 */
class Timer private constructor() : Runnable {

    private var state = STATE_IDLE
    private var increase = false
    private var initial = 0L
    private var delay = 1000L
    private var time = 0L
    private var service: ScheduledExecutorService? = null
    private var listener: TimerListener? = null

    @SuppressLint("HandlerLeak")
    private val handler = object : Handler(Looper.getMainLooper()) {
        override fun handleMessage(msg: Message) {
            val l = listener ?: return
            when (msg.what) {
                WHAT_START -> l.onStart(time)
                WHAT_TICK -> l.onTick(time)
                WHAT_FINISH -> l.onFinish(time)
                WHAT_PAUSE -> l.onPause(time)
                WHAT_RESUME -> l.onResume(time)
            }
        }
    }

    fun setIncrease(increase: Boolean): Timer {
        this.increase = increase
        return this
    }

    fun initial(milliseconds: Long): Timer {
        initial = milliseconds
        return this
    }

    fun delay(milliseconds: Long): Timer {
        delay = milliseconds
        return this
    }

    fun listener(listener: TimerListener): Timer {
        this.listener = listener
        return this
    }

    fun start() {
        state = STATE_RUNNING
        val s = service
        if (s == null || s.isShutdown) {
            service = Executors.newScheduledThreadPool(1)
        }
        service!!.scheduleWithFixedDelay(this, delay, delay, TimeUnit.MILLISECONDS)
        time = initial
        handler.sendEmptyMessage(WHAT_START)
    }

    fun pause() {
        if (state == STATE_RUNNING) {
            state = STATE_PAUSE
            handler.sendEmptyMessage(WHAT_PAUSE)
        }
    }

    fun resume() {
        if (state == STATE_PAUSE) {
            state = STATE_RUNNING
            handler.sendEmptyMessage(WHAT_RESUME)
        }
    }

    fun finish() {
        state = STATE_FINISHING
        val s = service
        if (s != null && !s.isShutdown) {
            s.shutdown()
            service = null
        }
    }

    fun finishNow() {
        state = STATE_IDLE
        val s = service
        if (s != null && !s.isShutdown) {
            s.shutdownNow()
            service = null
        }
        handler.sendEmptyMessage(WHAT_FINISH)
    }

    override fun run() {
        when (state) {
            STATE_RUNNING -> {
                increaseTime()
                if (time > 0) handler.sendEmptyMessage(WHAT_TICK) else finishNow()
            }
            STATE_FINISHING -> {
                increaseTime()
                handler.sendEmptyMessage(WHAT_FINISH)
            }
        }
    }

    private fun increaseTime() {
        time += if (increase) delay else -delay
        if (time < 0) time = 0
    }

    interface TimerListener {
        fun onStart(time: Long)
        fun onTick(time: Long)
        fun onFinish(time: Long)
        fun onPause(time: Long)
        fun onResume(time: Long)
    }

    companion object {
        private const val STATE_IDLE = -1
        private const val STATE_RUNNING = 0
        private const val STATE_PAUSE = 1
        private const val STATE_FINISHING = 2

        private const val WHAT_START = 0
        private const val WHAT_TICK = 1
        private const val WHAT_FINISH = 2
        private const val WHAT_PAUSE = 3
        private const val WHAT_RESUME = 4

        @JvmStatic
        fun create(): Timer = Timer()
    }
}
