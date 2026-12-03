package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class ChatWaveExtendedColors(
    val isDark: Boolean,
    val brandAccent: Color,
    val topBarBrandText: Color,
    val outgoingBubble: Color,
    val incomingBubble: Color,
    val outgoingText: Color,
    val incomingText: Color,
    val bubbleTimeText: Color,
    val readTickBlue: Color,
    val unreadBadge: Color,
    val statusRing: Color,
    val divider: Color,
    val chipContainer: Color,
    val chipSelectedContainer: Color,
    val chipSelectedText: Color,
    val navIndicator: Color,
    val inputPillBg: Color,
    val secondaryText: Color
)

val LocalChatWaveColors = staticCompositionLocalOf {
    ChatWaveExtendedColors(
        isDark = false,
        brandAccent = WhatsAppEmerald,
        topBarBrandText = WhatsAppEmerald,
        outgoingBubble = OutgoingBubbleLight,
        incomingBubble = IncomingBubbleLight,
        outgoingText = Color(0xFF111B21),
        incomingText = Color(0xFF111B21),
        bubbleTimeText = Color(0xFF667781),
        readTickBlue = ReadReceiptBlue,
        unreadBadge = UnreadBadgeGreen,
        statusRing = StatusRingGreen,
        divider = WhatsAppLightDivider,
        chipContainer = WhatsAppLightCard,
        chipSelectedContainer = NavIndicatorLight,
        chipSelectedText = Color(0xFF0A3622),
        navIndicator = NavIndicatorLight,
        inputPillBg = Color.White,
        secondaryText = Color(0xFF667781)
    )
}

private val LightColorScheme = lightColorScheme(
    primary = WhatsAppEmerald,
    onPrimary = Color.White,
    primaryContainer = NavIndicatorLight,
    onPrimaryContainer = Color(0xFF0A3622),
    secondary = WhatsAppTealDark,
    onSecondary = Color.White,
    secondaryContainer = WhatsAppLightCard,
    onSecondaryContainer = Color(0xFF111B21),
    background = WhatsAppLightBg,
    onBackground = Color(0xFF111B21),
    surface = WhatsAppLightBg,
    onSurface = Color(0xFF111B21),
    surfaceVariant = WhatsAppLightCard,
    onSurfaceVariant = Color(0xFF54656F),
    outline = WhatsAppLightDivider
)

private val DarkColorScheme = darkColorScheme(
    primary = WhatsAppEmerald,
    onPrimary = Color(0xFF002114),
    primaryContainer = NavIndicatorDark,
    onPrimaryContainer = Color(0xFFD8FDD2),
    secondary = WhatsAppTealDark,
    onSecondary = Color.White,
    secondaryContainer = WhatsAppDarkCard,
    onSecondaryContainer = Color(0xFFE9EDEF),
    background = WhatsAppDarkBg,
    onBackground = Color(0xFFE9EDEF),
    surface = WhatsAppDarkBg,
    onSurface = Color(0xFFE9EDEF),
    surfaceVariant = WhatsAppDarkCard,
    onSurfaceVariant = Color(0xFF8696A0),
    outline = WhatsAppDarkDivider
)

@Composable
fun ChatWaveTheme(
    darkThemePreference: String = "system",
    content: @Composable () -> Unit
) {
    val useDark = when (darkThemePreference) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }

    val colorScheme = if (useDark) DarkColorScheme else LightColorScheme
    val extendedColors = if (useDark) {
        ChatWaveExtendedColors(
            isDark = true,
            brandAccent = WhatsAppEmerald,
            topBarBrandText = Color(0xFFE9EDEF),
            outgoingBubble = OutgoingBubbleDark,
            incomingBubble = IncomingBubbleDark,
            outgoingText = Color(0xFFE9EDEF),
            incomingText = Color(0xFFE9EDEF),
            bubbleTimeText = Color(0xFF99A9B2),
            readTickBlue = ReadReceiptBlue,
            unreadBadge = UnreadBadgeGreen,
            statusRing = StatusRingGreen,
            divider = WhatsAppDarkDivider,
            chipContainer = WhatsAppDarkCard,
            chipSelectedContainer = NavIndicatorDark,
            chipSelectedText = Color(0xFFD8FDD2),
            navIndicator = NavIndicatorDark,
            inputPillBg = WhatsAppDarkCard,
            secondaryText = Color(0xFF8696A0)
        )
    } else {
        ChatWaveExtendedColors(
            isDark = false,
            brandAccent = WhatsAppEmerald,
            topBarBrandText = WhatsAppEmerald,
            outgoingBubble = OutgoingBubbleLight,
            incomingBubble = IncomingBubbleLight,
            outgoingText = Color(0xFF111B21),
            incomingText = Color(0xFF111B21),
            bubbleTimeText = Color(0xFF667781),
            readTickBlue = ReadReceiptBlue,
            unreadBadge = UnreadBadgeGreen,
            statusRing = StatusRingGreen,
            divider = WhatsAppLightDivider,
            chipContainer = WhatsAppLightCard,
            chipSelectedContainer = NavIndicatorLight,
            chipSelectedText = Color(0xFF0A3622),
            navIndicator = NavIndicatorLight,
            inputPillBg = Color.White,
            secondaryText = Color(0xFF667781)
        )
    }

    CompositionLocalProvider(LocalChatWaveColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
