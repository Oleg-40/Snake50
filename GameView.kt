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
        private val tick = object : Runnable {
        override fun run() {
            if (running) {
                if (!paused && !gameOver && !levelComplete && !deathAnim) step()
                if (deathAnim) tickDeathAnim()
                invalidate()
                handler.postDelayed(this, 33)
            }
        }
    }

    private fun delay(): Long = (baseDelay(level) * speed.factor).toLong()

    private fun step() {
        val now = System.currentTimeMillis()
        if (now - lastStep < delay()) return
        lastStep = now

        dir = nextDir
        val head = snake.first()
        val newHead = Cell(head.x + dir.x, head.y + dir.y)

        if (newHead.x !in 0 until cols || newHead.y !in 0 until rows) {
            hit("Стена!")
            return
        }
        if (snake.contains(newHead)) {
            hit("Своё тело!")
            return
        }
        val hitObstacle = obstacles.firstOrNull { it.first == newHead }
        if (hitObstacle != null) {
            obstacles.remove(hitObstacle)
            hit("Препятствие!")
            return
        }
        if (bomb != null && newHead == bomb) {
            bomb = null
            hit("Бомба!")
            return
        }

        snake.add(0, newHead)

        var grew = false

        if (newHead == apple) {
            applesEaten++
            grew = true
            apple = null
            onApple?.invoke()
            if (applesEaten >= applesNeeded) {
                levelComplete = true
                onWin?.invoke()
                onLevelComplete?.invoke(level)
                updateStatus()
                return
            }
            spawnApple()
        } else if (orange != null && newHead == orange) {
            orange = null
            grew = true
            when (rnd.nextInt(4)) {
                0 -> {
                    val cap = baseHearts + extraHearts
                    if (hearts < cap) { hearts++; onProblems()?.invoke(); onMessage?.invoke("Сердечко! +1 ♥") }
                    else onMessage?.invoke("Сердечко! Но их уже максимум")
                }
                1 -> {
                    if (isShielded()) onMessage?.invoke("Яд, но щит спас!")
                    else { hearts--; onHurt?.invoke(); onMessage?.invoke("Яд! −1 ♥") }
                }
                2 -> {
                    if (isShielded()) onMessage?.invoke("Бомба, но щит спас!")
                    else {
                        bomb = freeCell()
                        bombUntil = now + bombLifeMs
                        onHurt?.invoke()
                        onMessage?.invoke("Бомба на поле!")
                    }
                }
                else -> {
                    shieldUntil = now + shieldMs
                    onMessage?.invoke("Щит на 10 секунд!")
                }
            }
            updateStatus()
            if (hearts <= 0) { startDeathAnim(); return }
        }

        if (!grew) snake.removeAt(snake.lastIndex)

        if (apple != null && now - appleSpawnAt > appleLifeMs) spawnApple()
        if (orange != null && now - orangeSpawnAt > orangeLifeMs) orange = null
        if (bomb != null && now > bombUntil) bomb = null

        if (orange == null && orangesLeft > 0 && now >= nextOrangeAt) {
            orange = freeCell()
            orangeSpawnAt = now
            orangesLeft--
            nextOrangeAt = now + orangeIntervalMs
        }

        // босс бросает препятствия
        if (bossActive && now >= bossThrowAt) {
            val count = if (level >= 41) 2 else 1
            val type = bossDef?.projectile ?: rnd.nextInt(3)
            repeat(count) {
                if (bossHp > 0) {
                    val c = freeCell()
                    obstacles.add(Triple(c, now + obstacleLifeMs, type))
                    bossTarget = c
                    bossHp--
                }
            }
            bossThrowAnimFrom = now
            bossPulse = now
            bossThrowAt = now + bossIntervalMs
            onBossThrow?.invoke()
            if (bossHp <= 0) {
                bossActive = false
                obstacles.clear()
                onMessage?.invoke("Босс побеждён!")
            }
        }

        // препятствия исчезают
        obstacles.removeAll { it.second < now }

        updateStatus()
    }

    private fun isShielded(): Boolean = System.currentTimeMillis() < shieldUntil

    fun shieldLeftMs(): Long = (shieldUntil - System.currentTimeMillis()).coerceAtLeast(0)
    fun shieldActive(): Boolean = shieldLeftMs() > 0

    private fun hit(reason: String) {
        if (isShielded()) {
            onMessage?.invoke("$reason Но щит выдержал!")
            // отбрасываем змейку в центр, чтобы не застрять
            snake = mutableListOf(Cell(cols / 2, rows / 2), Cell(cols / 2 - 1, rows / 2), Cell(cols / 2 - 2, rows / 2))
            dir = Cell(1, 0)
            nextDir = Cell(1, 0)
            return
        }
        hearts--
        if (extraHearts > 0 && hearts < baseHearts + extraHearts && !consumedExtra) {
            consumedExtra = true
            onProblems?.invoke()
        }
        onHurt?.invoke()
        onMessage?.invoke(reason)
        updateStatus()
        if (hearts <= 0) {
            startDeathAnim()
        } else {
            snake = mutableListOf(Cell(cols / 2, rows / 2), Cell(cols / 2 - 1, rows / 2), Cell(cols / 2 - 2, rows / 2))
            dir = Cell(1, 0)
            nextDir = Cell(1, 0)
        }
    }

    private fun startDeathAnim() {
        if (deathAnim) return
        deathAnim = true
        deathStart = System.currentTimeMillis()
        tongueLen = 0f
        onDeathAnim?.invoke()
        onLose?.invoke()
    }

    private fun tickDeathAnim() {
        val elapsed = System.currentTimeMillis() - deathStart
        // Язык выезжает во второй половине анимации
        val half = deathDuration / 2
        tongueLen = if (elapsed > half) {
            ((elapsed - half).toFloat() / half).coerceIn(0f, 1f)
        } else 0f

        if (elapsed >= deathDuration && !deathReported) {
            deathReported = true
            gameOver = true
            deathAnim = false
            onGameOver?.invoke(level)
        }
    }

    private fun spawnApple() {
        apple = freeCell()
        appleSpawnAt = System.currentTimeMillis()
    }

    private fun freeCell(): Cell {
        var c: Cell
        var guard = 0
        do {
            c = Cell(rnd.nextInt(cols), rnd.nextInt(rows))
            guard++
        } while (guard < 500 && (snake.contains(c) || c == apple || c == orange || c == bomb))
        return c
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        handler.post(tick)
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {}

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        running = false
        handler.removeCallbacks(tick)
    }
        override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val cell = minOf(w / cols, h / rows)
        val offX = (w - cell * cols) / 2f
        val offY = (h - cell * rows) / 2f

        canvas.drawColor(locale.bg)

        paint.color = locale.grid
        paint.style = Paint.Style.FILL
        for (x in 0 until cols) for (y in 0 until rows) {
            if ((x + y) % 2 == 0) {
                canvas.drawRect(offX + x * cell, offY + y * cell, offX + (x + 1) * cell, offY + (y + 1) * cell, paint)
            }
        }

        paint.color = skin.bodyColor
        for (c in snake) drawCell(canvas, c, cell, offX, offY, 0.08f)

        paint.color = skin.headColor
        drawCell(canvas, snake.first(), cell, offX, offY, 0.16f)

        // щит: кольцо вокруг головы, мигает последние 5 секунд
        if (shieldActive()) {
            val leftMs = shieldLeftMs()
            val blink = leftMs < shieldBlinkMs && (System.currentTimeMillis() / 200) % 2 == 0L
            if (!blink) {
                shieldPaint.color = 0xFF64B5F6.toInt()
                shieldPaint.style = Paint.Style.STROKE
                shieldPaint.strokeWidth = cell * 0.14f
                val head = snake.first()
                canvas.drawCircle(
                    offX + (head.x + 0.5f) * cell,
                    offY + (head.y + 0.5f) * cell,
                    cell * 0.72f,
                    shieldPaint
                )
            }
        }

        apple?.let {
            val age = System.currentTimeMillis() - appleSpawnAt
            val blink = age > appleLifeMs - blinkMs && (age / 250) % 2 == 0L
            if (!blink) {
                paint.color = 0xFFE53935.toInt()
                drawCell(canvas, it, cell, offX, offY, 0.14f)
            }
        }

        orange?.let {
            paint.color = 0xFFFFA000.toInt()
            drawCell(canvas, it, cell, offX, offY, 0.14f)
        }

        bomb?.let {
            paint.color = 0xFF212121.toInt()
            drawCell(canvas, it, cell, offX, offY, 0.06f)
        }

        // препятствия от босса: 0-камень, 1-лёд, 2-шип
        for (o in obstacles) {
            paint.color = when (o.third) {
                0 -> 0xFF795548.toInt()
                1 -> 0xFF4FC3F7.toInt()
                else -> 0xFF9E9E9E.toInt()
            }
            drawCell(canvas, o.first, cell, offX, offY, 0.10f)
        }

        // босс: фигура слева сверху, полоска здоровья, снаряд в полёте
        if (bossActive) drawBoss(canvas, cell, offX, offY)

        // ---- Анимация смерти ----
        if (deathAnim) {
            drawDeathAnim(canvas, w, h, cell, offX, offY)
            return
        }

        if (paused || gameOver || levelComplete) {
            paint.color = 0xAA000000.toInt()
            canvas.drawRect(0f, 0f, w, h, paint)
            paint.color = Color.WHITE
            paint.textSize = cell * 0.9f
            paint.textAlign = Paint.Align.CENTER
            val text = when {
                levelComplete -> if (level >= MAX_LEVEL) "ПОБЕДА!" else "Уровень пройден"
                gameOver -> "Игра окончена"
                else -> "Пауза"
            }
            canvas.drawText(text, w / 2f, h / 2f, paint)
        }
    }

    /**
     * Змейка летит в экран: голова растёт из центра к зрителю,
     * затем выезжает розовый язык и «облизывает» низ экрана.
     */
    private fun drawDeathAnim(canvas: Canvas, w: Float, h: Float, cell: Float, offX: Float, offY: Float) {
        val elapsed = (System.currentTimeMillis() - deathStart).toFloat()
        val t = (elapsed / deathDuration).coerceIn(0f, 1f)

        // затемнение
        paint.color = (0x88 * t).toInt().shl(24)
        canvas.drawRect(0f, 0f, w, h, paint)

        // рост головы: 1x -> 6x, с ускорением
        val grow = 1f + (t * 6f) * (t * 6f) / 6f
        val headCX = w / 2f
        val headCY = h / 2f
        val baseSize = cell * 0.9f
        val size = baseSize * grow

        // язык рисуем до головы, чтобы он выходил из-под неё
        if (tongueLen > 0f) {
            tonguePaint.color = 0xFFFF4081.toInt()
            tonguePaint.style = Paint.Style.FILL
            val tongueW = size * 0.35f
            val tongueH = h * 0.55f * tongueLen
            val path = Path()
            path.addRoundRect(
                RectF(headCX - tongueW / 2f, headCY, headCX + tongueW / 2f, headCY + tongueH),
                tongueW / 2f, tongueW / 2f, Path.Direction.CW
            )
            canvas.drawPath(path, tonguePaint)

            // след от «лизка» — растекающееся пятно
            tonguePaint.color = (0x66FFFFFF * (1f - t * 0.3f)).toInt()
            canvas.drawOval(
                RectF(headCX - w * 0.35f, headCY + tongueH - h * 0.12f,
                    headCX + w * 0.35f, headCY + tongueH + h * 0.12f),
                tonguePaint
            )
        }

        // голова
        paint.color = skin.headColor
        canvas.drawRoundRect(
            RectF(headCX - size / 2f, headCY - size / 2f, headCX + size / 2f, headCY + size / 2f),
            size * 0.25f, size * 0.25f, paint
        )

        // глаза — чем ближе, тем больше
        paint.color = Color.BLACK
        val eyeR = size * 0.13f
        val eyeDX = size * 0.22f
        canvas.drawCircle(headCX - eyeDX, headCY - size * 0.15f, eyeR, paint)
        canvas.drawCircle(headCX + eyeDX, headCY - size * 0.15f, eyeR, paint)

        // зрачки «смотрят на зрителя»
        paint.color = Color.WHITE
        canvas.drawCircle(headCX - eyeDX, headCY - size * 0.15f, eyeR * 0.45f, paint)
        canvas.drawCircle(headCX + eyeDX, headCY - size * 0.15f, eyeR * 0.45f, paint)
    }

    // ================= БОСС: ФИГУРА И АНИМАЦИЯ =================
    private fun drawBoss(canvas: Canvas, cell: Float, offX: Float, offY: Float) {
        val def = bossDef ?: return
        val now = System.currentTimeMillis()

        val s = cell * 2.6f
        val bx = offX + cell * 0.6f
        val by = offY + cell * 0.5f

        val thrown = bossThrowAnimFrom
        val t = if (thrown == 0L) 0f else ((now - thrown).toFloat() / bossThrowAnimMs).coerceIn(0f, 1f)

        val lunge = if (t in 0.001f..0.999f) {
            if (t < 0.4f) -(t / 0.4f) * cell * 0.5f else ((t - 0.4f) / 0.6f) * cell * 0.7f
        } else 0f
        val bob = kotlin.math.sin(now / 420.0).toFloat() * cell * 0.08f

        val cx = bx + s / 2f + lunge
        val cy = by + s / 2f + bob

        paint.style = Paint.Style.FILL
        paint.color = 0x33000000
        canvas.drawOval(RectF(cx - s * 0.42f, cy + s * 0.36f, cx + s * 0.42f, cy + s * 0.56f), paint)

        when (def.id) {
            "cat" -> drawCat(canvas, cx, cy, s, def, now)
            "dog" -> drawDog(canvas, cx, cy, s, def, now)
            "tree" -> drawTree(canvas, cx, cy, s, def, now)
            "wolf" -> drawWolf(canvas, cx, cy, s, def, now)
            "bear" -> drawBear(canvas, cx, cy, s, def, now)
            "owl" -> drawOwl(canvas, cx, cy, s, def, now)
            "snake" -> drawCobra(canvas, cx, cy, s, def, now)
            "crab" -> drawCrab(canvas, cx, cy, s, def, now)
            "robot" -> drawRobot(canvas, cx, cy, s, def, now)
            "dragon" -> drawDragon(canvas, cx, cy, s, def, now)
        }

        val target = bossTarget
        if (t > 0.001f && t < 1f && target != null) {
            val tx = offX + (target.x + 0.5f) * cell
            val ty = offY + (target.y + 0.5f) * cell
            val sx = cx
            val sy = cy - s * 0.25f
            val px = sx + (tx - sx) * t
            val py = sy + (ty - sy) * t - kotlin.math.sin(t * 3.14159f).toFloat() * cell * 2.2f

            trailPaint.color = 0x55FFFFFF
            trailPaint.strokeWidth = cell * 0.06f
            trailPaint.style = Paint.Style.STROKE
            canvas.drawLine(cx, cy, tx, ty, trailPaint)

            paint.style = Paint.Style.FILL
            paint.color = when (def.projectile) {
                0 -> 0xFF795548.toInt()
                1 -> 0xFF4FC3F7.toInt()
                2 -> 0xFF9E9E9E.toInt()
                3 -> 0xFFB0BEC5.toInt()
                4 -> 0xFF8D6E63.toInt()
                else -> 0xFF5D4037.toInt()
            }
            canvas.drawCircle(px, py, cell * 0.42f, paint)
            paint.color = 0x99FFFFFF
            canvas.drawCircle(px - cell * 0.12f, py - cell * 0.12f, cell * 0.1f, paint)
        }

        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.LEFT
        paint.color = Color.WHITE
        paint.textSize = cell * 0.6f
        canvas.drawText(def.name, offX + cell * 4.4f, offY + cell * 1.1f, paint)

        val barW = cell * 6f
        val barH = cell * 0.35f
        val barX = offX + cell * 4.4f
        val barY = offY + cell * 1.45f
        paint.color = 0x66000000
        canvas.drawRoundRect(RectF(barX, barY, barX + barW, barY + barH), barH / 2, barH / 2, paint)
        val ratio = if (bossHpMax > 0) bossHp.toFloat() / bossHpMax else 0f
        paint.color = when {
            ratio > 0.6f -> 0xFF66BB6A.toInt()
            ratio > 0.3f -> 0xFFFFCA28.toInt()
            else -> 0xFFE53935.toInt()
        }
        canvas.drawRoundRect(RectF(barX, barY, barX + barW * ratio, barY + barH), barH / 2, barH / 2, paint)

        val left = (bossThrowAt - now).coerceAtLeast(0)
        paint.textSize = cell * 0.5f
        paint.color = if (left < 1500) 0xFFFF5252.toInt() else Color.WHITE
        val secs = left / 1000f
        canvas.drawText(String.format("%.1f с", secs).replace('.', ','), barX, barY + barH + cell * 0.62f, paint)
        paint.textSize = cell * 0.44f
        paint.color = 0xCCFFFFFF.toInt()
        canvas.drawText("${def.projectileName}  ${bossHp}/${bossHpMax}", barX + barW * 0.42f, barY + barH + cell * 0.62f, paint)
    }

    private fun drawEyes(c: Canvas, cx: Float, cy: Float, s: Float, now: Long, look: Float = 0f) {
        val blink = (now % 4200) < 180
        paint.style = Paint.Style.FILL
        if (blink) {
            paint.color = 0xFF2A2A2A.toInt()
            paint.strokeWidth = s * 0.045f
            paint.style = Paint.Style.STROKE
            c.drawLine(cx - s * 0.30f, cy - s * 0.04f, cx - s * 0.10f, cy - s * 0.04f, paint)
            c.drawLine(cx + s * 0.10f, cy - s * 0.04f, cx + s * 0.30f, cy - s * 0.04f, paint)
            paint.style = Paint.Style.FILL
        } else {
            paint.color = Color.WHITE
            c.drawCircle(cx - s * 0.20f, cy - s * 0.04f, s * 0.13f, paint)
            c.drawCircle(cx + s * 0.20f, cy - s * 0.04f, s * 0.13f, paint)
            paint.color = 0xFF1B1B1B
            c.drawCircle(cx - s * 0.20f + look, cy - s * 0.04f, s * 0.065f, paint)
            c.drawCircle(cx + s * 0.20f + look, cy - s * 0.04f, s * 0.065f, paint)
        }
    }

    private fun triangle(c: Canvas, x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
        val p = Path()
        p.moveTo(x1, y1); p.lineTo(x2, y2); p.lineTo(x3, y3); p.close()
        c.drawPath(p, paint)
    }

    private fun drawCat(c: Canvas, cx: Float, cy: Float, s: Float, d: Bosses.BossDef, now: Long) {
        val look = kotlin.math.sin(now / 700.0).toFloat() * s * 0.05f
        paint.color = d.bodyColor
        triangle(c, cx - s * 0.34f, cy - s * 0.22f, cx - s * 0.10f, cy - s * 0.52f, cx - s * 0.04f, cy - s * 0.18f)
        triangle(c, cx + s * 0.34f, cy - s * 0.22f, cx + s * 0.10f, cy - s * 0.52f, cx + s * 0.04f, cy - s * 0.18f)
        c.drawCircle(cx, cy, s * 0.40f, paint)
        paint.color = d.accentColor
        c.drawRoundRect(RectF(cx - s * 0.44f, cy - s * 0.40f, cx + s * 0.44f, cy - s * 0.28f), s * 0.04f, s * 0.04f, paint)
        c.drawRoundRect(RectF(cx - s * 0.26f, cy - s * 0.62f, cx + s * 0.26f, cy - s * 0.36f), s * 0.06f, s * 0.06f, paint)
        paint.color = Color.WHITE
        c.drawCircle(cx + s * 0.30f, cy - s * 0.58f, s * 0.05f, paint)
        drawEyes(c, cx, cy, s, now, look)
        paint.color = 0xFFFF8A80.toInt()
        triangle(c, cx - s * 0.05f, cy + s * 0.10f, cx + s * 0.05f, cy + s * 0.10f, cx, cy + s * 0.16f)
        paint.color = 0xCCFFFFFF.toInt()
        paint.strokeWidth = s * 0.018f
        paint.style = Paint.Style.STROKE
        c.drawLine(cx - s * 0.06f, cy + s * 0.13f, cx - s * 0.30f, cy + s * 0.09f, paint)
        c.drawLine(cx - s * 0.06f, cy + s * 0.15f, cx - s * 0.28f, cy + s * 0.20f, paint)
        c.drawLine(cx + s * 0.06f, cy + s * 0.13f, cx + s * 0.30f, cy + s * 0.09f, paint)
        c.drawLine(cx + s * 0.06f, cy + s * 0.15f, cx + s * 0.28f, cy + s * 0.20f, paint)
        paint.style = Paint.Style.FILL
    }
    private fun drawTree(c: Canvas, cx: Float, cy: Float, s: Float, d: Bosses.BossDef, now: Long) {
        val sway = kotlin.math.sin(now / 900.0).toFloat() * s * 0.04f
        paint.color = d.accentColor
        c.drawRoundRect(RectF(cx - s * 0.10f + sway * 0.4f, cy + s * 0.02f, cx + s * 0.10f + sway * 0.4f, cy + s * 0.46f), s * 0.03f, s * 0.03f, paint)
        c.drawRoundRect(RectF(cx - s * 0.26f + sway * 0.4f, cy + s * 0.38f, cx + s * 0.26f + sway * 0.4f, cy + s * 0.46f), s * 0.03f, s * 0.03f, paint)
        paint.color = d.bodyColor
        c.drawCircle(cx + sway, cy - s * 0.12f, s * 0.38f, paint)
        c.drawCircle(cx - s * 0.26f + sway, cy + s * 0.02f, s * 0.24f, paint)
        c.drawCircle(cx + s * 0.26f + sway, cy + s * 0.02f, s * 0.24f, paint)
        paint.color = 0xFF1B3D1B.toInt()
        c.drawCircle(cx - s * 0.13f + sway, cy - s * 0.10f, s * 0.075f, paint)
        c.drawCircle(cx + s * 0.13f + sway, cy - s * 0.10f, s * 0.075f, paint)
        if ((now % 3500) > 3000) {
            paint.color = 0xFFFFEB3B.toInt()
            c.drawCircle(cx - s * 0.13f + sway, cy - s * 0.10f, s * 0.035f, paint)
            c.drawCircle(cx + s * 0.13f + sway, cy - s * 0.10f, s * 0.035f, paint)
        }
        paint.color = 0xFF1B3D1B.toInt()
        c.drawRoundRect(RectF(cx - s * 0.09f + sway, cy + s * 0.08f, cx + s * 0.09f + sway, cy + s * 0.16f), s * 0.03f, s * 0.03f, paint)
        paint.color = 0xFF8D6E63.toInt()
        c.drawCircle(cx - s * 0.20f + sway, cy - s * 0.28f, s * 0.05f, paint)
        c.drawCircle(cx + s * 0.22f + sway, cy - s * 0.22f, s * 0.045f, paint)
    }

    private fun drawWolf(c: Canvas, cx: Float, cy: Float, s: Float, d: Bosses.BossDef, now: Long) {
        val look = kotlin.math.sin(now / 560.0).toFloat() * s * 0.05f
        paint.color = d.bodyColor
        triangle(c, cx - s * 0.34f, cy - s * 0.20f, cx - s * 0.22f, cy - s * 0.56f, cx - s * 0.04f, cy - s * 0.22f)
        triangle(c, cx + s * 0.34f, cy - s * 0.20f, cx + s * 0.22f, cy - s * 0.56f, cx + s * 0.04f, cy - s * 0.22f)
        c.drawCircle(cx, cy, s * 0.40f, paint)
        paint.color = 0xFF757575.toInt()
        c.drawOval(RectF(cx - s * 0.20f, cy + s * 0.02f, cx + s * 0.20f, cy + s * 0.38f), paint)
        paint.color = d.accentColor
        c.drawCircle(cx - s * 0.18f, cy - s * 0.06f, s * 0.075f, paint)
        c.drawCircle(cx + s * 0.18f, cy - s * 0.06f, s * 0.075f, paint)
        paint.color = 0xFF1B1B1B
        c.drawCircle(cx - s * 0.18f + look, cy - s * 0.06f, s * 0.03f, paint)
        c.drawCircle(cx + s * 0.18f + look, cy - s * 0.06f, s * 0.03f, paint)
        paint.color = 0xFF212121.toInt()
        c.drawCircle(cx, cy + s * 0.18f, s * 0.06f, paint)
        paint.color = Color.WHITE
        triangle(c, cx - s * 0.11f, cy + s * 0.26f, cx - s * 0.05f, cy + s * 0.26f, cx - s * 0.08f, cy + s * 0.36f)
    }

    private fun drawBear(c: Canvas, cx: Float, cy: Float, s: Float, d: Bosses.BossDef, now: Long) {
        val look = kotlin.math.sin(now / 800.0).toFloat() * s * 0.04f
        paint.color = d.bodyColor
        c.drawCircle(cx - s * 0.30f, cy - s * 0.34f, s * 0.14f, paint)
        c.drawCircle(cx + s * 0.30f, cy - s * 0.34f, s * 0.14f, paint)
        c.drawCircle(cx, cy, s * 0.42f, paint)
        paint.color = d.accentColor
        c.drawOval(RectF(cx - s * 0.20f, cy + s * 0.04f, cx + s * 0.20f, cy + s * 0.34f), paint)
        drawEyes(c, cx, cy - s * 0.05f, s, now, look)
        paint.color = 0xFF212121.toInt()
        c.drawCircle(cx, cy + s * 0.15f, s * 0.07f, paint)
        paint.strokeWidth = s * 0.025f
        paint.style = Paint.Style.STROKE
        c.drawLine(cx, cy + s * 0.20f, cx, cy + s * 0.28f, paint)
        paint.style = Paint.Style.FILL
    }
