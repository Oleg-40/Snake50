package com.snake.two

import android.app.AlertDialog
import android.content.SharedPreferences
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var game: GameView
    private lateinit var status: TextView
    private lateinit var prefs: SharedPreferences
    private lateinit var sfx: Sfx

    private var level = 1
    private var locale = GameView.Locale.LAWN
    private var speed = GameView.Speed.NORMAL

    private var coins = 0
    private var extraHeartsLeft = 0
    private var spent = 0
    private var currentSkin = "classic"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = getSharedPreferences("snake", MODE_PRIVATE)
        level = prefs.getInt("level", 1)
        locale = GameView.Locale.valueOf(prefs.getString("locale", GameView.Locale.LAWN.name) ?: GameView.Locale.LAWN.name)
        speed = GameView.Speed.valueOf(prefs.getString("speed", GameView.Speed.NORMAL.name) ?: GameView.Speed.NORMAL.name)
        coins = prefs.getInt("coins", 0)
        spent = prefs.getInt("spent", 0)
        currentSkin = prefs.getString("skin", "classic") ?: "classic"
        extraHeartsLeft = prefs.getInt("extraHearts", 0)

        sfx = Sfx(this)

        game = findViewById(R.id.game)
        status = findViewById(R.id.status)

        game.onStatus = { text -> refreshStatus() }
        game.onBossThrow = { sfx.hurt() }
        game.onMessage = { msg -> Toast.makeText(this, msg, Toast.LENGTH_SHORT).show() }
        game.onApple = {
            coins++
            sfx.eat()
            prefs.edit().putInt("coins", coins).apply()
            if (coins > record()) {
                prefs.edit().putInt("record", coins).apply()
            }
            refreshStatus()
        }
        game.onHurt = { sfx.hurt() }
        game.onLose = { sfx.lose() }
        game.onWin = { sfx.win() }
        game.onDeathAnim = { sfx.buzz(120) }
        game.onProblems = {
            if (extraHeartsLeft > 0) {
                extraHeartsLeft--
                prefs.edit().putInt("extraHearts", extraHeartsLeft).apply()
                refreshStatus()
            }
        }
        game.setExtraHearts(extraHeartsLeft)

        game.onLevelComplete = { finishedLevel ->
            val unlocked = prefs.getInt("unlocked", 1)
            if (finishedLevel + 1 > unlocked) {
                prefs.edit().putInt("unlocked", (finishedLevel + 1).coerceAtMost(GameView.MAX_LEVEL)).apply()
            }
            saveProgress(finishedLevel + 1)
            if (finishedLevel >= GameView.MAX_LEVEL) {
                showDialog("Победа!", "Все ${GameView.MAX_LEVEL} уровней пройдены. Яблок всего: $coins\nРекорд: ${record()}") {
                    saveProgress(1)
                    applyExtraHeartsIfReady(); game.configure(1, locale, speed)
                }
            } else {
                showDialog(
                    "Уровень $finishedLevel пройден",
                    "Дальше уровень ${finishedLevel + 1}.\nЯблок: $coins\nРекорд: ${record()}"
                ) {
                    level = finishedLevel + 1
                    applyExtraHeartsIfReady(); game.configure(level, locale, speed)
                }
            }
        }
        game.onGameOver = { lvl ->
            showDialog("Игра окончена", "Уровень $lvl начнётся заново.\nРекорд: ${record()}") {
                applyExtraHeartsIfReady(); game.configure(lvl, locale, speed)
            }
        }
