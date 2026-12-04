package com.example.snake

import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var gameView: GameView
    private lateinit var sfx: Sfx

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        gameView = findViewById(R.id.gameView)
        val levelText = findViewById<TextView>(R.id.level)
        val up = findViewById<Button>(R.id.up)
        val down = findViewById<Button>(R.id.down)
        val left = findViewById<Button>(R.id.left)
        val right = findViewById<Button>(R.id.right)

        sfx = Sfx(this)

        gameView.onLevel = { level -> levelText.text = "Уровень $level" }
        gameView.onEat = { sfx.eat() }
        gameView.onDie = { sfx.die() }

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
    }

    override fun onDestroy() {
        super.onDestroy()
        sfx.release()
    }
}