private fun drawOwl(c: Canvas, cx: Float, cy: Float, s: Float, d: Bosses.BossDef, now: Long) {
        paint.color = d.bodyColor
        c.drawCircle(cx, cy, s * 0.42f, paint)
        paint.color = d.accentColor
        c.drawCircle(cx - s * 0.19f, cy - s * 0.14f, s * 0.16f, paint)
        c.drawCircle(cx + s * 0.19f, cy - s * 0.14f, s * 0.16f, paint)
        val look = kotlin.math.sin(now / 650.0).toFloat() * s * 0.06f
        val blink = (now % 3800) < 170
        if (!blink) {
            paint.color = Color.WHITE
            c.drawCircle(cx - s * 0.19f, cy - s * 0.12f, s * 0.13f, paint)
            c.drawCircle(cx + s * 0.19f, cy - s * 0.12f, s * 0.13f, paint)
            paint.color = 0xFF1B1B1B
            c.drawCircle(cx - s * 0.19f + look, cy - s * 0.12f, s * 0.065f, paint)
            c.drawCircle(cx + s * 0.19f + look, cy - s * 0.12f, s * 0.065f, paint)
        }
        paint.color = 0xFFFFA000.toInt()
        triangle(c, cx - s * 0.07f, cy + s * 0.10f, cx + s * 0.07f, cy + s * 0.10f, cx, cy + s * 0.26f)
        paint.color = d.bodyColor
        c.drawCircle(cx - s * 0.12f, cy - s * 0.44f, s * 0.05f, paint)
        c.drawCircle(cx + s * 0.02f, cy - s * 0.48f, s * 0.05f, paint)
        c.drawCircle(cx + s * 0.14f, cy - s * 0.42f, s * 0.05f, paint)
    }

    private fun drawCobra(c: Canvas, cx: Float, cy: Float, s: Float, d: Bosses.BossDef, now: Long) {
        paint.color = d.bodyColor
        c.drawOval(RectF(cx - s * 0.46f, cy - s * 0.34f, cx + s * 0.46f, cy + s * 0.34f), paint)
        paint.color = d.accentColor
        c.drawCircle(cx, cy - s * 0.02f, s * 0.32f, paint)
        paint.color = 0xFFFFEB3B.toInt()
        c.drawCircle(cx - s * 0.16f, cy - s * 0.10f, s * 0.075f, paint)
        c.drawCircle(cx + s * 0.16f, cy - s * 0.10f, s * 0.075f, paint)
        paint.color = 0xFF1B1B1B
        c.drawCircle(cx - s * 0.16f, cy - s * 0.10f, s * 0.03f, paint)
        c.drawCircle(cx + s * 0.16f, cy - s * 0.10f, s * 0.03f, paint)
        val wig = kotlin.math.sin(now / 180.0).toFloat() * s * 0.08f
        paint.color = 0xFFE53935.toInt()
        paint.strokeWidth = s * 0.03f
        paint.style = Paint.Style.STROKE
        c.drawLine(cx, cy + s * 0.14f, cx, cy + s * 0.30f, paint)
        c.drawLine(cx, cy + s * 0.30f, cx - s * 0.06f + wig, cy + s * 0.38f, paint)
        c.drawLine(cx, cy + s * 0.30f, cx + s * 0.06f + wig, cy + s * 0.38f, paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawCrab(c: Canvas, cx: Float, cy: Float, s: Float, d: Bosses.BossDef, now: Long) {
        val open = (kotlin.math.sin(now / 300.0).toFloat() + 1f) / 2f
        paint.color = d.bodyColor
        c.drawCircle(cx - s * 0.40f, cy + s * 0.04f, s * 0.16f, paint)
        c.drawCircle(cx + s * 0.40f, cy + s * 0.04f, s * 0.16f, paint)
        paint.color = d.accentColor
        c.drawCircle(cx - s * 0.40f - s * 0.05f * open, cy + s * 0.02f, s * 0.07f, paint)
        c.drawCircle(cx + s * 0.40f + s * 0.05f * open, cy + s * 0.02f, s * 0.07f, paint)
        paint.color = d.bodyColor
        c.drawOval(RectF(cx - s * 0.36f, cy - s * 0.26f, cx + s * 0.36f, cy + s * 0.28f), paint)
        paint.strokeWidth = s * 0.04f
        paint.style = Paint.Style.STROKE
        c.drawLine(cx - s * 0.13f, cy - s * 0.24f, cx - s * 0.16f, cy - s * 0.42f, paint)
        c.drawLine(cx + s * 0.13f, cy - s * 0.24f, cx + s * 0.16f, cy - s * 0.42f, paint)
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        c.drawCircle(cx - s * 0.16f, cy - s * 0.44f, s * 0.08f, paint)
        c.drawCircle(cx + s * 0.16f, cy - s * 0.44f, s * 0.08f, paint)
        paint.color = 0xFF1B1B1B
        c.drawCircle(cx - s * 0.16f, cy - s * 0.44f, s * 0.035f, paint)
        c.drawCircle(cx + s * 0.16f, cy - s * 0.44f, s * 0.035f, paint)
    }
private fun drawRobot(c: Canvas, cx: Float, cy: Float, s: Float, d: Bosses.BossDef, now: Long) {
        paint.strokeWidth = s * 0.03f
        paint.style = Paint.Style.STROKE
        c.drawLine(cx, cy - s * 0.36f, cx, cy - s * 0.56f, paint)
        paint.style = Paint.Style.FILL
        paint.color = if ((now % 900) < 450) d.accentColor else 0xFF546E7A.toInt()
        c.drawCircle(cx, cy - s * 0.60f, s * 0.06f, paint)
        paint.color = d.bodyColor
        c.drawRoundRect(RectF(cx - s * 0.38f, cy - s * 0.34f, cx + s * 0.38f, cy + s * 0.32f), s * 0.10f, s * 0.10f, paint)
        paint.color = 0xFF102027.toInt()
        c.drawRoundRect(RectF(cx - s * 0.28f, cy - s * 0.24f, cx + s * 0.28f, cy + s * 0.10f), s * 0.06f, s * 0.06f, paint)
        paint.color = d.accentColor
        val scan = kotlin.math.sin(now / 500.0).toFloat() * s * 0.10f
        c.drawCircle(cx - s * 0.13f + scan, cy - s * 0.07f, s * 0.06f, paint)
        c.drawCircle(cx + s * 0.13f + scan, cy - s * 0.07f, s * 0.06f, paint)
        for (i in 0..3) {
            c.drawRect(cx - s * 0.16f + i * s * 0.09f, cy + s * 0.16f, cx - s * 0.12f + i * s * 0.09f, cy + s * 0.27f, paint)
        }
    }

    private fun drawDragon(c: Canvas, cx: Float, cy: Float, s: Float, d: Bosses.BossDef, now: Long) {
        paint.color = d.bodyColor
        triangle(c, cx - s * 0.28f, cy - s * 0.26f, cx - s * 0.34f, cy - s * 0.60f, cx - s * 0.12f, cy - s * 0.34f)
        triangle(c, cx + s * 0.28f, cy - s * 0.26f, cx + s * 0.34f, cy - s * 0.60f, cx + s * 0.12f, cy - s * 0.34f)
        c.drawCircle(cx, cy, s * 0.42f, paint)
        paint.color = 0x33FFFFFF
        for (i in 0..4) c.drawCircle(cx - s * 0.24f + i * s * 0.12f, cy - s * 0.30f, s * 0.03f, paint)
        val look = kotlin.math.sin(now / 540.0).toFloat() * s * 0.05f
        paint.color = d.accentColor
        c.drawCircle(cx - s * 0.18f, cy - s * 0.08f, s * 0.08f, paint)
        c.drawCircle(cx + s * 0.18f, cy - s * 0.08f, s * 0.08f, paint)
        paint.color = 0xFF1B1B1B
        c.drawCircle(cx - s * 0.18f + look, cy - s * 0.08f, s * 0.035f, paint)
        c.drawCircle(cx + s * 0.18f + look, cy - s * 0.08f, s * 0.035f, paint)
        paint.color = 0xFF4A148C.toInt()
        c.drawOval(RectF(cx - s * 0.22f, cy + s * 0.06f, cx + s * 0.22f, cy + s * 0.32f), paint)
        paint.color = Color.WHITE
        for (i in 0..3) {
            val tx = cx - s * 0.16f + i * s * 0.11f
            triangle(c, tx, cy + s * 0.08f, tx + s * 0.06f, cy + s * 0.08f, tx + s * 0.03f, cy + s * 0.19f)
        }
    }

    private fun drawCell(c: Canvas, pos: Cell, cell: Float, offX: Float, offY: Float, inset: Float) {
        val d = cell * inset
        c.drawRoundRect(
            RectF(offX + pos.x * cell + d, offY + pos.y * cell + d,
                offX + (pos.x + 1) * cell - d, offY + (pos.y + 1) * cell - d),
            cell * 0.2f, cell * 0.2f, paint
        )
    }
}
