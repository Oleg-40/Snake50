package com.example.snake

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.sin

/** Снаряд, летящий вниз по полю. Координаты — в клетках, дробные. */
data class Projectile(var x: Float, var y: Float, val type: Int) {
    var dead = false
}

class Boss(val def: Bosses.BossDef, val level: Int, val cols: Int) {

    var x = cols / 2f
    var y = 0.5f
    var hp = 5 + (level / 5) * 2
    val maxHp = hp
    var alive = true

    private var phase = 0f
    private var hitFlash = 0
    private var shootIn = 22

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rect = RectF()

    fun tick(): Projectile? {
        phase += 0.05f
        if (phase > 6.2832f) phase -= 6.2832f
        if (hitFlash > 0) hitFlash--
        x = cols / 2f + sin(phase) * (cols / 3.5f)

        if (!alive) return null
        shootIn--
        if (shootIn > 0) return null
        shootIn = (28 - level / 5).coerceAtLeast(10)
        return Projectile(x, y + 1.3f, def.projectile)
    }

    fun hit() {
        hp--
        hitFlash = 4
        if (hp <= 0) alive = false
    }

    fun draw(canvas: Canvas, cell: Float, left: Float, top: Float) {
        if (!alive) return
        val cx = left + (x + 0.5f) * cell
        val cy = top + (y + 0.5f) * cell
        val r = cell * 1.35f
        val shake = if (hitFlash > 0) (hitFlash % 2) * cell * 0.14f else 0f
        val bx = cx + shake

        // тёмная подложка: сетка под боссом не просвечивает
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#E6111827")
        canvas.drawCircle(bx, cy, r * 1.55f, paint)

        paint.style = Paint.Style.FILL
        paint.color = if (hitFlash > 0) Color.parseColor("#FFF1A8") else def.bodyColor

        when (def.id) {
            "cat" -> drawCat(canvas, bx, cy, r)
            "dog" -> drawDog(canvas, bx, cy, r)
            "tree" -> drawTree(canvas, bx, cy, r)
            "wolf" -> drawWolf(canvas, bx, cy, r)
            "bear" -> drawBear(canvas, bx, cy, r)
            "owl" -> drawOwl(canvas, bx, cy, r)
            "snake" -> drawCobra(canvas, bx, cy, r)
            "crab" -> drawCrab(canvas, bx, cy, r)
            "robot" -> drawRobot(canvas, bx, cy, r)
            else -> drawDragon(canvas, bx, cy, r)
        }
    }

    // ---------- помощники ----------
    private fun circle(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        paint.color = color
        canvas.drawCircle(cx, cy, r, paint)
    }

    private fun oval(canvas: Canvas, l: Float, t: Float, r: Float, b: Float, color: Int, style: Paint.Style = Paint.Style.FILL) {
        paint.color = color
        paint.style = style
        rect.set(l, t, r, b)
        canvas.drawOval(rect, paint)
        paint.style = Paint.Style.FILL
    }

    private fun box(canvas: Canvas, l: Float, t: Float, r: Float, b: Float, color: Int) {
        paint.color = color
        canvas.drawRect(l, t, r, b, paint)
    }

    private fun tri(canvas: Canvas, ax: Float, ay: Float, bx: Float, by: Float, cx: Float, cy: Float, color: Int) {
        paint.color = color
        path.reset()
        path.moveTo(ax, ay)
        path.lineTo(bx, by)
        path.lineTo(cx, cy)
        path.close()
        canvas.drawPath(path, paint)
    }

     private fun eyes(canvas: Canvas, cx: Float, cy: Float, dx: Float, dy: Float, size: Float, white: Int = Color.WHITE, pupil: Int = Color.parseColor("#1A1E18")) {
        for (side in intArrayOf(-1, 1)) {
            circle(canvas, cx + side * dx, cy + dy, size, white)
            circle(canvas, cx + side * dx, cy + dy, size * 0.45f, pupil)
        }
    }
    // ---------- боссы ----------
    private fun drawCat(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        val body = def.bodyColor
        tri(canvas, cx - r * .75f, cy - r * .55f, cx - r * .30f, cy - r * 1.05f, cx - r * .10f, cy - r * .50f, body)
        tri(canvas, cx + r * .75f, cy - r * .55f, cx + r * .30f, cy - r * 1.05f, cx + r * .10f, cy - r * .50f, body)
        circle(canvas, cx, cy, r, body)
        oval(canvas, cx - r * .75f, cy + r * .55f, cx + r * .75f, cy + r * 1.15f, body)
        // шляпа
        box(canvas, cx - r * 1.15f, cy - r * .95f, cx + r * 1.15f, cy - r * .62f, Color.parseColor("#2B2B2B"))
        tri(canvas, cx - r * .55f, cy - r * .92f, cx + r * .55f, cy - r * .92f, cx + r * .05f, cy - r * 1.85f, Color.parseColor("#2B2B2B"))
        tri(canvas, cx + r * .55f, cy - r * .85f, cx + r * 1.15f, cy - r * 1.35f, cx + r * .60f, cy - r * .55f, def.accentColor)
        // сапоги
        box(canvas, cx - r * .70f, cy + r * .95f, cx - r * .12f, cy + r * 1.30f, Color.parseColor("#2B2B2B"))
        box(canvas, cx + r * .12f, cy + r * .95f, cx + r * .70f, cy + r * 1.30f, Color.parseColor("#2B2B2B"))
        eyes(canvas, cx, cy - r * .10f, r * .38f, 0f, r * .17f)
        box(canvas, cx - r * .22f, cy + r * .12f, cx + r * .22f, cy + r * .24f, def.accentColor)
    }

