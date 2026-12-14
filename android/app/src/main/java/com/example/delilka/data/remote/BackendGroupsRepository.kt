package com.example.delilka.data.remote

import androidx.compose.ui.graphics.Color
import com.example.delilka.data.GroupsRepository
import com.example.delilka.domain.GroupDetails
import com.example.delilka.ui.groups.GroupItemUi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.util.concurrent.ConcurrentHashMap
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
    private val inviteLinksByGroup = ConcurrentHashMap<String, String>()

    suspend fun refreshGroups() {
        val groupDtos = apiClient.getGroups(archived = false)
        val currentUserId = sessionStore.getSession()?.userId

        val items = groupDtos.map { dto ->
            val cachedSnapshot = snapshotsByGroup.value[dto.id]
            val netMinor = if (cachedSnapshot != null) {
                val details = SnapshotBalanceCalculator.buildDetails(
                    snapshot = cachedSnapshot,
                    currentUserId = currentUserId,
                    inviteLink = inviteLinksByGroup[dto.id]
                )
                details.owedToYouMinor - details.youOweMinor
            } else {
                0L
            }
            GroupItemUi(
                id = dto.id,
                name = dto.name,
                emoji = resolveEmoji(dto.name),
                iconBgColor = palette[abs(dto.id.hashCode()) % palette.size],
                membersCount = cachedSnapshot?.members?.count { it.state == "active" } ?: 1,
                myBalanceMinor = netMinor,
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
        return snapshotsByGroup.map { map ->
            val snapshot = map[groupId] ?: return@map null
            SnapshotBalanceCalculator.buildDetails(
                snapshot = snapshot,
                currentUserId = sessionStore.getSession()?.userId,
                inviteLink = inviteLinksByGroup[groupId]
            )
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

        try {
            apiClient.createExpense(
                groupId = groupId,
                ifMatchEtag = snapshot.etag,
                expense = expenseData
            )
        } catch (e: ApiHttpException) {
            if (e.statusCode == 412) {
                snapshot = refreshSnapshot(groupId)
                apiClient.createExpense(
                    groupId = groupId,
                    ifMatchEtag = snapshot.etag,
                    expense = expenseData
                )
            } else {
                throw e
            }
        }

        refreshSnapshot(groupId)
        refreshGroups()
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

    override suspend fun regenerateInviteLink(groupId: String): String {
        val invitation = apiClient.createInvitation(groupId)
        inviteLinksByGroup[groupId] = invitation.url
        snapshotsByGroup.update { it.toMap() }
        return invitation.url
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
            category = "other", // <-- проверь по /docs допустимое значение и убедись, что DTO сериализует это поле
            contributions = listOf(
                ContributionDto(memberId = paidByMemberId, amountMinor = amountMinor)
            ),
            splitMode = "equal",
            shares = shares
        )
    }

    suspend fun removeMember(groupId: String, memberId: String) {
        var snapshot = snapshotsByGroup.value[groupId] ?: refreshSnapshot(groupId)
        try {
            apiClient.removeMember(
                groupId = groupId,
                memberId = memberId,
                ifMatchEtag = snapshot.etag
            )
        } catch (e: ApiHttpException) {
            if (e.statusCode == 412) {
                snapshot = refreshSnapshot(groupId)
                apiClient.removeMember(
                    groupId = groupId,
                    memberId = memberId,
                    ifMatchEtag = snapshot.etag
                )
            } else {
                throw e
            }
        }

        refreshSnapshot(groupId)
        refreshGroups()
    }

    private fun syncGroupItemFromSnapshot(snapshot: GroupSnapshotDto) {
        val details = SnapshotBalanceCalculator.buildDetails(
            snapshot = snapshot,
            currentUserId = sessionStore.getSession()?.userId,
            inviteLink = inviteLinksByGroup[snapshot.group.id]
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
                        myBalanceMinor = netMinor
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