package com.snake.two

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.view.SurfaceHolder
import android.view.SurfaceView
import kotlin.random.Random

class GameView(context: Context) : SurfaceView(context), SurfaceHolder.Callback {

    private val applesForLevel = { level: Int ->
        when {
            level == 1 -> 5
            level in 2..4 -> 10
            level in 5..8 -> 12
            level in 9..11 -> 15
            level in 12..15 -> 18
            level in 16..20 -> 20
            level in 21..25 -> 25
            level in 26..30 -> 28
            level in 31..35 -> 32
            level in 36..40 -> 36
            level in 41..45 -> 40
            else -> 45
        }
    }
    val MAX_LEVEL = 50

    private fun baseDelay(level: Int): Long {
        val start = 250L
        val min = 65L
        val step = (start - min) / (MAX_LEVEL - 1)
        return (start - step * (level - 1)).coerceAtLeast(min)
    }

    enum class Locale(val title: String, val bg: Int, val grid: Int) {
        LAWN("Газон", 0xFF3E7D2B.toInt(), 0xFF356B24.toInt()),
        DESERT("Пустыня", 0xFFC9A227.toInt(), 0xFFB79223.toInt()),
        ARCTIC("Арктика", 0xFF2E5A7A.toInt(), 0xFF27506C.toInt())
    }

    enum class Speed(val title: String, val factor: Float) {
        EASY("Легко", 1.35f),
        NORMAL("Средне", 1.0f),
        HARD("Сложно", 0.72f)
    }

    data class Cell(val x: Int, val y: Int)

    private val cols = 20
    private val rows = 20

    private var level = 1
    private var locale = Locale.LAWN
    private var speed = Speed.NORMAL
    private var skin = Shop.SKINS[0]

    private var snake = mutableListOf<Cell>()
    private var dir = Cell(1, 0)
    private var nextDir = Cell(1, 0)

    private var applesEaten = 0
    private var applesNeeded = 5
    private var hearts = 2
    private var extraHearts = 0
    private var consumedExtra = false
    var onProblems: (() -> Unit)? = null
    private val baseHearts = 2

    private var apple: Cell? = null
    private var appleSpawnAt = 0L
    private val appleLifeMs = 10_000L
    private val blinkMs = 5_000L

    private var orange: Cell? = null
    private var orangeSpawnAt = 0L
    private val orangeLifeMs = 12_000L
    private var orangesLeft = 15
    private var nextOrangeAt = 0L
    private val orangeIntervalMs = 30_000L

    // ---- Щит ----
    private var shieldUntil = 0L
    private val shieldMs = 10_000L
    private val shieldBlinkMs = 5_000L

    private var bomb: Cell? = null
    private var bombUntil = 0L
    private val bombLifeMs = 8_000L

    // ---- Босс ----
    var bossActive = false
    private var bossHp = 0
    private var bossHpMax = 0
    private var bossThrowAt = 0L
    private var bossIntervalMs = 15_000L
    private val obstacles = mutableListOf<Triple<Cell, Long, Int>>() // клетка, время исчезновения, тип

    // ---- Вид босса ----
    var bossDef: Bosses.BossDef? = null
        private set
    private var bossThrowAnimFrom = 0L      // когда началась анимация броска
    private var bossThrowAnimMs = 600L
    private var bossTarget: Cell? = null    // куда летит снаряд
    private var bossPulse = 0L              // пульсация после броска
    private val obstacleLifeMs = 7_000L

    private var running = true
    private var paused = false
    private var gameOver = false
    private var levelComplete = false

    // ---- Анимация проигрыша: змейка летит в экран и лижет ----
    private var deathAnim = false
    private var deathStart = 0L
    private val deathDuration = 2200L
  private var deathReported = false
    private var tongueLen = 0f

    private val handler = Handler(Looper.getMainLooper())
    private var lastStep = 0L

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shieldPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tonguePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rnd = Random(System.currentTimeMillis())

