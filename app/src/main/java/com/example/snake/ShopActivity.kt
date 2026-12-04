package com.example.snake

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class ShopActivity : AppCompatActivity() {

    private lateinit var coinsText: TextView
    private lateinit var skinList: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_shop)

        coinsText = findViewById(R.id.coins)
        skinList = findViewById(R.id.skinList)
        findViewById<Button>(R.id.back).setOnClickListener { finish() }

        buildList()
    }

    private fun prefs() = getSharedPreferences("snake", Context.MODE_PRIVATE)

    private fun buildList() {
        skinList.removeAllViews()
        val p = prefs()
        val coins = p.getInt("coins", 0)
        val owned = p.getStringSet("owned", setOf("classic")) ?: setOf("classic")
        val current = p.getString("skin", "classic") ?: "classic"

        coinsText.text = "Яблок: $coins · апельсинов: ${p.getInt("oranges", 0)}"

        for (skin in Shop.SKINS) {
            val isOwned = owned.contains(skin.id)
            val isCurrent = skin.id == current

            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL
            row.setPadding(12, 10, 12, 10)

            val swatch = View(this)
            val d = GradientDrawable()
            d.shape = GradientDrawable.RECTANGLE
            d.cornerRadius = 12f
            d.setColor(skin.head)
            swatch.background = d
            swatch.layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
            row.addView(swatch)

            val name = TextView(this)
            name.text = skin.name
            name.setTextColor(Color.WHITE)
            name.textSize = 17f
            val nlp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            nlp.leftMargin = dp(12)
            name.layoutParams = nlp
            row.addView(name)

            val btn = Button(this)
            btn.text = when {
                isCurrent -> "Выбран"
                isOwned -> "Выбрать"
                else -> skin.price.toString()
            }
            btn.isEnabled = !isCurrent
            btn.setOnClickListener {
                if (isOwned) {
                    p.edit().putString("skin", skin.id).apply()
                    buildList()
                } else if (coins >= skin.price) {
                    val newOwned = owned.toMutableSet()
                    newOwned.add(skin.id)
                    p.edit()
                        .putInt("coins", coins - skin.price)
                        .putStringSet("owned", newOwned)
                        .putString("skin", skin.id)
                        .apply()
                    buildList()
                } else {
                    coinsText.text = "Не хватает ${skin.price - coins} яблок"
                }
            }
            row.addView(btn)
            skinList.addView(row)
        }

        addLivesRow(p)
    }

    /** Товар «дополнительная жизнь»: 15 яблок или яблоки + апельсины (1 апельсин = 0,5 яблока). */
    private fun addLivesRow(p: SharedPreferences) {
        val bought = p.getInt("boughtLives", 0)

        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(12, 18, 12, 10)

        val icon = TextView(this)
        icon.text = "Жизнь"
        icon.setTextColor(Color.parseColor("#EF4444"))
        icon.textSize = 15f
        row.addView(icon)

        val name = TextView(this)
        name.text = "Доп. жизнь ($bought/5)"
        name.setTextColor(Color.WHITE)
        name.textSize = 17f
        val nlp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        nlp.leftMargin = dp(12)
        name.layoutParams = nlp
        row.addView(name)

        val btn = Button(this)
        btn.text = "15"
        if (bought >= 5) btn.isEnabled = false
        btn.setOnClickListener {
            val c = p.getInt("coins", 0)
            val b = p.getInt("boughtLives", 0)
            val o = p.getInt("oranges", 0)
            val price = 15

            when {
                b >= 5 -> coinsText.text = "Куплено максимум: 5"
                c >= price -> {
                    p.edit()
                        .putInt("coins", c - price)
                        .putInt("boughtLives", b + 1)
                        .apply()
                    buildList()
                }
                else -> {
                    // не хватает яблок: добираем апельсинами, 2 апельсина = 1 яблоко
                    val need = price - c
                    val parts = need * 2
                    if (o >= parts) {
                        var rest = o - parts
                        var bonus = 0
                        if (rest % 2 == 1) {
                            bonus = 1
                            rest -= 1
                        }
                        p.edit()
                            .putInt("coins", bonus)
                            .putInt("oranges", rest)
                            .putInt("boughtLives", b + 1)
                            .apply()
                        buildList()
                    } else {
                        coinsText.text =
                            "Не хватает ${need - o / 2} яблок или ${parts - o} апельсинов"
                    }
                }
            }
        }
        row.addView(btn)
        skinList.addView(row)
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
