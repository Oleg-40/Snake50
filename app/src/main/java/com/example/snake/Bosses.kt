package com.example.snake

/** Боссы: вид, снаряд и параметры отрисовки */
object Bosses {

    data class BossDef(
        val id: String,
        val name: String,
        val bodyColor: Int,
        val accentColor: Int,
        val projectile: Int,   // 0-камень, 1-лёд, 2-шип, 3-консерва, 4-жёлудь, 5-шишка
        val projectileName: String
    )

    val ALL = listOf(
        BossDef("cat", "Кот в сапогах", 0xFF8D6E63.toInt(), 0xFFFFC107.toInt(), 1, "лёд"),
        BossDef("dog", "Собака", 0xFFA1887F.toInt(), 0xFFFF7043.toInt(), 0, "камень"),
        BossDef("tree", "Дерево", 0xFF2E7D32.toInt(), 0xFF6D4C41.toInt(), 5, "шишка"),
        BossDef("wolf", "Серый волк", 0xFF616161.toInt(), 0xFFE53935.toInt(), 2, "шип"),
        BossDef("bear", "Медведь", 0xFF4E342E.toInt(), 0xFFEF6C00.toInt(), 0, "камень"),
        BossDef("owl", "Сова", 0xFF5D4037.toInt(), 0xFFFFB300.toInt(), 1, "лёд"),
        BossDef("snake", "Кобра", 0xFF33691E.toInt(), 0xFFAED581.toInt(), 2, "шип"),
        BossDef("crab", "Краб", 0xFFD84315.toInt(), 0xFFFF8A65.toInt(), 0, "камень"),
        BossDef("robot", "Робот", 0xFF37474F.toInt(), 0xFF00E5FF.toInt(), 3, "консерва"),
        BossDef("dragon", "Дракон", 0xFF4A148C.toInt(), 0xFFFFC400.toInt(), 1, "лёд")
    )

    fun forLevel(level: Int): BossDef? {
        if (level % 5 != 0) return null
        val index = (level / 5 - 1).coerceIn(0, ALL.size - 1)
        return ALL[index]
    }
}
