package com.example.snake

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.random.Random

class GameView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    companion object {
        const val UP = 0
        const val DOWN = 1
        const val LEFT = 2
        const val RIGHT = 3
    }

    private val cols = 20
    private val rows = 28
    private val handler = Handler(Looper.getMainLooper())

    private val snake = ArrayDeque<Pair<Int, Int>>()
    private var foodX = 0
    private var foodY = 0
    private var dir = DOWN
    private var nextDir = DOWN
    private var score = 0
    private var alive = true
    private var running = false

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var cell = 0f

    var onScore: ((Int) -> Unit)? = null

    private val tick = object : Runnable {
        override fun run() {
            if (running) {
                step()
                invalidate()
                handler.postDelayed(this, 120)
            }
        }
    }

    init {
        paint.isStyle = Paint.Style.FILL
        reset()
    }

    fun pause() {
        running = false
        handler.removeCallbacks(tick)
    }

    fun resume() {
        if (!running) {
            running = true
            handler.post(tick)
        }
    }

    private fun reset() {
        snake.clear()
        snake.addLast(Pair(cols / 2, rows / 2))
        snake.addLast(Pair(cols / 2, rows / 2 - 1))
        dir = DOWN
        nextDir = DOWN
        score = 0
        alive = true
        placeFood()
    }

    private fun placeFood() {
        do {
            foodX = Random.nextInt(cols)
            foodY = Random.nextInt(rows)
        } while (snake.any { it.first == foodX && it.second == foodY })
    }

    fun turn(newDir: Int) {
        // запрещаем разворот на 180°
        val opposite = when (newDir) {
            UP -> DOWN
            DOWN -> UP
            LEFT -> RIGHT
            else -> LEFT
        }
        if (newDir != opposite) nextDir = newDir
    }

    private fun step() {
        dir = nextDir
        val head = snake.first()
        val nx = head.first + when (dir) {
            UP -> 0
            DOWN -> 0
            LEFT -> -1
            else -> 1
        }
        val ny = head.second + when (dir) {
            UP -> -1
            DOWN -> 1
            else -> 0
        }

        if (nx < 0 || nx >= cols || ny < 0 || ny >= rows || snake.any { it.first == nx && it.second == ny }) {
            alive = false
            running = false
            return
        }

        snake.addFirst(Pair(nx, ny))
        if (nx == foodX && ny == foodY) {
            score++
            onScore?.invoke(score)
            placeFood()
        } else {
            snake.removeLast()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        cell = (w / cols).toFloat()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.parseColor("#111827"))

        val drawH = (rows * cell).toInt()
        val top = ((height - drawH) / 2).coerceAtLeast(0)

        // еда
        paint.color = Color.parseColor("#EF4444")
        canvas.drawRect(
            foodX * cell, top + foodY * cell,
            (foodX + 1) * cell - 2, top + (foodY + 1) * cell - 2, paint
        )

        // змея
        paint.color = if (alive) Color.parseColor("#22C55E") else Color.parseColor("#6B7280")
        for (i in snake.indices) {
            val c = snake[i]
            val shade = if (i == 0) 1.0f else 0.65f
            paint.color = Color.parseColor(if (i == 0) "#22C55E" else "#16A34A")
            canvas.drawRect(
                c.first * cell, top + c.second * cell,
                (c.first + 1) * cell - 2, top + (c.second + 1) * cell - 2, paint
            )
        }

        if (!alive) {
            paint.color = Color.WHITE
            paint.textSize = cell * 1.6f
            paint.textAlign = Paint.Align.CENTER
            canvas.drawText("Game Over", width / 2f, height / 2f, paint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN) {
            val x = event.x
            val y = event.y
            when {
                x < width / 3f && y < height / 2f -> turn(LEFT)
                x > 2 * width / 3f && y < height / 2f -> turn(RIGHT)
                y < height / 2f -> turn(UP)
                else -> turn(DOWN)
            }
            return true
        }
        return super.onTouchEvent(event)
    }
}
