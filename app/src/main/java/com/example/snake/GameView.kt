package com.example.snake

import android.os.Bundle
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var gameView: GameView
    private lateinit var sfx: Sfx

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        sfx = Sfx(this)
        gameView = findViewById(R.id.gameView)

        val up: Button = findViewById(R.id.up)
        val down: Button = findViewById(R.id.down)
        val left: Button = findViewById(R.id.left)
        val right: Button = findViewById(R.id.right)

        up.setOnClickListener { gameView.turn(GameView.UP) }
        down.setOnClickListener { gameView.turn(GameView.DOWN) }
        left.setOnClickListener { gameView.turn(GameView.LEFT) }
        right.setOnClickListener { gameView.turn(GameView.RIGHT) }
    }

    override fun onResume() {
        super.onResume()
        gameView.resume()
    }

    override fun onPause() {
        super.onPause()
        gameView.pause()
        sfx.release()
    }
}package com.example.snake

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
        paint.style = Paint.Style.FILL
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
