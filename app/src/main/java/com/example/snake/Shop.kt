package com.example.snake

/** Скин змейки: цвет головы и тела, цена в яблоках. */
data class Skin(
    val id: String,
    val name: String,
    val head: Int,
    val body: Int,
    val price: Int
)

object Shop {

    val SKINS = listOf(
        Skin("classic", "Классика", 0xFF22C55E.toInt(), 0xFF16A34A.toInt(), 0),
        Skin("ice", "Лёд", 0xFF93C5FD.toInt(), 0xFF3B82F6.toInt(), 30),
        Skin("fire", "Огонь", 0xFFF97316.toInt(), 0xFFDC2626.toInt(), 60),
        Skin("gold", "Золото", 0xFFFDE047.toInt(), 0xFFEAB308.toInt(), 100),
        Skin("toxic", "Токсин", 0xFFA3E635.toInt(), 0xFF65A30D.toInt(), 150),
        Skin("ghost", "Призрак", 0xFFE5E7EB.toInt(), 0xFF9CA3AF.toInt(), 220),
        Skin("void", "Пустота", 0xFFA78BFA.toInt(), 0xFF6D28D9.toInt(), 300)
    )

    fun byId(id: String): Skin = SKINS.firstOrNull { it.id == id } ?: SKINS[0]
}
