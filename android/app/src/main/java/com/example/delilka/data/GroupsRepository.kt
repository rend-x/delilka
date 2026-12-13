package com.example.delilka.data

import androidx.compose.ui.graphics.Color
import com.example.delilka.ui.groups.GroupItemUi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID
import kotlin.math.abs

interface GroupsRepository {
    val groups: StateFlow<List<GroupItemUi>>
    suspend fun createGroup(name: String, avatarUri: String?): GroupItemUi
}

class InMemoryGroupsRepository : GroupsRepository {

    private val palette = listOf(
        Color(0xFFE0DEFF),
        Color(0xFFFCE2C4),
        Color(0xFFCFF5E7),
        Color(0xFFE8E4FF),
        Color(0xFFFFE0EC)
    )

    private val _groups = MutableStateFlow(
        listOf(
            GroupItemUi(
                id = "1",
                name = "Отпуск в Сочи",
                emoji = "🏖️",
                iconBgColor = Color(0xFFE0DEFF),
                membersCount = 4,
                myBalanceMinor = 62000L
            ),
            GroupItemUi(
                id = "2",
                name = "Квартира на Ленина",
                emoji = "🏠",
                iconBgColor = Color(0xFFFCE2C4),
                membersCount = 3,
                myBalanceMinor = -114000L
            ),
            GroupItemUi(
                id = "3",
                name = "Др у Кати",
                emoji = "🎉",
                iconBgColor = Color(0xFFCFF5E7),
                membersCount = 6,
                myBalanceMinor = 0L
            )
        )
    )
    override val groups: StateFlow<List<GroupItemUi>> = _groups.asStateFlow()

    override suspend fun createGroup(name: String, avatarUri: String?): GroupItemUi {
        val trimmedName = name.trim()
        val id = UUID.randomUUID().toString()
        val color = palette[abs(id.hashCode()) % palette.size]

        val newGroup = GroupItemUi(
            id = id,
            name = trimmedName,
            emoji = resolveEmoji(trimmedName),
            iconBgColor = color,
            membersCount = 1,
            myBalanceMinor = 0L
        )

        _groups.update { current -> listOf(newGroup) + current }
        return newGroup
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