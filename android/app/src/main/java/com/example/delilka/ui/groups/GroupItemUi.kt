package com.example.delilka.ui.groups

import androidx.compose.ui.graphics.Color

data class GroupItemUi(
    val id: String,
    val name: String,
    val emoji: String,
    val iconBgColor: Color,
    val membersCount: Int,
    val myBalanceMinor: Long, // > 0 тебе должны, < 0 ты должен, 0 всё оплачено
    val avatarUri: String? = null
)