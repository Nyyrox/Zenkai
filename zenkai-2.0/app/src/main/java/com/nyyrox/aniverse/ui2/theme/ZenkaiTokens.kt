package com.nyyrox.aniverse.ui2.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.R

/**
 * Step 1 — Design tokens measured from Mochy Music (reference/) and mochy-ui-ux skill.
 * Pure dark-only palette, white-alpha text ladder, Inter SemiBold default, tight tracking.
 */
object ZenkaiTokens {

    // Colors — reference/app/src/main/kotlin/com/mochyy/mochymusic/ui/theme/Theme.kt:34-56
    val Background = Color(0xFF000000)           // Theme.kt:49
    val Surface = Color(0xFF000000)              // Theme.kt:51
    val SurfaceVariant = Color(0xFF1A1A1A)       // Theme.kt:53
    val Primary = Color(0xFFE0E0E0)              // Theme.kt:41
    val OnPrimary = Color(0xFF000000)            // Theme.kt:42
    val PrimaryContainer = Color(0xFF333333)     // Theme.kt:43
    val OnPrimaryContainer = Color(0xFFFFFFFF)   // Theme.kt:44
    val Secondary = Color(0xFFB0B0B0)            // Theme.kt:45
    val OnSecondary = Color(0xFF000000)          // Theme.kt:46
    val SecondaryContainer = Color(0xFF2C2C2C)   // Theme.kt:47
    val OnSecondaryContainer = Color(0xFFFFFFFF) // Theme.kt:48
    val DefaultCoverColor = Color(0xFF8E8E8E)    // Theme.kt:34
    val GradientFallbackTop = Color(0xFF595959)    // Theme.kt:137
    val GradientFallbackBottom = Color(0xFF0D0D0D) // Theme.kt:137
    // CategoryBubble — reference/.../settings/MochySettingsScreen.kt:88-96
    val SettingsBubbleColor = Color(0xFF1C1C1E)         // MochySettingsScreen.kt:88
    val SettingsSelectedBubbleColor = Color(0xFF3A3A3E) // MochySettingsScreen.kt:89
    val SettingsIconBgColor = Color(0xFF333338)         // MochySettingsScreen.kt:94
    val SettingsBubbleCornerRadius = 22.dp              // MochySettingsScreen.kt:96
    // Pure monochrome: no accent color. Unread dots = Primary (#FFFFFF) with OnPrimary (#000000) count;
    // small labels/verified = TextPrimaryCard (0.92f) or OverlayFillMedium (0.12f) pill. Cover color only on Home hero wash.

    // Floating chrome — reference/app/src/main/kotlin/com/mochyy/mochymusic/ui/component/FrostedGlass.kt:36-47
    // GlassKit.kt:286 uses 48f shader units; tuned to 24.dp for Haze backdrop blur with solid #131313 fallback.
    val ChromeGlassColor = Color(0xFF131313)     // FrostedGlass.kt:36
    const val ChromeFrostAlpha = 0.78f           // FrostedGlass.kt:39
    val ChromeHazeBlurRadius = 24.dp             // Tuned for Haze (GlassKit.kt:286 = 48f shader units)
    const val ChromeOutlineWidthPx = 2f          // FrostedGlass.kt:42 (2 real device px)
    val ChromeOutlineColor = Color.White.copy(alpha = 0.05f)   // FrostedGlass.kt:43
    val ChromePillHighlight = Color.White.copy(alpha = 0.10f)  // FrostedGlass.kt (ChromeHighlightColor)
    val ChromeShadowColor = Color.Black.copy(alpha = 0.12f)    // FrostedGlass.kt:47
    val ChromeShadowRadius = 6.3.dp              // FrostedGlass.kt:47
    val ChromeShadowSpread = 2.dp                // FrostedGlass.kt:47

