package com.example.snake

import android.os.Bundle
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var gameView: GameView
    private lateinit var sfx: Sfx

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        sfx = Sfx(this)
        gameView = findViewById(R.id.gameView)

        val up: Button = findViewById(R.id.up)
        val down: Button = findViewById(R.id.down)
        val left: Button = findViewById(R.id.left)
        val right: Button = findViewById(R.id.right)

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
        sfx.release()
    }
}
