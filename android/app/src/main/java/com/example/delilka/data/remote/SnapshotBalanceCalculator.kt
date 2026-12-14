package com.example.delilka.data.remote

import androidx.compose.ui.graphics.Color
import com.example.delilka.domain.GroupDetails
import com.example.delilka.domain.GroupMemberUi
import com.example.delilka.domain.MemberBalanceUi
import kotlin.math.abs

object SnapshotBalanceCalculator {

    private val badgePalette = listOf(
        Color(0xFFBCECE0),
        Color(0xFFD5D2FF),
        Color(0xFFFAD8B4),
        Color(0xFFF8C6D0),
        Color(0xFFCFF5E7)
    )

    fun mapMembers(members: List<MemberDto>, currentUserId: String?): List<GroupMemberUi> {
        return members.mapIndexed { index, dto ->
            val isMe = currentUserId != null && dto.userId == currentUserId
            val cleanName = if (isMe) "Ты (${dto.name})" else dto.name
            val initials = if (isMe) {
                "Ты"
            } else {
                dto.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
            }
            GroupMemberUi(
                id = dto.id,
                name = cleanName,
                initials = initials,
                badgeColor = badgePalette[index % badgePalette.size],
                isCurrentUser = isMe
            )
        }
    }

    fun buildDetails(
        snapshot: GroupSnapshotDto,
        currentUserId: String?,
        inviteLink: String?
    ): GroupDetails {
        val uiMembers = mapMembers(snapshot.members, currentUserId)
        val meMember = uiMembers.firstOrNull { it.isCurrentUser }
            ?: uiMembers.firstOrNull { it.id == snapshot.group.ownerMemberId }

        // Нетто-баланс каждого участника в группе: paid - share + confirmed repayments adjustments
        val netByMember = snapshot.members.associate { it.id to 0L }.toMutableMap()

        for (expense in snapshot.expenses) {
            if (expense.deletedAt != null) continue
            for (c in expense.data.contributions) {
                netByMember[c.memberId] = (netByMember[c.memberId] ?: 0L) + c.amountMinor
            }
            for (s in expense.data.shares) {
                netByMember[s.memberId] = (netByMember[s.memberId] ?: 0L) - s.amountMinor
            }
        }

        // Подтверждённые возвраты уменьшают долг отправителя и уменьшают требование получателя
        for (repayment in snapshot.repayments) {
            if (repayment.status == "confirmed") {
                netByMember[repayment.senderMemberId] =
                    (netByMember[repayment.senderMemberId] ?: 0L) + repayment.amountMinor
                netByMember[repayment.recipientMemberId] =
                    (netByMember[repayment.recipientMemberId] ?: 0L) - repayment.amountMinor
            }
        }

        val myId = meMember?.id
        val memberBalances = if (myId != null) {
            uiMembers
                .filter { it.id != myId }
                .mapNotNull { member ->
                    val raw = netByMember[member.id] ?: 0L
                    if (raw == 0L) null else MemberBalanceUi(member = member, balanceMinor = raw)
                }
        } else {
            emptyList()
        }

        val owedToYou = memberBalances.filter { it.balanceMinor > 0L }.sumOf { it.balanceMinor }
        val youOwe = memberBalances.filter { it.balanceMinor < 0L }.sumOf { abs(it.balanceMinor) }

        val count = snapshot.members.count { it.state == "active" }.coerceAtLeast(snapshot.members.size)
        val membersWord = when {
            count % 100 in 11..14 -> "участников"
            count % 10 == 1 -> "участник"
            count % 10 in 2..4 -> "участника"
            else -> "участников"
        }

        return GroupDetails(
            id = snapshot.group.id,
            name = snapshot.group.name,
            subtitle = "$count $membersWord · совместные расходы",
            inviteLink = inviteLink.orEmpty(),
            avatarUri = null,
            members = uiMembers,
            youOweMinor = youOwe,
            owedToYouMinor = owedToYou,
            balances = memberBalances
        )
    }
}