    private fun drawDog(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        val body = def.bodyColor
        oval(canvas, cx - r * .85f, cy - r * .95f, cx - r * .25f, cy + r * .55f, body)
        oval(canvas, cx + r * .25f, cy - r * .95f, cx + r * .85f, cy + r * .55f, body)
        circle(canvas, cx, cy, r, body)
        oval(canvas, cx - r * .45f, cy + r * .15f, cx + r * .45f, cy + r * .95f, Color.parseColor("#D7CCC8"))
        circle(canvas, cx, cy + r * .30f, r * .18f, Color.parseColor("#3E2723"))
        oval(canvas, cx - r * .18f, cy + r * .50f, cx + r * .18f, cy + r * .85f, Color.parseColor("#E57373"))
        eyes(canvas, cx, cy - r * .20f, r * .36f, 0f, r * .15f)
    }

    private fun drawTree(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        box(canvas, cx - r * .28f, cy - r * .10f, cx + r * .28f, cy + r * 1.20f, def.accentColor)
        circle(canvas, cx, cy - r * .55f, r * .95f, def.bodyColor)
        circle(canvas, cx - r * .70f, cy - r * .15f, r * .55f, def.bodyColor)
        circle(canvas, cx + r * .70f, cy - r * .15f, r * .55f, def.bodyColor)
        eyes(canvas, cx, cy + r * .30f, r * .30f, 0f, r * .14f)
    }

    private fun drawWolf(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        val body = def.bodyColor
        tri(canvas, cx - r * .85f, cy - r * .60f, cx - r * .45f, cy - r * 1.15f, cx - r * .15f, cy - r * .55f, body)
        tri(canvas, cx + r * .85f, cy - r * .60f, cx + r * .45f, cy - r * 1.15f, cx + r * .15f, cy - r * .55f, body)
        circle(canvas, cx, cy, r, body)
        oval(canvas, cx - r * .40f, cy + r * .10f, cx + r * .40f, cy + r * .85f, Color.parseColor("#B0BEC5"))
        circle(canvas, cx, cy + r * .28f, r * .16f, Color.parseColor("#212121"))
        tri(canvas, cx - r * .30f, cy + r * .55f, cx - r * .16f, cy + r * .55f, cx - r * .23f, cy + r * .78f, Color.WHITE)
        tri(canvas, cx + r * .16f, cy + r * .55f, cx + r * .30f, cy + r * .55f, cx + r * .23f, cy + r * .78f, Color.WHITE)
        eyes(canvas, cx, cy - r * .25f, r * .34f, 0f, r * .14f, Color.parseColor("#FFEB3B"), Color.parseColor("#212121"))
    }

    private fun drawBear(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        circle(canvas, cx - r * .70f, cy - r * .70f, r * .32f, def.bodyColor)
        circle(canvas, cx + r * .70f, cy - r * .70f, r * .32f, def.bodyColor)
        circle(canvas, cx, cy, r, def.bodyColor)
        oval(canvas, cx - r * .42f, cy + r * .10f, cx + r * .42f, cy + r * .80f, def.accentColor)
        circle(canvas, cx, cy + r * .28f, r * .16f, Color.parseColor("#2B1B12"))
        eyes(canvas, cx, cy - r * .25f, r * .30f, 0f, r * .13f)
    }

    private fun drawOwl(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        circle(canvas, cx, cy, r, def.bodyColor)
        tri(canvas, cx - r * .95f, cy - r * .20f, cx - r * .55f, cy - r * .10f, cx - r * .95f, cy + r * .45f, def.bodyColor)
        tri(canvas, cx + r * .95f, cy - r * .20f, cx + r * .55f, cy - r * .10f, cx + r * .95f, cy + r * .45f, def.bodyColor)
        circle(canvas, cx - r * .34f, cy - r * .10f, r * .34f, Color.WHITE)
        circle(canvas, cx + r * .34f, cy - r * .10f, r * .34f, Color.WHITE)
        circle(canvas, cx - r * .34f, cy - r * .10f, r * .14f, Color.parseColor("#1A1E18"))
        circle(canvas, cx + r * .34f, cy - r * .10f, r * .14f, Color.parseColor("#1A1E18"))
        tri(canvas, cx - r * .16f, cy + r * .25f, cx + r * .16f, cy + r * .25f, cx, cy + r * .55f, def.accentColor)
    }

