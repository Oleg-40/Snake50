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
        val head = Shop.byId(p.getString("skin", "classic") ?: "classic").head
        val body = Shop.byId(p.getString("skin", "classic") ?: "classic").body
        gameView.setSkin(head, body)
        gameView.resume()
    }

    override fun onPause() {
        super.onPause()
        gameView.pause()
    }

    override fun onDestroy() {
        super.onDestroy()
        sfx.release()
    }
}
