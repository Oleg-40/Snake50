package com.example.snake

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var gameView: GameView
    private lateinit var sfx: Sfx

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        gameView = findViewById(R.id.gameView)
        val up = findViewById<Button>(R.id.up)
        val down = findViewById<Button>(R.id.down)
        val left = findViewById<Button>(R.id.left)
        val right = findViewById<Button>(R.id.right)
        val shop = findViewById<Button>(R.id.shop)

        sfx = Sfx(this)

        gameView.onEat = { sfx.eat() }
        gameView.onDie = { sfx.die() }
        gameView.onOrange = { poison -> if (poison) sfx.die() else sfx.eat() }

        up.setOnClickListener { gameView.turn(GameView.UP) }
        down.setOnClickListener { gameView.turn(GameView.DOWN) }
        left.setOnClickListener { gameView.turn(GameView.LEFT) }
        right.setOnClickListener { gameView.turn(GameView.RIGHT) }

        shop.setOnClickListener {
            startActivity(Intent(this, ShopActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        val p = getSharedPreferences("snake", MODE_PRIVATE)
        val skin = Shop.byId(p.getString("skin", "classic") ?: "classic")
        gameView.setSkin(skin.head, skin.body)
        gameView.setBoughtLives(p.getInt("boughtLives", 0))
        gameView.onLevel = { lvl -> p.edit().putInt("level", lvl).apply() }
        gameView.startAt(p.getInt("level", 1))
    }

    override fun onPause() {
        super.onPause()
        val prefs = getSharedPreferences("snake", MODE_PRIVATE)
        prefs.edit()
            .putInt("coins", prefs.getInt("coins", 0) + gameView.takeCoins())
            .putInt("oranges", prefs.getInt("oranges", 0) + gameView.takeOranges())
            .apply()
        gameView.pause()
    }

    override fun onDestroy() {
        super.onDestroy()
        sfx.release()
    }
}