findViewById<Button>(R.id.btnUp).setOnClickListener { game.turn(0, -1) }
        findViewById<Button>(R.id.btnDown).setOnClickListener { game.turn(0, 1) }
        findViewById<Button>(R.id.btnLeft).setOnClickListener { game.turn(-1, 0) }
        findViewById<Button>(R.id.btnRight).setOnClickListener { game.turn(1, 0) }
        findViewById<Button>(R.id.btnPause).setOnClickListener { game.togglePause() }
        findViewById<Button>(R.id.btnRestart).setOnClickListener { game.restart() }
        findViewById<Button>(R.id.btnMenu).setOnClickListener { showSettings() }
        findViewById<Button>(R.id.btnShop).setOnClickListener { showShop() }

        game.setSkin(Shop.byId(currentSkin))
        applyExtraHeartsIfReady(); game.configure(level, locale, speed)
        refreshStatus()
        showSettings()
    }

    private fun record(): Int = prefs.getInt("record", 0)

    private fun refreshStatus() {
        val boss = game.bossInfo()
        val bossText = if (boss.third) "   БОСС ${boss.first}/${boss.second}" else ""
        val heartsText = if (extraHeartsLeft > 0) "   +♥ $extraHeartsLeft" else ""
        status.text = "Уровень $level · ${locale.title}$bossText   Яблок: $coins   Рекорд: ${record()}$heartsText"
    }

    private fun applyExtraHearts() {
        game.setExtraHearts(extraHeartsLeft)
    }

    private fun applyExtraHeartsIfReady() {
        try { game.setExtraHearts(extraHeartsLeft) } catch (e: Exception) { }
    }

    private fun saveProgress(nextLevel: Int) {
        level = nextLevel.coerceIn(1, GameView.MAX_LEVEL)
        prefs.edit()
            .putInt("level", level)
            .putString("locale", locale.name)
            .putString("speed", speed.name)
            .putInt("coins", coins)
            .putString("skin", currentSkin)
            .apply()
        refreshStatus()
    }

    private fun showShop() {
        val owned = prefs.getStringSet("owned", setOf("classic"))?.toMutableSet() ?: mutableSetOf("classic")
        val heartPrice = 15
        val names = (listOf("Сердечко +1 на уровень — $heartPrice яблок (в запасе: $extraHeartsLeft)") +
            Shop.SKINS.map { sk ->
                val state = when {
                    sk.id == currentSkin -> "надето"
                    owned.contains(sk.id) -> "куплено"
                    else -> "${sk.price} яблок"
                }
                "${sk.name} — $state"
            }).toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("Магазин · яблок: $coins")
            .setItems(names) { _, i ->
                if (i == 0) {
                    if (extraHeartsLeft >= 9) {
                        Toast.makeText(this, "Больше девяти в запас не берём", Toast.LENGTH_SHORT).show()
                    } else if (coins >= heartPrice) {
                        coins -= heartPrice
                        spent += heartPrice
                        extraHeartsLeft++
                        prefs.edit().putInt("coins", coins).putInt("spent", spent)
                            .putInt("extraHearts", extraHeartsLeft).apply()
                        applyExtraHearts()
                        sfx.buy()
                        refreshStatus()
                        Toast.makeText(this, "Куплено сердечко. В запасе: $extraHeartsLeft", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(this, "Не хватает ${heartPrice - coins} яблок", Toast.LENGTH_SHORT).show()
                    }
                    return@setItems
                }
                val skin = Shop.SKINS[i - 1]
                if (owned.contains(skin.id)) {
                    currentSkin = skin.id
                    game.setSkin(skin)
                    saveProgress(level)Toast.makeText(this, "Надето: ${skin.name}", Toast.LENGTH_SHORT).show()
                } else if (coins >= skin.price) {
                    coins -= skin.price
                    owned.add(skin.id)
                    spent += skin.price
                    prefs.edit().putInt("spent", spent).apply()
                    currentSkin = skin.id
                    prefs.edit().putStringSet("owned", owned).apply()
                    game.setSkin(skin)
                    sfx.buy()
                    saveProgress(level)
                    Toast.makeText(this, "Куплено: ${skin.name}", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "Не хватает ${skin.price - coins} яблок", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Закрыть", null)
            .show()
    }

    private fun showSettings() {
        val locales = GameView.Locale.values().map { it.title }.toTypedArray()
        val speeds = GameView.Speed.values().map { it.title }.toTypedArray()
        val unlocked = prefs.getInt("unlocked", 1).coerceIn(1, GameView.MAX_LEVEL)
        val levels = (1..unlocked).map { "Уровень $it" }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("Выбор уровня")
            .setItems(levels) { _, idx ->
                level = idx + 1
                chooseLocaleAndSpeed()
            }
            .setNegativeButton("Продолжить") { d, _ -> d.dismiss() }
            .show()
    }

    private fun chooseLocaleAndSpeed() {
        val locales = GameView.Locale.values().map { it.title }.toTypedArray()
        val speeds = GameView.Speed.values().map { it.title }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("Уровень $level · Локация")
            .setItems(locales) { _, lc ->
                locale = GameView.Locale.values()[lc]
                AlertDialog.Builder(this)
                    .setTitle("Скорость")
                    .setItems(speeds) { _, sp ->
                        speed = GameView.Speed.values()[sp]
                        saveProgress(level)
                        applyExtraHeartsIfReady(); game.configure(level, locale, speed)
                    }
                    .setPositiveButton("Начать", null)
                    .show()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun showDialog(title: String, message: String, onOk: () -> Unit) {
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(message)
            .setCancelable(false)
            .setPositiveButton("ОК") { _, _ -> onOk() }
            .show()
    }

    override fun onPause() {
        super.onPause()
        game.pauseOnBackground()
    }

    override fun onDestroy() {
        sfx.release()
        super.onDestroy()
    }
}
