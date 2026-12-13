package com.example.delilka.ui.groups

data class CreateGroupUiState(
    val name: String = "",
    val maxNameLength: Int = 50,
    val avatarUri: String? = null,
    val inviteLink: String = "https://app.example.com/invite/abc123",
    val isCreating: Boolean = false,
    val errorMessage: String? = null
) {
    val canSubmit: Boolean
        get() = name.trim().isNotEmpty() && name.length <= maxNameLength && !isCreating
}