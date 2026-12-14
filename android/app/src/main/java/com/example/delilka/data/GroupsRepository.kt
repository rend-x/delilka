package com.example.delilka.data

import androidx.compose.ui.graphics.Color
import com.example.delilka.domain.ExpenseItem
import com.example.delilka.domain.GroupDetails
import com.example.delilka.domain.GroupMemberUi
import com.example.delilka.domain.MemberBalanceUi
import com.example.delilka.ui.groups.GroupItemUi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.util.UUID
import kotlin.math.abs

interface GroupsRepository {
    val groups: StateFlow<List<GroupItemUi>>
    fun observeGroupDetails(groupId: String): Flow<GroupDetails?>
    suspend fun createGroup(name: String, avatarUri: String?): GroupItemUi
    suspend fun addExpense(
        groupId: String,
        title: String,
        amountMinor: Long,
        paidByMemberId: String,
        splitBetweenMemberIds: List<String>
    )
    suspend fun regenerateInviteLink(groupId: String): String
}

class InMemoryGroupsRepository : GroupsRepository {

    private data class StoredGroup(
        val id: String,
        val name: String,
        val emoji: String,
        val iconBgColor: Color,
        val avatarUri: String?,
        val inviteLink: String,
        val members: List<GroupMemberUi>
    )

    private val palette = listOf(
        Color(0xFFE0DEFF),
        Color(0xFFFCE2C4),
        Color(0xFFCFF5E7),
        Color(0xFFE8E4FF),
        Color(0xFFFFD8DF)
    )

    private val currentUser = GroupMemberUi(
        id = "me",
        name = "Ты",
        initials = "Ты",
        badgeColor = Color(0xFFBCECE0),
        isCurrentUser = true
    )

    private val storedGroups = MutableStateFlow(
        listOf(
            StoredGroup(
                id = "1",
                name = "Отпуск в Сочи",
                emoji = "🏖️",
                iconBgColor = Color(0xFFE0DEFF),
                avatarUri = null,
                inviteLink = "https://delilka.app/invite/sochi-2026",
                members = listOf(
                    currentUser,
                    GroupMemberUi("petya", "Петя", "П", Color(0xFFD5D2FF)),
                    GroupMemberUi("vasya", "Вася", "В", Color(0xFFFAD8B4)),
                    GroupMemberUi("sasha", "Саша", "С", Color(0xFFF8C6D0))
                )
            ),
            StoredGroup(
                id = "2",
                name = "Квартира на Ленина",
                emoji = "🏠",
                iconBgColor = Color(0xFFFCE2C4),
                avatarUri = null,
                inviteLink = "https://delilka.app/invite/lenina-flat",
                members = listOf(
                    currentUser,
                    GroupMemberUi("masha", "Маша", "М", Color(0xFFD5D2FF)),
                    GroupMemberUi("oleg", "Олег", "О", Color(0xFFF8C6D0))
                )
            ),
            StoredGroup(
                id = "3",
                name = "Др у Кати",
                emoji = "🎉",
                iconBgColor = Color(0xFFCFF5E7),
                avatarUri = null,
                inviteLink = "https://delilka.app/invite/katya-bday",
                members = listOf(
                    currentUser,
                    GroupMemberUi("katya", "Катя", "К", Color(0xFFFAD8B4))
                )
            )
        )
    )

    private val expenses = MutableStateFlow(
        listOf(
            // Демо-траты для «Отпуск в Сочи», чтобы на экране сразу было как на макете:
            // Петя должен тебе 620 ₽, ты должен Саше 460 ₽
            ExpenseItem(
                id = "exp_1",
                groupId = "1",
                title = "Такси из аэропорта",
                amountMinor = 1240_00L,
                paidByMemberId = "me",
                splitBetweenMemberIds = listOf("me", "petya")
            ),
            ExpenseItem(
                id = "exp_2",
                groupId = "1",
                title = "Ужин на набережной",
                amountMinor = 920_00L,
                paidByMemberId = "sasha",
                splitBetweenMemberIds = listOf("me", "sasha")
            )
        )
    )

    private val _groups = MutableStateFlow<List<GroupItemUi>>(emptyList())
    override val groups: StateFlow<List<GroupItemUi>> = _groups.asStateFlow()

    init {
        recalculateAllGroups()
    }

    override fun observeGroupDetails(groupId: String): Flow<GroupDetails?> {
        return kotlinx.coroutines.flow.combine(storedGroups, expenses) { groupsList, expensesList ->
            val group = groupsList.find { it.id == groupId } ?: return@combine null
            buildGroupDetails(group, expensesList.filter { it.groupId == groupId })
        }
    }

