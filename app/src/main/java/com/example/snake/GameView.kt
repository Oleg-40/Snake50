package com.example.snake

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.random.Random

/** Апельсин: лежит на поле, внутри 40% яд, 60% жизнь. */
data class Orange(var x: Int, var y: Int, var lifeTicks: Int)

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

    // палитры локаций: меняются каждые 5 уровней
    private val themes = listOf(
        intArrayOf(0xFF111827.toInt(), 0xFF243244.toInt()), // ночь
        intArrayOf(0xFF10261A.toInt(), 0xFF204A32.toInt()), // лес
        intArrayOf(0xFF1E1B4B.toInt(), 0xFF3730A3.toInt()), // сумерки
        intArrayOf(0xFF2B1B12.toInt(), 0xFF4E342E.toInt()), // пустыня
        intArrayOf(0xFF3B0764.toInt(), 0xFF6B21A8.toInt())  // логово
    )

    private var bgColor = Color.parseColor("#111827")
    private var gridColor = Color.parseColor("#243244")
    private val foodColor = Color.parseColor("#EF4444")
    private var headColor = Color.parseColor("#22C55E")
    private var bodyColor = Color.parseColor("#16A34A")

    private val snake = ArrayDeque<Pair<Int, Int>>()
    private var foodX = 0
    private var foodY = 0
    private var dir = DOWN
    private var nextDir = DOWN
    private var score = 0
    private var coins = 0
    private var alive = true
    private var running = false

    // жизни
    private var lives = 3
    private var boughtLives = 0
    private val maxLives = 8
    private val heartColor = Color.parseColor("#EF4444")
    private val heartEmpty = Color.parseColor("#3F4450")

    // уровни и боссы
    private var level = 1
    private var startAtLevel = 1
    private var eaten = 0
    private var goal = 5
    private var tickMs = 240L
    private var boss: Boss? = null
    private val projectiles = mutableListOf<Projectile>()

    // апельсин-сюрприз
    private var orange: Orange? = null
    private var eatenOranges = 0
    private var tickCount = 0L
    private var poisonTicks = 0
    private val poisonCells = mutableListOf<Pair<Int, Int>>()
    private val orangeColor = Color.parseColor("#F97316")
    private val orangeLeaf = Color.parseColor("#22C55E")

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rect = RectF()
    private var cell = 0f
    private var left = 0f
    private var top = 0f

    var onScore: ((Int) -> Unit)? = null
    var onLevel: ((Int) -> Unit)? = null
    var onEat: (() -> Unit)? = null
    var onDie: (() -> Unit)? = null
    var onOrange: ((Boolean) -> Unit)? = null

    private val tick = object : Runnable {
        override fun run() {
            if (running && alive) {
                step()
                invalidate()
                handler.postDelayed(this, tickMs)
            }
        }
    }

    init {
        paint.style = Paint.Style.FILL
        startLevel(startAtLevel)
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

    fun restart() {
        handler.removeCallbacks(tick)
        score = 0
        onScore?.invoke(score)
        startLevel(startAtLevel)
        running = true
        handler.post(tick)
        invalidate()
    }

    fun startAt(l: Int) {
        startAtLevel = l.coerceAtLeast(1)
        handler.removeCallbacks(tick)
        score = 0
        onScore?.invoke(score)
        startLevel(startAtLevel)
        running = true
        handler.post(tick)
        invalidate()
    }

    fun setSkin(head: Int, body: Int) {
        headColor = head
        bodyColor = body
        invalidate()
    }

    fun setBoughtLives(n: Int) {
        boughtLives = n.coerceIn(0, 5)
        lives = (3 + boughtLives).coerceAtMost(maxLives)
        invalidate()
    }

    fun getLives(): Int = lives

    fun takeCoins(): Int {
        val c = coins
        coins = 0
        return c
    }

    fun takeOranges(): Int {
        val c = eatenOranges
        eatenOranges = 0
        return c
    }

    // ---------- уровни ----------
    private fun startLevel(newLevel: Int) {
        level = newLevel
        eaten = 0
        lives = (3 + boughtLives).coerceAtMost(maxLives)
        projectiles.clear()
        poisonCells.clear()
        poisonTicks = 0
        tickCount = 0L
        orange = null
        reset()
        boss = Bosses.forLevel(level)?.let { Boss(it, level, cols) }
        goal = boss?.maxHp ?: (5 + level / 5)
        tickMs = 240L
        val theme = themes[((level - 1) / 5) % themes.size]
        bgColor = theme[0]
        gridColor = theme[1]
        onLevel?.invoke(level)
    }

    private fun nextLevel() {
        boughtLives = 0
        startAtLevel = level + 1
        startLevel(level + 1)
    }

    private fun reset() {
        snake.clear()
        snake.addLast(Pair(cols / 2, rows / 2))
        snake.addLast(Pair(cols / 2, rows / 2 - 1))
        dir = DOWN
        nextDir = DOWN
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
        val opposite = when (dir) {
            UP -> DOWN
            DOWN -> UP
            LEFT -> RIGHT
            else -> LEFT
        }
        if (newDir != opposite) nextDir = newDir
    }

    private fun step() {
        moveSnake()
        if (!alive) return
        updateBoss()
        updateProjectiles()
        updateOrange()
        updatePoison()
    }

    private fun moveSnake() {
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

        if (nx < 0 || nx >= cols || ny < 0 || ny >= rows ||
            snake.any { it.first == nx && it.second == ny }
        ) {
            die()
            return
        }

        snake.addFirst(Pair(nx, ny))
        if (nx == foodX && ny == foodY) {
            score++
            coins++
            onScore?.invoke(score)
            eatApple()
            placeFood()
        } else {
            snake.removeLast()
        }

        val o = orange
        if (o != null && nx == o.x && ny == o.y) eatOrange(o)

        if (poisonTicks > 0 && poisonCells.any { it.first == nx && it.second == ny }) {
            die()
        }
    }

    private fun eatApple() {
        eaten++
        onEat?.invoke()
        val b = boss
        if (b == null) {
            // уровень без босса: собрать нужное число яблок
            if (eaten >= goal) nextLevel()
            return
        }
        b.hit()
        if (!b.alive || eaten >= goal) {
            boss = null
            nextLevel()
        }
    }

    private fun updateBoss() {val b = boss ?: return
        val shot = b.tick()
        if (shot != null) projectiles.add(shot)
    }

    private fun updateProjectiles() {
        val it = projectiles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.y += 0.55f
            if (p.y > rows + 1) {
                it.remove()
                continue
            }
            for (seg in snake) {
                if (abs(p.x - seg.first) < 0.6f && abs(p.y - seg.second) < 0.6f) {
                    die()
                    return
                }
            }
        }
    }

    // ---------- апельсин и яд ----------
    private fun updateOrange() {
        tickCount++
        val o = orange
        if (o != null) {
            o.lifeTicks--
            if (o.lifeTicks <= 0) spawnOrange()
            return
        }
        val interval = (15000 / tickMs).coerceAtLeast(1)
        if (tickCount % interval == 0L) spawnOrange()
    }

    private fun spawnOrange() {
        var x: Int
        var y: Int
        var tries = 0
        do {
            x = Random.nextInt(cols)
            y = Random.nextInt(rows)
            tries++
        } while (tries < 100 && (snake.any { it.first == x && it.second == y } ||
                (x == foodX && y == foodY)))
        orange = Orange(x, y, (10000 / tickMs).coerceAtLeast(1).toInt())
    }

    private fun eatOrange(o: Orange) {
        orange = null
        val poison = Random.nextInt(100) < 40
        if (poison) {
            poisonTicks = (8000 / tickMs).coerceAtLeast(1).toInt()
            poisonCells.clear()
            for (dx in -1..1) {
                for (dy in -1..1) {
                    val nx = o.x + dx
                    val ny = o.y + dy
                    if (nx in 0 until cols && ny in 0 until rows) {
                        poisonCells.add(Pair(nx, ny))
                    }
                }
            }
        } else {
            lives = (lives + 1).coerceAtMost(maxLives)
            eatenOranges++
        }
        onOrange?.invoke(poison)
        invalidate()
    }

    private fun updatePoison() {
        if (poisonTicks <= 0) return
        poisonTicks--
        if (poisonTicks == 0) poisonCells.clear()
    }

    private fun die() {
        if (!alive) return
        lives--
        onDie?.invoke()
        if (lives <= 0) {
            alive = false
            running = false
            invalidate()
            return
        }
        alive = false
        handler.removeCallbacks(tick)
        handler.postDelayed({ resetAndContinue() }, 900)
        invalidate()
    }

    private fun resetAndContinue() {
        alive = true
        projectiles.clear()
        poisonCells.clear()
        poisonTicks = 0
        snake.clear()
        snake.addLast(Pair(cols / 2, rows / 2))
        snake.addLast(Pair(cols / 2, rows / 2 - 1))
        dir = DOWN
        nextDir = DOWN
        placeFood()
        running = true
        handler.post(tick)
        invalidate()
    }

    // ---------- отрисовка ----------
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        val hud = h * 0.08f
        cell = minOf(w.toFloat() / cols, (h - hud) / rows)
        left = (w - cols * cell) / 2f
        top = hud + ((h - hud) - rows * cell) / 2f
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(bgColor)
        if (cell <= 0f) return

        drawHud(canvas)
        drawGrid(canvas)
        drawFood(canvas)
        drawOrange(canvas)
        drawPoison(canvas)
        drawSnake(canvas)
        drawProjectiles(canvas)
        boss?.draw(canvas, cell, left, top)

        if (!alive) {
            paint.color = Color.WHITE
            paint.textAlign = Paint.Align.CENTERpaint.textSize = cell * 1.4f
            canvas.drawText("Игра окончена", width / 2f, height / 2f, paint)
            paint.textSize = cell * 0.55f
            canvas.drawText("Уровень $level · коснитесь, чтобы начать заново",
                width / 2f, height / 2f + cell * 1.8f, paint)
            paint.textAlign = Paint.Align.LEFT
        }
    }

    private fun drawHud(canvas: Canvas) {
        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.LEFT
        paint.color = Color.WHITE
        paint.textSize = cell * 0.62f
        canvas.drawText("Уровень $level", 12f, cell * 0.85f, paint)

        paint.textAlign = Paint.Align.RIGHT
        canvas.drawText("Счёт $score", width - 12f, cell * 0.85f, paint)
        paint.textAlign = Paint.Align.LEFT

        // сердечки: заполненные = текущие жизни
        val hs = cell * 0.42f
        for (i in 0 until maxLives) {
            val cx = width - 12f - (maxLives - i) * hs * 1.35f
            val color = if (i < lives) heartColor else heartEmpty
            drawHeart(canvas, cx, cell * 1.30f, hs, color)
        }

        paint.color = orangeColor
        paint.textAlign = Paint.Align.LEFT
        paint.textSize = cell * 0.42f
        canvas.drawText("Апельсины: $eatenOranges", 12f, cell * 1.50f, paint)

        paint.textAlign = Paint.Align.RIGHT
        paint.color = Color.WHITE
        canvas.drawText("$coins ябл.", width - 12f, cell * 2.35f, paint)
        paint.textAlign = Paint.Align.LEFT

        val b = boss ?: return
        val barW = width * 0.5f
        val barX = (width - barW) / 2f
        val barY = cell * 2.55f

        paint.color = Color.parseColor("#334155")
        rect.set(barX, barY, barX + barW, barY + cell * 0.32f)
        canvas.drawRoundRect(rect, cell * 0.16f, cell * 0.16f, paint)

        paint.color = Color.parseColor("#EF4444")
        val w = barW * (b.hp.toFloat() / b.maxHp)
        rect.set(barX, barY, barX + w, barY + cell * 0.32f)
        canvas.drawRoundRect(rect, cell * 0.16f, cell * 0.16f, paint)

        paint.color = Color.WHITE
        paint.textSize = cell * 0.42f
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(b.def.name, width / 2f, barY + cell * 0.78f, paint)
        paint.textAlign = Paint.Align.LEFT
    }

    private fun drawHeart(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        paint.color = color
        path.reset()
        path.moveTo(cx, cy + r * 0.75f)
        path.cubicTo(cx - r * 1.5f, cy - r * 0.25f, cx - r * 0.55f, cy - r * 1.1f, cx, cy - r * 0.35f)
        path.cubicTo(cx + r * 0.55f, cy - r * 1.1f, cx + r * 1.5f, cy - r * 0.25f, cx, cy + r * 0.75f)
        path.close()
        canvas.drawPath(path, paint)
    }

    private fun drawGrid(canvas: Canvas) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.color = gridColor

        val bottom = top + rows * cell
        val rightX = left + cols * cell

        for (c in 0..cols) {
            val x = left + c * cell
            canvas.drawLine(x, top, x, bottom, paint)
        }
        for (r in 0..rows) {
            val y = top + r * cell
            canvas.drawLine(left, y, rightX, y, paint)
        }
        paint.style = Paint.Style.FILL
    }

    private fun drawFood(canvas: Canvas) {
        paint.color = foodColor
        canvas.drawOval(
            left + foodX * cell + 1, top + foodY * cell + 1,
            left + (foodX + 1) * cell - 1, top + (foodY + 1) * cell - 1, paint
        )
    }

    private fun drawOrange(canvas: Canvas) {
        val o = orange ?: return
        val warn = (3000 / tickMs).coerceAtLeast(1)
        if (o.lifeTicks < warn && (o.lifeTicks / 3) % 2 == 0) return

        val cx = left + (o.x + 0.5f) * cell
        val cy = top + (o.y + 0.5f) * val r = cell * 0.42f

        paint.style = Paint.Style.FILL
        paint.color = orangeColor
        canvas.drawCircle(cx, cy, r, paint)
        paint.color = Color.parseColor("#FB923C")
        canvas.drawCircle(cx - r * 0.3f, cy - r * 0.3f, r * 0.28f, paint)

        paint.color = orangeLeaf
        path.reset()
        path.moveTo(cx + r * 0.2f, cy - r * 0.85f)
        path.lineTo(cx + r * 1.0f, cy - r * 1.15f)
        path.lineTo(cx + r * 0.25f, cy - r * 1.15f)
        path.close()
        canvas.drawPath(path, paint)
    }

    private fun drawPoison(canvas: Canvas) {
        if (poisonTicks <= 0) return
        val total = (8000 / tickMs).coerceAtLeast(1).toInt()
        val alpha = (poisonTicks * 255 / total).coerceIn(60, 255)
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(alpha, 74, 222, 128)
        for (c in poisonCells) {
            canvas.drawCircle(
                left + (c.first + 0.5f) * cell,
                top + (c.second + 0.5f) * cell,
                cell * 0.52f, paint
            )
        }
    }

    private fun drawSnake(canvas: Canvas) {
        for (i in snake.indices) {
            val c = snake[i]
            paint.color = if (i == 0) headColor else bodyColor
            canvas.drawRect(
                left + c.first * cell, top + c.second * cell,
                left + (c.first + 1) * cell - 2, top + (c.second + 1) * cell - 2, paint
            )
        }
    }

    private fun drawProjectiles(canvas: Canvas) {
        for (p in projectiles) {
            val cx = left + (p.x + 0.5f) * cell
            val cy = top + (p.y + 0.5f) * cell
            val r = cell * 0.42f
            when (p.type) {
                0 -> {   // камень
                    paint.color = Color.parseColor("#9E9E9E")
                    canvas.drawCircle(cx, cy, r, paint)
                    paint.color = Color.parseColor("#757575")
                    canvas.drawCircle(cx - r * 0.3f, cy - r * 0.3f, r * 0.35f, paint)
                }
                1 -> {   // лёд
                    paint.color = Color.parseColor("#81D4FA")
                    path.reset()
                    path.moveTo(cx, cy - r)
                    path.lineTo(cx + r, cy)
                    path.lineTo(cx, cy + r)
                    path.lineTo(cx - r, cy)
                    path.close()
                    canvas.drawPath(path, paint)
                    paint.color = Color.WHITE
                    canvas.drawCircle(cx - r * 0.2f, cy - r * 0.2f, r * 0.2f, paint)
                }
                2 -> {   // шип
                    paint.color = Color.parseColor("#E0E0E0")
                    path.reset()
                    path.moveTo(cx, cy - r * 1.2f)
                    path.lineTo(cx + r * 0.7f, cy + r)
                    path.lineTo(cx - r * 0.7f, cy + r)
                    path.close()
                    canvas.drawPath(path, paint)
                }
                3 -> {   // консерва
                    paint.color = Color.parseColor("#B0BEC5")
                    rect.set(cx - r * 0.8f, cy - r, cx + r * 0.8f, cy + r)
                    canvas.drawRoundRect(rect, r * 0.3f, r * 0.3f, paint)
                    paint.color = Color.parseColor("#EF5350")
                    rect.set(cx - r * 0.8f, cy - r * 0.25f, cx + r * 0.8f, cy + r * 0.25f)
                    canvas.drawRect(rect, paint)
                }
                4 -> {   // жёлудь
                    paint.color = Color.parseColor("#8D6E63")
                    oval(canvas, cx - r * 0.7f, cy - r * 0.3f, cx + r * 0.7f, cy + r, paint.color)
                    paint.color = Color.parseColor("#5D4037")
                    oval(canvas, cx - r * 0.8f, cy - r, cx + r * 0.8f, cy - r * 0.2f, paint.color)
                }
                else -> { // paint.color = Color.parseColor("#6D4C41")
                    oval(canvas, cx - r * 0.6f, cy - r, cx + r * 0.6f, cy + r, paint.color)
                    paint.color = Color.parseColor("#4E342E")
                    for (i in 0 until 3) {
                        canvas.drawRect(
                            cx - r * 0.5f, cy - r * 0.6f + i * r * 0.5f,
                            cx + r * 0.5f, cy - r * 0.5f + i * r * 0.5f, paint
                        )
                    }
                }
            }
        }
    }

    private fun oval(canvas: Canvas, l: Float, t: Float, r: Float, b: Float, color: Int) {
        paint.color = color
        rect.set(l, t, r, b)
        canvas.drawOval(rect, paint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN) {
            if (!alive) {
                restart()
                return true
            }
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
paint.color = Color.parseColor("#6D4C41")
                    oval(canvas, cx - r * 0.6f, cy - r, cx + r * 0.6f, cy + r, paint.color)
                    paint.color = Color.parseColor("#4E342E")
                    for (i in 0 until 3) {
                        canvas.drawRect(
                            cx - r * 0.5f, cy - r * 0.6f + i * r * 0.5f,
                            cx + r * 0.5f, cy - r * 0.5f + i * r * 0.5f, paint
                        )
                    }
                }
            }
        }
    }

    private fun oval(canvas: Canvas, l: Float, t: Float, r: Float, b: Float, color: Int) {
        paint.color = color
        rect.set(l, t, r, b)
        canvas.drawOval(rect, paint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN) {
            if (!alive) {
                restart()
                return true
            }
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
