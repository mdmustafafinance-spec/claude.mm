package com.smsexpense.tracker.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Category
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

/** Stable color + icon per category so charts and lists stay visually consistent. */
object CategoryVisuals {
    private val palette: Map<String, Color> = mapOf(
        "Food & Dining" to Color(0xFFEF6C00),
        "Groceries" to Color(0xFF2E7D32),
        "Shopping" to Color(0xFF6A1B9A),
        "Transport" to Color(0xFF1565C0),
        "Bills & Utilities" to Color(0xFF00838F),
        "Entertainment" to Color(0xFFC2185B),
        "Health" to Color(0xFFD32F2F),
        "Transfers" to Color(0xFF455A64),
        "Investments" to Color(0xFF00695C),
        "Income" to Color(0xFF388E3C),
        "Other" to Color(0xFF757575)
    )

    private val icons: Map<String, ImageVector> = mapOf(
        "Food & Dining" to Icons.Filled.Fastfood,
        "Groceries" to Icons.Filled.ShoppingCart,
        "Shopping" to Icons.Filled.ShoppingBag,
        "Transport" to Icons.Filled.DirectionsCar,
        "Bills & Utilities" to Icons.Filled.ReceiptLong,
        "Entertainment" to Icons.Filled.Movie,
        "Health" to Icons.Filled.LocalHospital,
        "Transfers" to Icons.Filled.Payments,
        "Investments" to Icons.Filled.TrendingUp,
        "Income" to Icons.Filled.AccountBalance,
        "Other" to Icons.Filled.Category
    )

    fun color(category: String): Color = palette[category] ?: palette.getValue("Other")
    fun icon(category: String): ImageVector = icons[category] ?: Icons.Filled.Category

    val allCategories: List<String> = palette.keys.toList()
}
