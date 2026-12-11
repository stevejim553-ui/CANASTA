package com.example.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BakeryDining
import androidx.compose.material.icons.rounded.Blender
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Egg
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.LocalBar
import androidx.compose.material.icons.rounded.LocalGroceryStore
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Sanitizer
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

data class ListColorOption(
    val key: String,
    val label: String,
    val accent: Color,
    val containerLight: Color,
    val containerDark: Color
)

data class ListIconOption(
    val key: String,
    val label: String,
    val icon: ImageVector
)

object ListCatalog {
    val colors: List<ListColorOption> = listOf(
        ListColorOption(
            key = "emerald",
            label = "Esmeralda",
            accent = Color(0xFF196849),
            containerLight = Color(0xFFE0F4E8),
            containerDark = Color(0xFF163829)
        ),
        ListColorOption(
            key = "terracotta",
            label = "Terracota",
            accent = Color(0xFFB8502C),
            containerLight = Color(0xFFFCE6DD),
            containerDark = Color(0xFF3E1F14)
        ),
        ListColorOption(
            key = "amber",
            label = "Ámbar",
            accent = Color(0xFFD08200),
            containerLight = Color(0xFFFFF0D4),
            containerDark = Color(0xFF3A2A0A)
        ),
        ListColorOption(
            key = "ocean",
            label = "Océano",
            accent = Color(0xFF1B6CA8),
            containerLight = Color(0xFFDDF0FD),
            containerDark = Color(0xFF122E45)
        ),
        ListColorOption(
            key = "plum",
            label = "Ciruela",
            accent = Color(0xFF7D438E),
            containerLight = Color(0xFFF3E4F7),
            containerDark = Color(0xFF321B3A)
        ),
        ListColorOption(
            key = "teal",
            label = "Turquesa",
            accent = Color(0xFF0E7C7B),
            containerLight = Color(0xFFD9F3F2),
            containerDark = Color(0xFF103434)
        ),
        ListColorOption(
            key = "coral",
            label = "Coral",
            accent = Color(0xFFC94A6A),
            containerLight = Color(0xFFFCE2E8),
            containerDark = Color(0xFF3F1824)
        ),
        ListColorOption(
            key = "olive",
            label = "Oliva",
            accent = Color(0xFF5D7A2A),
            containerLight = Color(0xFFEAF2D7),
            containerDark = Color(0xFF253212)
        ),
        ListColorOption(
            key = "indigo",
            label = "Índigo",
            accent = Color(0xFF4256B5),
            containerLight = Color(0xFFE3E7FA),
            containerDark = Color(0xFF1B2347)
        ),
        ListColorOption(
            key = "cocoa",
            label = "Cacao",
            accent = Color(0xFF7A5138),
            containerLight = Color(0xFFF3E7DF),
            containerDark = Color(0xFF332218)
        )
    )

    val listIcons: List<ListIconOption> = listOf(
        ListIconOption("basket", "Canasta", Icons.Rounded.ShoppingBasket),
        ListIconOption("cart", "Carrito", Icons.Rounded.ShoppingCart),
        ListIconOption("bag", "Bolsa", Icons.Rounded.ShoppingBag),
        ListIconOption("grocery", "Mercado", Icons.Rounded.LocalGroceryStore),
        ListIconOption("store", "Tienda", Icons.Rounded.Storefront),
        ListIconOption("restaurant", "Comida", Icons.Rounded.Restaurant),
        ListIconOption("bakery", "Panadería", Icons.Rounded.BakeryDining),
        ListIconOption("cafe", "Café", Icons.Rounded.Coffee),
        ListIconOption("home", "Hogar", Icons.Rounded.Home),
        ListIconOption("cleaning", "Limpieza", Icons.Rounded.CleaningServices),
        ListIconOption("pets", "Mascotas", Icons.Rounded.Pets),
        ListIconOption("celebration", "Fiesta", Icons.Rounded.Celebration)
    )

    val categoryIcons: List<ListIconOption> = listOf(
        ListIconOption("eco", "Frutas/Verduras", Icons.Rounded.Eco),
        ListIconOption("egg", "Lácteos/Huevos", Icons.Rounded.Egg),
        ListIconOption("kitchen", "Carnes/Fríos", Icons.Rounded.Kitchen),
        ListIconOption("bakery", "Panadería", Icons.Rounded.BakeryDining),
        ListIconOption("pantry", "Despensa", Icons.Rounded.Inventory2),
        ListIconOption("drinks", "Bebidas", Icons.Rounded.LocalBar),
        ListIconOption("cleaning", "Limpieza", Icons.Rounded.CleaningServices),
        ListIconOption("hygiene", "Higiene", Icons.Rounded.Spa),
        ListIconOption("sanitizer", "Farmacia", Icons.Rounded.Sanitizer),
        ListIconOption("blender", "Cocina", Icons.Rounded.Blender),
        ListIconOption("pets", "Mascotas", Icons.Rounded.Pets),
        ListIconOption("favorite", "Favoritos", Icons.Rounded.Favorite),
        ListIconOption("tag", "General", Icons.Rounded.Category)
    )

    fun colorOption(key: String?): ListColorOption =
        colors.find { it.key == key } ?: colors.first()

    fun listIconOption(key: String?): ListIconOption =
        listIcons.find { it.key == key } ?: listIcons.first()

    fun categoryIconOption(key: String?): ListIconOption =
        categoryIcons.find { it.key == key } ?: categoryIcons.last()
}
