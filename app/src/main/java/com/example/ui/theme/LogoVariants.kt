package com.example.ui.theme

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.example.R

data class AreeLogoVariant(
    val id: String,
    val name: String,
    val subtitle: String,
    val aliasClassName: String,
    @DrawableRes val previewRes: Int,
    val accentHex: Color
)

object AreeLogos {
    val all: List<AreeLogoVariant> = listOf(
        AreeLogoVariant(
            id = "classic",
            name = "Classic Cyan",
            subtitle = "Signature Aree ribbon",
            aliasClassName = "com.example.AliasClassic",
            previewRes = R.drawable.aree_icon_fg_1798384894186,
            accentHex = Color(0xFF38BDF8)
        ),
        AreeLogoVariant(
            id = "rose",
            name = "Rose Velvet",
            subtitle = "Warm dusty rose & cream",
            aliasClassName = "com.example.AliasRose",
            previewRes = R.drawable.aree_logo_rose_1798387044032,
            accentHex = Color(0xFFF48FB1)
        ),
        AreeLogoVariant(
            id = "emerald",
            name = "Emerald Gold",
            subtitle = "Jade silk & champagne",
            aliasClassName = "com.example.AliasEmerald",
            previewRes = R.drawable.aree_logo_emerald_1798387044834,
            accentHex = Color(0xFF34D399)
        ),
        AreeLogoVariant(
            id = "lavender",
            name = "Lavender Pearl",
            subtitle = "Soft lilac & moonlight",
            aliasClassName = "com.example.AliasLavender",
            previewRes = R.drawable.aree_logo_lavender_1798387044573,
            accentHex = Color(0xFFC4B5FD)
        ),
        AreeLogoVariant(
            id = "burgundy",
            name = "Burgundy Gold",
            subtitle = "Royal wine & antique gold",
            aliasClassName = "com.example.AliasBurgundy",
            previewRes = R.drawable.aree_logo_burgundy_1798387044607,
            accentHex = Color(0xFFF5C97B)
        ),
        AreeLogoVariant(
            id = "champagne",
            name = "Champagne Ivory",
            subtitle = "Burnished bronze & linen",
            aliasClassName = "com.example.AliasChampagne",
            previewRes = R.drawable.aree_logo_champagne_1798387045402,
            accentHex = Color(0xFFD4A373)
        )
    )

    fun byId(id: String?): AreeLogoVariant = all.firstOrNull { it.id == id } ?: all.first()

    /**
     * Switches the active Android launcher icon via activity-alias components.
     * Note: Android launchers may briefly close/refresh the icon after changing.
     */
    fun applyLauncherLogo(context: Context, logoId: String) {
        val pm = context.packageManager
        val target = byId(logoId)
        all.forEach { variant ->
            val component = ComponentName(context.packageName, variant.aliasClassName)
            val newState = if (variant.id == target.id) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            if (pm.getComponentEnabledSetting(component) != newState) {
                pm.setComponentEnabledSetting(
                    component,
                    newState,
                    PackageManager.DONT_KILL_APP
                )
            }
        }
    }
}
