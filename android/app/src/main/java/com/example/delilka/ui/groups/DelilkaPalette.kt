package com.example.delilka.ui.groups

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal object DelilkaPalette {
    val Primary = Color(0xFF5B5FEF)
    val PrimaryLight = Color(0xFFF0EFFD)
    val Background = Color(0xFFF5F6FA)
    val Surface = Color(0xFFFFFFFF)

    val TextPrimary = Color(0xFF1C1F29)
    val TextSecondary = Color(0xFF737887)
    val Border = Color(0xFFE5E8ED)
    val Divider = Color(0xFFCAC4D0)

    val DebtText = Color(0xFFF25459)
    val DebtBackground = Color(0xFFFCE8E9)
    val CreditText = Color(0xFF00A878)
    val CreditBackground = Color(0xFFDFF5EC)

    val AvatarMintBg = Color(0xFFBFEDE0)
    val AvatarMintText = Color(0xFF124D40)

    val AvatarLavenderBg = Color(0xFFD4CCFA)
    val AvatarLavenderText = Color(0xFF382568)

    val AvatarPeachBg = Color(0xFFFFD9B2)
    val AvatarPeachText = Color(0xFF783B13)

    val AvatarPinkBg = Color(0xFFFACCD9)
    val AvatarPinkText = Color(0xFF781F43)
}

internal fun avatarTextColorFor(badgeColor: Color): Color = when (badgeColor) {
    DelilkaPalette.AvatarMintBg -> DelilkaPalette.AvatarMintText
    DelilkaPalette.AvatarLavenderBg -> DelilkaPalette.AvatarLavenderText
    DelilkaPalette.AvatarPeachBg -> DelilkaPalette.AvatarPeachText
    DelilkaPalette.AvatarPinkBg -> DelilkaPalette.AvatarPinkText
    else -> DelilkaPalette.TextPrimary
}

@Composable
internal fun MemberBadgeAvatar(
    initials: String,
    badgeColor: Color,
    size: Dp = 44.dp
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(badgeColor),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials,
            fontSize = (size.value * 0.36f).sp,
            fontWeight = FontWeight.SemiBold,
            color = avatarTextColorFor(badgeColor)
        )
    }
}