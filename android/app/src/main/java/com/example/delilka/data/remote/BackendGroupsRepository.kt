package com.example.delilka.data.remote

import androidx.compose.ui.graphics.Color
import com.example.delilka.data.GroupsRepository
import com.example.delilka.domain.GroupDetails
import com.example.delilka.ui.groups.GroupItemUi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import java.util.UUID
import kotlin.math.abs

class BackendGroupsRepository(
    private val apiClient: DelilkaApiClient,
    private val sessionStore: SessionStore
) : GroupsRepository {

    private val palette = listOf(
        Color(0xFFE0DEFF),
        Color(0xFFFCE2C4),
        Color(0xFFCFF5E7),
        Color(0xFFE8E4FF),
        Color(0xFFFFD8DF)
    )

    private val _groups = MutableStateFlow<List<GroupItemUi>>(emptyList())
    override val groups: StateFlow<List<GroupItemUi>> = _groups.asStateFlow()

    private val snapshotsByGroup = MutableStateFlow(emptyMap<String, GroupSnapshotDto>())
    private val inviteLinksByGroup = MutableStateFlow(emptyMap<String, String>())
    private val closedExpenseIdsByGroup = MutableStateFlow(emptyMap<String, Set<String>>())
    private val zeroedMemberIdsByGroup = MutableStateFlow(emptyMap<String, Set<String>>())

    fun groupNameOrDefault(groupId: String): String =
        snapshotsByGroup.value[groupId]?.group?.name?.ifBlank { "Группа" } ?: "Группа"

    suspend fun markMemberPaidZero(
        groupId: String,
        memberId: String,
        tryBackendDeleteExpenses: Boolean = false
    ) {
        // 1. Сразу фиксируем локальное обнуление, чтобы баланс стал 0 с первого клика
        zeroedMemberIdsByGroup.update { map ->
            val updated = map[groupId].orEmpty() + memberId
            map + (groupId to updated)
        }

        val snapshot = snapshotsByGroup.value[groupId]
        if (snapshot != null) {
            val closedIds = closedExpenseIdsByGroup.value[groupId].orEmpty()
            val relatedExpenseIds = snapshot.expenses
                .filter { expense ->
                    expense.id !in closedIds && (
                            expense.createdBy == memberId ||
                                    expense.data.contributions.any { it.memberId == memberId } ||
                                    expense.data.shares.any { it.memberId == memberId }
                            )
                }
                .map { it.id }

            if (relatedExpenseIds.isNotEmpty()) {
                closedExpenseIdsByGroup.update { map ->
                    val updated = map[groupId].orEmpty() + relatedExpenseIds
                    map + (groupId to updated)
                }
            }

            if (tryBackendDeleteExpenses) {
                for (expenseId in relatedExpenseIds) {
                    runCatching {
                        deleteExpense(
                            groupId = groupId,
                            expenseId = expenseId,
                            allowLocalFallback = true,
                            refreshAfterSuccess = true
                        )
                    }
                }
            }
            syncGroupItemFromSnapshot(snapshot)
        }
    }

    suspend fun closeLatestExpense(groupId: String): Pair<String, Boolean>? {
        val snapshot = snapshotsByGroup.value[groupId] ?: refreshSnapshot(groupId)
        val closedIds = closedExpenseIdsByGroup.value[groupId].orEmpty()
        val target = snapshot.expenses.firstOrNull { it.id !in closedIds } ?: return null
        val closedLocally = deleteExpense(
            groupId = groupId,
            expenseId = target.id,
            allowLocalFallback = true
        )
        return target.data.title to closedLocally
    }

    fun markExpenseClosedLocally(groupId: String, expenseId: String) {
        closedExpenseIdsByGroup.update { map ->
            val updated = map[groupId].orEmpty() + expenseId
            map + (groupId to updated)
        }
    }

    fun reopenExpenseLocally(groupId: String, expenseId: String) {
        closedExpenseIdsByGroup.update { map ->
            val updated = map[groupId].orEmpty() - expenseId
            map + (groupId to updated)
        }
    }

    suspend fun refreshGroups() {
        val groupDtos = apiClient.getGroups(archived = false)
        val currentUserId = sessionStore.getSession()?.userId
        val links = inviteLinksByGroup.value
        val closedByGroup = closedExpenseIdsByGroup.value
        val zeroedByGroup = zeroedMemberIdsByGroup.value

        val items = groupDtos.map { dto ->
            val cachedSnapshot = snapshotsByGroup.value[dto.id]
            val snapshot = if (cachedSnapshot == null || cachedSnapshot.group.revision != dto.revision) {
                runCatching { apiClient.getSnapshot(dto.id) }.getOrNull()?.also { fresh ->
                    snapshotsByGroup.update { it + (dto.id to fresh) }
                } ?: cachedSnapshot
            } else {
                cachedSnapshot
            }

            val details = if (snapshot != null) {
                val effectiveSnapshot = filterClosedExpenses(snapshot, closedByGroup[dto.id].orEmpty())
                applyZeroedMembers(
                    details = SnapshotBalanceCalculator.buildDetails(
                        snapshot = effectiveSnapshot,
                        currentUserId = currentUserId,
                        inviteLink = links[dto.id]
                    ),
                    zeroedMemberIds = zeroedByGroup[dto.id].orEmpty()
                )
            } else {
                null
            }

            val owedToYouMinor = details?.owedToYouMinor ?: 0L
            val youOweMinor = details?.youOweMinor ?: 0L
            val netMinor = owedToYouMinor - youOweMinor

            GroupItemUi(
                id = dto.id,
                name = dto.name,
                emoji = resolveEmoji(dto.name),
                iconBgColor = palette[abs(dto.id.hashCode()) % palette.size],
                membersCount = snapshot?.members?.count { it.state == "active" } ?: 1,
                myBalanceMinor = netMinor,
                owedToYouMinor = owedToYouMinor,
                youOweMinor = youOweMinor,
                avatarUri = null
            )
        }
        _groups.value = items
    }

    suspend fun refreshSnapshot(groupId: String): GroupSnapshotDto {
        val snapshot = apiClient.getSnapshot(groupId)
        snapshotsByGroup.update { it + (groupId to snapshot) }
        syncGroupItemFromSnapshot(snapshot)
        return snapshot
    }

    override fun observeGroupDetails(groupId: String): Flow<GroupDetails?> {
        return combine(
            snapshotsByGroup,
            inviteLinksByGroup,
            closedExpenseIdsByGroup,
            zeroedMemberIdsByGroup
        ) { snapshots, links, closedMap, zeroedMap ->
            val rawSnapshot = snapshots[groupId] ?: return@combine null
            val effectiveSnapshot = filterClosedExpenses(rawSnapshot, closedMap[groupId].orEmpty())
            val built = SnapshotBalanceCalculator.buildDetails(
                snapshot = effectiveSnapshot,
                currentUserId = sessionStore.getSession()?.userId,
                inviteLink = links[groupId]
            )
            applyZeroedMembers(built, zeroedMap[groupId].orEmpty())
        }
    }

    override suspend fun createGroup(name: String, avatarUri: String?): GroupItemUi {
        val created = apiClient.createGroup(name.trim())
        val snapshot = refreshSnapshot(created.id)
        refreshGroups()
        return _groups.value.firstOrNull { it.id == snapshot.group.id }
            ?: GroupItemUi(
                id = created.id,
                name = created.name,
                emoji = resolveEmoji(created.name),
                iconBgColor = palette[abs(created.id.hashCode()) % palette.size],
                membersCount = 1,
                myBalanceMinor = 0L,
                owedToYouMinor = 0L,
                youOweMinor = 0L,
                avatarUri = avatarUri
            )
    }

    override suspend fun addExpense(
        groupId: String,
        title: String,
        amountMinor: Long,
        paidByMemberId: String,
        splitBetweenMemberIds: List<String>
    ) {
        if (amountMinor <= 0L) {
            throw IllegalArgumentException("Сумма траты должна быть больше нуля")
        }
        val payerId = paidByMemberId.takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("Выберите, кто оплатил трату")

        val targetIds = splitBetweenMemberIds
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .ifEmpty { listOf(payerId) }

        var snapshot = snapshotsByGroup.value[groupId] ?: refreshSnapshot(groupId)
        val expenseData = buildEqualExpenseData(
            title = title.trim().ifEmpty { "Общая трата" },
            amountMinor = amountMinor,
            paidByMemberId = payerId,
            splitBetweenMemberIds = targetIds
        )
        val key = UUID.randomUUID().toString()

        try {
            apiClient.createExpense(
                groupId = groupId,
                ifMatchEtag = snapshot.etag,
                expense = expenseData,
                idempotencyKey = key
            )
        } catch (e: ApiHttpException) {
            if (e.statusCode == 412) {
                snapshot = refreshSnapshot(groupId)
                apiClient.createExpense(
                    groupId = groupId,
                    ifMatchEtag = snapshot.etag,
                    expense = expenseData,
                    idempotencyKey = key
                )
            } else {
                throw e
            }
        }

        // Новая трата отменяет прошлое локальное обнуление участников этой группы
        zeroedMemberIdsByGroup.update { it - groupId }
        refreshSnapshot(groupId)
        refreshGroups()
    }

    suspend fun deleteExpense(
        groupId: String,
        expenseId: String,
        allowLocalFallback: Boolean = true,
        refreshAfterSuccess: Boolean = true
    ): Boolean {
        var snapshot = snapshotsByGroup.value[groupId] ?: refreshSnapshot(groupId)
        val key = UUID.randomUUID().toString()

        return try {
            apiClient.deleteExpense(
                groupId = groupId,
                expenseId = expenseId,
                ifMatchEtag = snapshot.etag,
                idempotencyKey = key
            )
            reopenExpenseLocally(groupId, expenseId)
            if (refreshAfterSuccess) {
                refreshSnapshot(groupId)
                refreshGroups()
            }
            false
        } catch (e: ApiHttpException) {
            if (e.statusCode == 412) {
                snapshot = refreshSnapshot(groupId)
                apiClient.deleteExpense(
                    groupId = groupId,
                    expenseId = expenseId,
                    ifMatchEtag = snapshot.etag,
                    idempotencyKey = key
                )
                reopenExpenseLocally(groupId, expenseId)
                if (refreshAfterSuccess) {
                    refreshSnapshot(groupId)
                    refreshGroups()
                }
                false
            } else if (allowLocalFallback && (e.statusCode == 403 || e.statusCode == 404)) {
                markExpenseClosedLocally(groupId, expenseId)
                snapshotsByGroup.value[groupId]?.let(::syncGroupItemFromSnapshot)
                true
            } else {
                throw e
            }
        }
    }

    suspend fun addMember(groupId: String, name: String): MemberDto {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "Имя участника не может быть пустым" }

        var snapshot = snapshotsByGroup.value[groupId] ?: refreshSnapshot(groupId)
        val created = try {
            apiClient.addMember(
                groupId = groupId,
                ifMatchEtag = snapshot.etag,
                name = cleanName
            )
        } catch (e: ApiHttpException) {
            if (e.statusCode == 412) {
                snapshot = refreshSnapshot(groupId)
                apiClient.addMember(
                    groupId = groupId,
                    ifMatchEtag = snapshot.etag,
                    name = cleanName
                )
            } else {
                throw e
            }
        }

        refreshSnapshot(groupId)
        refreshGroups()
        return created
    }

    suspend fun removeMember(
        groupId: String,
        memberId: String,
        idempotencyKey: String? = null
    ) {
        var snapshot = snapshotsByGroup.value[groupId] ?: refreshSnapshot(groupId)
        val key = idempotencyKey ?: UUID.randomUUID().toString()

        try {
            apiClient.removeMember(
                groupId = groupId,
                memberId = memberId,
                ifMatchEtag = snapshot.etag,
                idempotencyKey = key
            )
        } catch (e: ApiHttpException) {
            if (e.statusCode == 412) {
                snapshot = refreshSnapshot(groupId)
                apiClient.removeMember(
                    groupId = groupId,
                    memberId = memberId,
                    ifMatchEtag = snapshot.etag,
                    idempotencyKey = key
                )
            } else {
                throw e
            }
        }

        zeroedMemberIdsByGroup.update { map ->
            val updated = map[groupId].orEmpty() - memberId
            if (updated.isEmpty()) map - groupId else map + (groupId to updated)
        }
        refreshSnapshot(groupId)
        refreshGroups()
    }

    override suspend fun regenerateInviteLink(groupId: String): String =
        regenerateInviteLink(groupId = groupId, idempotencyKey = UUID.randomUUID().toString())

    suspend fun regenerateInviteLink(
        groupId: String,
        idempotencyKey: String
    ): String {
        val invitation = apiClient.createInvitation(
            groupId = groupId,
            idempotencyKey = idempotencyKey
        )
        inviteLinksByGroup.update { it + (groupId to invitation.url) }
        return invitation.url
    }

    suspend fun createLinkInvitation(groupId: String, memberId: String): InvitationDto =
        apiClient.createLinkInvitation(groupId = groupId, memberId = memberId)

    suspend fun getInvitationPreview(invitationCode: String): InvitationPreviewDto =
        apiClient.getInvitationPreview(invitationCode = invitationCode)

    suspend fun acceptInvitation(invitationCode: String): InvitationResultDto {
        val result = apiClient.acceptInvitation(invitationCode = invitationCode)
        runCatching { refreshGroups() }
        return result
    }

    private fun applyZeroedMembers(
        details: GroupDetails,
        zeroedMemberIds: Set<String>
    ): GroupDetails {
        if (zeroedMemberIds.isEmpty()) return details
        val updatedBalances = details.balances.map { item ->
            if (item.member.id in zeroedMemberIds) item.copy(balanceMinor = 0L) else item
        }
        val owedToYou = updatedBalances.filter { it.balanceMinor > 0L }.sumOf { it.balanceMinor }
        val youOwe = updatedBalances.filter { it.balanceMinor < 0L }.sumOf { -it.balanceMinor }
        return details.copy(
            balances = updatedBalances,
            owedToYouMinor = owedToYou,
            youOweMinor = youOwe
        )
    }

    private fun filterClosedExpenses(
        snapshot: GroupSnapshotDto,
        closedIds: Set<String>
    ): GroupSnapshotDto {
        if (closedIds.isEmpty()) return snapshot
        return snapshot.copy(
            expenses = snapshot.expenses.filterNot { it.id in closedIds }
        )
    }

    private fun buildEqualExpenseData(
        title: String,
        amountMinor: Long,
        paidByMemberId: String,
        splitBetweenMemberIds: List<String>
    ): ExpenseDataDto {
        val uniqueSplitIds = splitBetweenMemberIds
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .ifEmpty { listOf(paidByMemberId) }

        val baseShare = amountMinor / uniqueSplitIds.size
        val remainder = (amountMinor % uniqueSplitIds.size).toInt()

        val shares = uniqueSplitIds.mapIndexed { index, memberId ->
            ShareDto(
                memberId = memberId,
                amountMinor = baseShare + if (index < remainder) 1L else 0L
            )
        }

        return ExpenseDataDto(
            title = title,
            amountMinor = amountMinor,
            currency = "RUB",
            category = null,
            contributions = listOf(
                ContributionDto(memberId = paidByMemberId, amountMinor = amountMinor)
            ),
            splitMode = "equal",
            shares = shares
        )
    }

    private fun syncGroupItemFromSnapshot(snapshot: GroupSnapshotDto) {
        val closedIds = closedExpenseIdsByGroup.value[snapshot.group.id].orEmpty()
        val zeroedIds = zeroedMemberIdsByGroup.value[snapshot.group.id].orEmpty()
        val effectiveSnapshot = filterClosedExpenses(snapshot, closedIds)
        val details = applyZeroedMembers(
            details = SnapshotBalanceCalculator.buildDetails(
                snapshot = effectiveSnapshot,
                currentUserId = sessionStore.getSession()?.userId,
                inviteLink = inviteLinksByGroup.value[snapshot.group.id]
            ),
            zeroedMemberIds = zeroedIds
        )
        val netMinor = details.owedToYouMinor - details.youOweMinor
        val activeCount = snapshot.members.count { it.state == "active" }

        _groups.update { list ->
            val exists = list.any { it.id == snapshot.group.id }
            if (!exists) return@update list
            list.map { item ->
                if (item.id == snapshot.group.id) {
                    item.copy(
                        name = snapshot.group.name,
                        membersCount = activeCount,
                        myBalanceMinor = netMinor,
                        owedToYouMinor = details.owedToYouMinor,
                        youOweMinor = details.youOweMinor
                    )
                } else {
                    item
                }
            }
        }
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