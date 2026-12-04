package com.example.snake

import android.content.Context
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

        coinsText.text = "Яблок: $coins"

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
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
