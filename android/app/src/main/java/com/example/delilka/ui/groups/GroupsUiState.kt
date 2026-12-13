package com.example.delilka.ui.groups

data class GroupsUiState(
    val isLoading: Boolean = false,
    val groups: List<GroupItemUi> = emptyList(),
    val errorMessage: String? = null
)