package com.example.delilka.ui.groups

import androidx.compose.ui.graphics.Color

data class GroupItemUi(
    val id: String,
    val name: String,
    val emoji: String,
    val iconBgColor: Color,
    val membersCount: Int,
    val myBalanceMinor: Long,
    val owedToYouMinor: Long = 0L,
    val youOweMinor: Long = 0L,
    val avatarUri: String? = null
)