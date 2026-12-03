    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        cell = (w / cols).toFloat()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.parseColor("#111827"))

        val drawH = (rows * cell).toInt()
        val top = ((height - drawH) / 2).coerceAtLeast(0)

        drawGrid(canvas, top)

        // еда
        paint.color = Color.parseColor("#EF4444")
        canvas.drawRect(
            foodX * cell, top + foodY * cell,
            (foodX + 1) * cell - 2, top + (foodY + 1) * cell - 2, paint
        )

        // змея
        for (i in snake.indices) {
            val c = snake[i]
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

    private fun drawGrid(canvas: Canvas, top: Int) {
        if (cell <= 0f) return

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1f
        paint.color = Color.parseColor("#243244")

        val bottom = top + rows * cell
        for (c in 0..cols) {
            val x = c * cell
            canvas.drawLine(x, top.toFloat(), x, bottom, paint)
        }
        for (r in 0..rows) {
            val y = top + r * cell
            canvas.drawLine(0f, y, cols * cell, y, paint)
        }

        // возвращаем заливку, иначе еда и змея станут контурами
        paint.style = Paint.Style.FILL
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
