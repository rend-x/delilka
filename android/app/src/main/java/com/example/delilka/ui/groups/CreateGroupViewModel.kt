package com.example.delilka.ui.groups

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.delilka.data.GroupsRepository
import com.github.terrakok.cicerone.Router
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class CreateGroupViewModel(
    private val groupsRepository: GroupsRepository,
    private val router: Router
) : ViewModel() {

    private val _uiState = MutableStateFlow(CreateGroupUiState())
    val uiState: StateFlow<CreateGroupUiState> = _uiState.asStateFlow()

    fun onNameChange(newName: String) {
        if (newName.length <= _uiState.value.maxNameLength) {
            _uiState.update { it.copy(name = newName, errorMessage = null) }
        }
    }

    fun onAvatarSelected(uri: String?) {
        _uiState.update { it.copy(avatarUri = uri, errorMessage = null) }
    }

    fun onBackClick() {
        router.exit()
    }

    fun onCreateGroupClick(onCreated: () -> Unit = {}) {
        val current = _uiState.value
        if (!current.canSubmit || current.isCreating) return

        viewModelScope.launch {
            _uiState.update { it.copy(isCreating = true, errorMessage = null) }
            try {
                groupsRepository.createGroup(
                    name = current.name,
                    avatarUri = current.avatarUri
                )
                _uiState.update {
                    it.copy(
                        name = "",
                        avatarUri = null,
                        errorMessage = null,
                        isCreating = false
                    )
                }
                onCreated()
                router.exit()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isCreating = false,
                        errorMessage = e.message ?: "Не удалось создать группу"
                    )
                }
            }
        }
    }
}