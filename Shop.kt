package com.snake.two

/** Магазин скинов: покупка за яблоки */
object Shop {

    data class Skin(
        val id: String,
        val name: String,
        val price: Int,
        val bodyColor: Int,
        val headColor: Int
    )

    val SKINS = listOf(
        Skin("classic", "Классика", 0, 0xFF8BC34A.toInt(), 0xFFFFFFFF.toInt()),
        Skin("gold", "Золотая", 50, 0xFFFFD54F.toInt(), 0xFFFFF8E1.toInt()),
        Skin("fire", "Огненная", 120, 0xFFFF7043.toInt(), 0xFFFFEB3B.toInt()),
        Skin("ice", "Ледяная", 200, 0xFF4FC3F7.toInt(), 0xFFE1F5FE.toInt()),
        Skin("shadow", "Тень", 320, 0xFF616161.toInt(), 0xFFBDBDBD.toInt()),
        Skin("neon", "Неон", 500, 0xFF00E676.toInt(), 0xFFE040FB.toInt()),
        Skin("cosmos", "Космос", 800, 0xFF7C4DFF.toInt(), 0xFFFFFFFF.toInt())
    )

    fun byId(id: String?): Skin = SKINS.firstOrNull { it.id == id } ?: SKINS[0]
}