    // Text white-alpha ladder — tokens.md + HomeCards.kt:91,251 + AppNavigation.kt:172
    val TextPrimaryCard = Color.White.copy(alpha = 0.92f)   // HomeCards.kt:251
    val TextStrongSecondary = Color.White.copy(alpha = 0.85f)
    val NavUnlitIcon = Color.White.copy(alpha = 0.70f)      // AppNavigation.kt:172
    val TextSectionLabel = Color.White.copy(alpha = 0.69f)  // HomeCards.kt:91
    val TextIconMuted = Color.White.copy(alpha = 0.55f)
    val TextSubtitle = Color.White.copy(alpha = 0.50f)
    val TextTertiary = Color.White.copy(alpha = 0.45f)
    val OverlayFillSubtle = Color.White.copy(alpha = 0.08f)
    val OverlayFillMedium = Color.White.copy(alpha = 0.12f)
    val OverlayFillButton = Color.White.copy(alpha = 0.16f) // components.md: pill CTA / round icon (~15-20%)
    val PressHighlight = Color.White.copy(alpha = 0.10f)    // tokens.md

    // Dimensions — constants/Dimensions.kt:20-39, AppNavigation.kt:168,227, SubSettingsScaffold.kt:103, HomeCards.kt:61-62,93
    val NavBarHeight = 64.dp                     // AppNavigation.kt:168 / SlimNavBarHeight Dimensions.kt:21
    val NavBarMarginH = 24.dp                    // AppNavigation.kt:227
    val NavBarMarginV = 8.dp                     // AppNavigation.kt:227
    val MiniPlayerHeight = 64.dp                 // Dimensions.kt:22
    val MiniPlayerBottomSpacing = 4.dp           // Dimensions.kt:24
    val AppBarHeight = 64.dp                     // Dimensions.kt:26
    val ListItemHeight = 64.dp                   // Dimensions.kt:28
    val RowHeight = 64.dp                        // Dimensions.kt:28
    val SuggestionItemHeight = 56.dp             // Dimensions.kt:29
    val SearchBarHeight = 52.dp                  // SubSettingsScaffold.kt:103 (components.md)
    val SearchFilterHeight = 48.dp               // Dimensions.kt:30
    val ListThumbnailSize = 48.dp                // Dimensions.kt:31
    val SmallGridThumbnailHeight = 104.dp        // Dimensions.kt:32
    val GridThumbnailHeight = 164.dp             // Dimensions.kt:33
    val AlbumThumbnailSize = 144.dp              // Dimensions.kt:34
    val RoundIconButtonSize = 40.dp              // components.md (~40dp circle)
    val PlayerHorizontalPadding = 32.dp          // Dimensions.kt:39

    // Spacing — HomeCards.kt:61-62,93 & tokens.md
    val ScreenSidePadding = 24.dp                // tokens.md [shot]
    val HomeContentInset = 36.dp                 // HomeCards.kt:61
    val HomeCardSpacing = 15.dp                  // HomeCards.kt:62
    val HomeRowHeight = 54.dp                    // HomeCards.kt:93
    val SectionHeaderTapMargin = 12.dp           // HomeCards.kt:105
    val SectionGap = 20.dp                       // tokens.md [shot] ~16-24dp

    // Radii — Dimensions.kt:36-37, HomeCards.kt:92, tokens.md
    val ThumbnailCornerRadius = 6.dp             // Dimensions.kt:36
    val GridThumbnailCornerRadius = 12.dp        // Dimensions.kt:37
    val HomeRowCornerRadius = 14.dp              // HomeCards.kt:92
    val CardCornerRadius = 18.dp                 // tokens.md [freq]
    val HomeCardCornerRadius = 25.dp             // GestureScreen.kt:314,324 (DefaultCoverRadius = 25f)
    val ChipUnselectedCorner = 8.dp              // ChipsRow.kt:84
    val ChipSelectedCorner = 20.dp               // ChipsRow.kt:84
    val TrackHighlightCornerRadius = 22.dp       // tokens.md

