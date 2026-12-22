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

    fun mapMembers(
        members: List<MemberDto>,
        currentUserId: String?,
        ownerMemberId: String
    ): List<GroupMemberUi> {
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
        val uiMembers = mapMembers(snapshot.members, currentUserId, snapshot.group.ownerMemberId)
        val meMember = uiMembers.firstOrNull { it.isCurrentUser }
        val myId = meMember?.id

        val pairwiseRelativeToMe = if (myId == null) {
            emptyMap()
        } else {
            PairwiseDebtCalculator.balancesRelativeTo(
                myId = myId,
                expenses = snapshot.expenses
                    .filter { it.deletedAt == null }
                    .map { expense ->
                        PairwiseDebtCalculator.Expense(
                            contributions = expense.data.contributions.map {
                                PairwiseDebtCalculator.Part(it.memberId, it.amountMinor)
                            },
                            shares = expense.data.shares.map {
                                PairwiseDebtCalculator.Part(it.memberId, it.amountMinor)
                            }
                        )
                    },
                repayments = snapshot.repayments
                    .filter { it.status == "confirmed" }
                    .map {
                        PairwiseDebtCalculator.Repayment(
                            senderId = it.senderMemberId,
                            recipientId = it.recipientMemberId,
                            amountMinor = it.amountMinor
                        )
                    }
            )
        }

        val memberBalances = uiMembers
            .filter { it.id != myId }
            .map { member ->
                MemberBalanceUi(
                    member = member,
                    balanceMinor = pairwiseRelativeToMe[member.id] ?: 0L
                )
            }
            .sortedWith { a, b ->
                val groupA = when {
                    a.balanceMinor > 0L -> 0
                    a.balanceMinor < 0L -> 1
                    else -> 2
                }
                val groupB = when {
                    b.balanceMinor > 0L -> 0
                    b.balanceMinor < 0L -> 1
                    else -> 2
                }
                if (groupA != groupB) return@sortedWith groupA.compareTo(groupB)

                val absCmp = abs(b.balanceMinor).compareTo(abs(a.balanceMinor))
                if (absCmp != 0) return@sortedWith absCmp

                a.member.name.compareTo(b.member.name)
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