package com.example.delilka.domain

import androidx.compose.ui.graphics.Color

data class GroupMemberUi(
    val id: String,
    val name: String,
    val initials: String,
    val badgeColor: Color,
    val isCurrentUser: Boolean = false
)

data class MemberBalanceUi(
    val member: GroupMemberUi,
    val balanceMinor: Long // > 0 тебе должен этот участник, < 0 ты должен ему
)

data class ExpenseItem(
    val id: String,
    val groupId: String,
    val title: String,
    val amountMinor: Long,
    val paidByMemberId: String,
    val splitBetweenMemberIds: List<String>,
    val createdAt: Long = System.currentTimeMillis()
)

data class GroupDetails(
    val id: String,
    val name: String,
    val subtitle: String,
    val inviteLink: String,
    val avatarUri: String? = null,
    val members: List<GroupMemberUi>,
    val youOweMinor: Long,
    val owedToYouMinor: Long,
    val balances: List<MemberBalanceUi>
)