    fun bottomChromeHeight(hasMiniPlayer: Boolean): Dp =
        NavBarHeight + (NavBarMarginV * 2) + if (hasMiniPlayer) MiniPlayerHeight + MiniPlayerBottomSpacing else 0.dp
}

// reference/app/src/main/kotlin/com/mochyy/mochymusic/ui/theme/Type.kt:17-25
val ZenkaiInterFontFamily = FontFamily(
    Font(R.font.inter_thin, FontWeight.Thin),
    Font(R.font.inter_extralight, FontWeight.ExtraLight),
    Font(R.font.inter_light, FontWeight.Light),
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

// reference/app/src/main/kotlin/com/mochyy/mochymusic/ui/theme/Type.kt:77-134
private val GlobalWeight = FontWeight.SemiBold
private val GlobalTracking = (-0.05).em

private fun interStyle(sizeSp: Int, lineSp: Int): TextStyle = TextStyle(
    fontFamily = ZenkaiInterFontFamily,
    fontWeight = GlobalWeight,
    fontSize = sizeSp.sp,
    lineHeight = lineSp.sp,
    letterSpacing = GlobalTracking,
)

val ZenkaiTypography = Typography(
    displayLarge = interStyle(57, 64),
    displayMedium = interStyle(45, 52),
    displaySmall = interStyle(36, 44),
    headlineLarge = interStyle(32, 40),
    headlineMedium = interStyle(28, 36),
    headlineSmall = interStyle(24, 32),
    titleLarge = interStyle(22, 28),
    titleMedium = interStyle(16, 24),
    titleSmall = interStyle(14, 20),
    bodyLarge = interStyle(16, 24),
    bodyMedium = interStyle(14, 20),
    bodySmall = interStyle(12, 16),
    labelLarge = interStyle(14, 20),
    labelMedium = interStyle(12, 16),
    labelSmall = interStyle(11, 16),
)

// Home text styles — reference/app/src/main/kotlin/com/mochyy/mochymusic/ui/component/HomeCards.kt:64-89
object ZenkaiHomeType {
    private val Tracking = (-0.06).em
    val Label = TextStyle(
        fontFamily = ZenkaiInterFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 19.sp,
        letterSpacing = Tracking,
    )
    val Title = TextStyle(
        fontFamily = ZenkaiInterFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 28.sp,
        letterSpacing = Tracking,
    )
    val CardTitle = TextStyle(
        fontFamily = ZenkaiInterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 17.sp,
        letterSpacing = (-0.03).em,
    )
    val CardSubtitle = TextStyle(
        fontFamily = ZenkaiInterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 15.sp,
        letterSpacing = (-0.02).em,
    )
    val Rank = TextStyle(
        fontFamily = ZenkaiInterFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        letterSpacing = Tracking,
    )
}

private val ZenkaiDarkColorScheme = darkColorScheme(
    primary = ZenkaiTokens.Primary,
    onPrimary = ZenkaiTokens.OnPrimary,
    primaryContainer = ZenkaiTokens.PrimaryContainer,
    onPrimaryContainer = ZenkaiTokens.OnPrimaryContainer,
    secondary = ZenkaiTokens.Secondary,
    onSecondary = ZenkaiTokens.OnSecondary,
    secondaryContainer = ZenkaiTokens.SecondaryContainer,
    onSecondaryContainer = ZenkaiTokens.OnSecondaryContainer,
    background = ZenkaiTokens.Background,
    onBackground = Color.White,
    surface = ZenkaiTokens.Surface,
    onSurface = Color.White,
    surfaceVariant = ZenkaiTokens.SurfaceVariant,
    onSurfaceVariant = Color.White,
    surfaceTint = ZenkaiTokens.Surface,
)

@Composable
fun ZenkaiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ZenkaiDarkColorScheme,
        typography = ZenkaiTypography,
    ) {
        ProvideTextStyle(value = ZenkaiTypography.bodyLarge, content = content)
    }
}