    private fun drawCobra(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        oval(canvas, cx - r * .90f, cy - r * .80f, cx + r * .90f, cy + r * .55f, def.bodyColor)
        oval(canvas, cx - r * .55f, cy - r * .45f, cx + r * .55f, cy + r * .30f, def.accentColor)
        circle(canvas, cx, cy - r * .05f, r * .30f, def.bodyColor)
        eyes(canvas, cx, cy - r * .12f, r * .16f, 0f, r * .12f, Color.parseColor("#FFF59D"), Color.parseColor("#B71C1C"))
        box(canvas, cx - r * .02f, cy + r * .18f, cx + r * .02f, cy + r * .55f, Color.parseColor("#E53935"))
    }

    private fun drawCrab(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        oval(canvas, cx - r * .95f, cy - r * .45f, cx + r * .95f, cy + r * .65f, def.bodyColor)
        circle(canvas, cx - r * .85f, cy - r * .20f, r * .28f, def.accentColor)
        circle(canvas, cx + r * .85f, cy - r * .20f, r * .28f, def.accentColor)
        for (side in intArrayOf(-1, 1)) {
            for (i in 0 until 3) {
                box(canvas, cx + side * (r * .45f + i * r * .18f) - r * .05f,
                    cy + r * .45f, cx + side * (r * .45f + i * r * .18f) + r * .05f,
                    cy + r * .95f, def.bodyColor)
            }
        }
        for (side in intArrayOf(-1, 1)) {
            box(canvas, cx + side * r * .28f - r * .03f, cy - r * .85f, cx + side * r * .28f + r * .03f, cy - r * .45f, def.bodyColor)
            circle(canvas, cx + side * r * .28f, cy - r * .95f, r * .13f, Color.WHITE)
            circle(canvas, cx + side * r * .28f, cy - r * .95f, r * .06f, Color.BLACK)
        }
    }

    private fun drawRobot(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        box(canvas, cx - r * .20f, cy - r * 1.25f, cx + r * .20f, cy - r * .95f, def.accentColor)
        circle(canvas, cx, cy - r * 1.30f, r * .12f, def.accentColor)
        box(canvas, cx - r * .85f, cy - r * .90f, cx + r * .85f, cy + r * .95f, def.bodyColor)
        box(canvas, cx - r * .60f, cy - r * .45f, cx + r * .60f, cy + r * .10f, Color.parseColor("#ECEFF1"))
        circle(canvas, cx - r * .28f, cy - r * .17f, r * .14f, def.accentColor)
        circle(canvas, cx + r * .28f, cy - r * .17f, r * .14f, def.accentColor)
        for (i in 0 until 4) {
            box(canvas, cx - r * .45f + i * r * .30f, cy + r * .40f, cx - r * .35f + i * r * .30f, cy + r * .70f, def.accentColor)
        }
        box(canvas, cx - r * 1.15f, cy - r * .10f, cx - r * .85f, cy + r * .50f, def.bodyColor)
        box(canvas, cx + r * .85f, cy - r * .10f, cx + r * 1.15f, cy + r * .50f, def.bodyColor)
    }
    private fun drawDragon(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        tri(canvas, cx - r * .70f, cy - r * .20f, cx - r * 1.45f, cy - r * .85f, cx - r * 1.10f, cy + r * .35f, def.accentColor)
        tri(canvas, cx + r * .70f, cy - r * .20f, cx + r * 1.45f, cy - r * .85f, cx + r * 1.10f, cy + r * .35f, def.accentColor)
        circle(canvas, cx, cy, r, def.bodyColor)
        tri(canvas, cx - r * .45f, cy - r * .85f, cx - r * .20f, cy - r * 1.35f, cx - r * .05f, cy - r * .85f, def.accentColor)
        tri(canvas, cx + r * .45f, cy - r * .85f, cx + r * .20f, cy - r * 1.35f, cx + r * .05f, cy - r * .85f, def.accentColor)
        oval(canvas, cx - r * .40f, cy + r * .05f, cx + r * .40f, cy + r * .70f, Color.parseColor("#C5A880"))
        for (i in 0 until 4) {
            val x = cx - r * .30f + i * r * .20f
            tri(canvas, x, cy + r * .40f, x + r * .12f, cy + r * .40f, x + r * .06f, cy + r * .58f, Color.WHITE)
        }
        eyes(canvas, cx, cy - r * .35f, r * .32f, 0f, r * .13f, Color.parseColor("#FFF59D"), Color.parseColor("#B71C1C"))
    }
                 }