    override suspend fun createGroup(name: String, avatarUri: String?): GroupItemUi {
        val trimmedName = name.trim()
        val id = UUID.randomUUID().toString()
        val color = palette[abs(id.hashCode()) % palette.size]
        val inviteCode = id.take(8)

        val newStored = StoredGroup(
            id = id,
            name = trimmedName,
            emoji = resolveEmoji(trimmedName),
            iconBgColor = color,
            avatarUri = avatarUri,
            inviteLink = "https://delilka.app/invite/$inviteCode",
            members = listOf(currentUser)
        )

        storedGroups.update { current -> listOf(newStored) + current }
        recalculateAllGroups()

        return _groups.value.first { it.id == id }
    }

    override suspend fun addExpense(
        groupId: String,
        title: String,
        amountMinor: Long,
        paidByMemberId: String,
        splitBetweenMemberIds: List<String>
    ) {
        if (amountMinor <= 0L || splitBetweenMemberIds.isEmpty()) return

        val expense = ExpenseItem(
            id = UUID.randomUUID().toString(),
            groupId = groupId,
            title = title.trim().ifEmpty { "Общая трата" },
            amountMinor = amountMinor,
            paidByMemberId = paidByMemberId,
            splitBetweenMemberIds = splitBetweenMemberIds
        )
        expenses.update { current -> current + expense }
        recalculateAllGroups()
    }

    override suspend fun regenerateInviteLink(groupId: String): String {
        val newCode = UUID.randomUUID().toString().take(8)
        val newLink = "https://delilka.app/invite/$newCode"
        storedGroups.update { list ->
            list.map { if (it.id == groupId) it.copy(inviteLink = newLink) else it }
        }
        return newLink
    }

    private fun recalculateAllGroups() {
        val allExpenses = expenses.value
        _groups.value = storedGroups.value.map { group ->
            val details = buildGroupDetails(group, allExpenses.filter { it.groupId == group.id })
            val netBalance = details.owedToYouMinor - details.youOweMinor
            GroupItemUi(
                id = group.id,
                name = group.name,
                emoji = group.emoji,
                iconBgColor = group.iconBgColor,
                membersCount = group.members.size,
                myBalanceMinor = netBalance,
                avatarUri = group.avatarUri
            )
        }
    }

    private fun buildGroupDetails(
        group: StoredGroup,
        groupExpenses: List<ExpenseItem>
    ): GroupDetails {
        // Положительное значение для memberId = этот участник должен текущему пользователю ("me")
        // Отрицательное значение = текущий пользователь должен этому участнику
        val pairwiseWithMe = mutableMapOf<String, Long>()

        for (expense in groupExpenses) {
            val participants = expense.splitBetweenMemberIds
            if (participants.isEmpty()) continue

            val baseShare = expense.amountMinor / participants.size
            val remainder = (expense.amountMinor % participants.size).toInt()

            participants.forEachIndexed { index, participantId ->
                val share = baseShare + if (index < remainder) 1L else 0L
                if (participantId == expense.paidByMemberId) return@forEachIndexed

                when {
                    expense.paidByMemberId == currentUser.id -> {
                        pairwiseWithMe[participantId] =
                            (pairwiseWithMe[participantId] ?: 0L) + share
                    }
                    participantId == currentUser.id -> {
                        pairwiseWithMe[expense.paidByMemberId] =
                            (pairwiseWithMe[expense.paidByMemberId] ?: 0L) - share
                    }
                }
            }
        }

        val memberBalances = group.members
            .filter { !it.isCurrentUser }
            .mapNotNull { member ->
                val balance = pairwiseWithMe[member.id] ?: 0L
                if (balance == 0L) null else MemberBalanceUi(member = member, balanceMinor = balance)
            }

        val owedToYou = memberBalances.filter { it.balanceMinor > 0L }.sumOf { it.balanceMinor }
        val youOwe = memberBalances.filter { it.balanceMinor < 0L }.sumOf { abs(it.balanceMinor) }

        val count = group.members.size
        val membersWord = when {
            count % 100 in 11..14 -> "участников"
            count % 10 == 1 -> "участник"
            count % 10 in 2..4 -> "участника"
            else -> "участников"
        }

        return GroupDetails(
            id = group.id,
            name = group.name,
            subtitle = "$count $membersWord · совместные расходы",
            inviteLink = group.inviteLink,
            avatarUri = group.avatarUri,
            members = group.members,
            youOweMinor = youOwe,
            owedToYouMinor = owedToYou,
            balances = memberBalances
        )
    }

    private fun resolveEmoji(name: String): String {
        val lower = name.lowercase()
        return when {
            "сочи" in lower || "отпуск" in lower || "море" in lower -> "🏖️"
            "квартира" in lower || "дом" in lower || "аренда" in lower -> "🏠"
            "др" in lower || "день" in lower || "пати" in lower -> "🎉"
            "друзья" in lower -> "👥"
            else -> "💰"
        }
    }
}