    var onStatus: ((String) -> Unit)? = null
    var onLevelComplete: ((Int) -> Unit)? = null
    var onGameOver: ((Int) -> Unit)? = null
    var onMessage: ((String) -> Unit)? = null
    var onApple: (() -> Unit)? = null
    var onHurt: (() -> Unit)? = null
    var onLose: (() -> Unit)? = null
    var onWin: (() -> Unit)? = null
    var onDeathAnim: (() -> Unit)? = null
    var onBossThrow: (() -> Unit)? = null

    init {
        holder.addCallback(this)
    }

    fun setSkin(s: Shop.Skin) {
        skin = s
        invalidate()
    }

    fun setExtraHearts(n: Int) {
        extraHearts = n.coerceIn(0, 9)
        refreshHeartsIfLevelStart()
    }

    private fun refreshHeartsIfLevelStart() {
        if (applesEaten == 0) hearts = baseHearts + extraHearts
        updateStatus()
    }

    fun configure(newLevel: Int, newLocale: Locale, newSpeed: Speed) {
        level = newLevel.coerceIn(1, MAX_LEVEL)
        locale = newLocale
        speed = newSpeed
        resetLevel()
    }

    private fun resetLevel() {
        applesNeeded = applesForLevel(level)
        applesEaten = 0
        hearts = baseHearts + extraHearts
        consumedExtra = false
        orangesLeft = 15
        bomb = null
        shieldUntil = 0L
        deathAnim = false
        deathReported = false

        snake = mutableListOf(Cell(cols / 2, rows / 2), Cell(cols / 2 - 1, rows / 2), Cell(cols / 2 - 2, rows / 2))
        dir = Cell(1, 0)
        nextDir = Cell(1, 0)

        apple = null
        orange = null
        obstacles.clear()
        setupBoss()
        levelComplete = false
        gameOver = false
        paused = false

        val now = System.currentTimeMillis()
        apple = freeCell()
        appleSpawnAt = now
        nextOrangeAt = now + orangeIntervalMs

        updateStatus()
    }

    /** Боссы стоят на 5,10,15...50 уровнях. Броски: с 15 секунд до 5 секунд. */
    private fun setupBoss() {
        obstacles.clear()
        bossActive = level % 5 == 0
        bossDef = Bosses.forLevel(level)
        bossThrowAnimFrom = 0L
        bossTarget = null
        if (!bossActive) {
            bossHp = 0
            bossHpMax = 0
            return
        }
        val index = level / 5                 // 1..10
        bossHpMax = 3 + index                 // прочность растёт
        bossHp = bossHpMax
        // Примерно 15с на первом боссе, 5с на десятом
        bossIntervalMs = (15_000L - (index - 1) * (10_000L / 9)).coerceAtLeast(5_000L)
        bossThrowAt = System.currentTimeMillis() + bossIntervalMs
    }

    fun bossTimeLeftMs(): Long = if (bossActive) (bossThrowAt - System.currentTimeMillis()).coerceAtLeast(0) else -1
    fun bossInfo(): Triple<Int, Int, Int>, Boolean> = Triple(bossHp, bossHpMax, bossActive)

    private fun updateStatus() {
        val shieldText = if (shieldActive()) "   🛡 ${shieldLeftMs() / 1000} с" else ""
        onStatus?.invoke("Уровень $level · ${locale.title}   Яблоки: $applesEaten/$applesNeeded   ♥ $hearts$shieldText")
    }

    fun turn(dx: Int, dy: Int) {
        if (deathAnim) return
        if (dx == -dir.x && dy == -dir.y) return
        if (dx == dir.x && dy == dir.y) return
        nextDir = Cell(dx, dy)
    }

    fun togglePause() { if (!deathAnim) paused = !paused }

    /** Пауза при уходе приложения в фон */
    fun pauseOnBackground() {
      if (!gameOver && !levelComplete && !deathAnim) paused = true
    }

    fun isPaused(): Boolean = paused
    fun restart() { configure(level, locale, speed) }
