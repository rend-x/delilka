package com.example.delilka.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.delilka.data.GroupsRepository
import com.example.delilka.data.remote.ApiHttpException
import com.example.delilka.data.remote.BackendGroupsRepository
import com.example.delilka.data.remote.DelilkaApiClient
import com.example.delilka.data.remote.SessionStore
import com.example.delilka.ui.LoginScreen
import com.example.delilka.ui.RegistrationScreen
import com.example.delilka.ui.groups.AddExpenseScreen
import com.example.delilka.ui.groups.CreateGroupScreen
import com.example.delilka.ui.groups.CreateGroupViewModel
import com.example.delilka.ui.groups.GroupDetailsScreen
import com.example.delilka.ui.groups.GroupsScreen
import com.github.terrakok.cicerone.NavigatorHolder
import com.github.terrakok.cicerone.Router
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

@Composable
fun AppNavigationHost(
    isAuthenticated: Boolean,
    onExitApp: () -> Unit,
    router: Router = koinInject(),
    navigatorHolder: NavigatorHolder = koinInject(),
    groupsRepository: GroupsRepository = koinInject(),
    apiClient: DelilkaApiClient = koinInject(),
    sessionStore: SessionStore = koinInject(),
    backendGroupsRepository: BackendGroupsRepository = koinInject()
) {
    val startScreen = if (isAuthenticated) AppScreen.Groups else AppScreen.Registration
    val navigator = remember(startScreen) {
        ComposeNavigator(
            initialScreen = startScreen,
            onExitApp = onExitApp
        )
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, navigatorHolder, navigator) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> navigatorHolder.setNavigator(navigator)
                Lifecycle.Event.ON_PAUSE -> navigatorHolder.removeNavigator()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            navigatorHolder.removeNavigator()
        }
    }

    BackHandler {
        router.exit()
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var authError by remember { mutableStateOf<String?>(null) }
    var isAuthLoading by remember { mutableStateOf(false) }

    LaunchedEffect(sessionStore) {
        sessionStore.sessionExpiredEvents.collect {
            authError = "Сессия истекла. Войдите снова"
            router.newRootScreen(AppScreen.Login)
        }
    }

    Scaffold(
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState)
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when (val screen = navigator.currentScreen) {
                is AppScreen.Registration -> RegistrationScreen(
                    authError = authError,
                    isLoading = isAuthLoading,
                    onRegisterClick = { name, phone, password ->
                        scope.launch {
                            isAuthLoading = true
                            authError = null
                            try {
                                val session = apiClient.register(
                                    name = name,
                                    phone = phone,
                                    password = password
                                )
                                sessionStore.saveSession(session)
                                backendGroupsRepository.refreshGroups()
                                router.newRootScreen(AppScreen.Groups)
                            } catch (e: ApiHttpException) {
                                authError = when (e.statusCode) {
                                    409 -> "Пользователь с таким телефоном уже существует"
                                    422, 400 -> "Проверьте имя, телефон и пароль (минимум 8 символов)"
                                    else -> "Ошибка регистрации (${e.statusCode})"
                                }
                            } catch (e: Exception) {
                                authError = e.message ?: "Нет связи с сервером"
                            } finally {
                                isAuthLoading = false
                            }
                        }
                    },
                    onLoginNavigateClick = {
                        authError = null
                        router.navigateTo(AppScreen.Login)
                    }
                )

                is AppScreen.Login -> LoginScreen(
                    authError = authError,
                    isLoading = isAuthLoading,
                    onLoginClick = { phone, password ->
                        scope.launch {
                            isAuthLoading = true
                            authError = null
                            try {
                                val session = apiClient.login(phone = phone, password = password)
                                sessionStore.saveSession(session)
                                backendGroupsRepository.refreshGroups()
                                router.newRootScreen(AppScreen.Groups)
                            } catch (e: ApiHttpException) {
                                authError = when (e.statusCode) {
                                    401 -> "Неверный телефон или пароль"
                                    422, 400 -> "Введите телефон и пароль"
                                    else -> "Ошибка входа (${e.statusCode})"
                                }
                            } catch (e: Exception) {
                                authError = e.message ?: "Нет связи с сервером"
                            } finally {
                                isAuthLoading = false
                            }
                        }
                    },
                    onRegisterNavigateClick = {
                        authError = null
                        router.exit()
                    }
                )

                is AppScreen.Groups -> {
                    LaunchedEffect(Unit) {
                        runCatching { backendGroupsRepository.refreshGroups() }
                    }
                    val groups by groupsRepository.groups.collectAsState()
                    GroupsScreen(
                        groups = groups,
                        onGroupClick = { groupId ->
                            router.navigateTo(AppScreen.GroupSnapshot(groupId))
                        },
                        onCreateGroupClick = {
                            router.navigateTo(AppScreen.CreateGroup)
                        }
                    )
                }

                is AppScreen.CreateGroup -> {
                    val viewModel: CreateGroupViewModel = koinViewModel()
                    val state by viewModel.uiState.collectAsState()
                    CreateGroupScreen(
                        state = state,
                        onBackClick = viewModel::onBackClick,
                        onNameChange = viewModel::onNameChange,
                        onAvatarSelected = viewModel::onAvatarSelected,
                        onCreateClick = {
                            viewModel.onCreateGroupClick()
                            scope.launch {
                                snackbarHostState.showSnackbar("Успешно")
                            }
                        }
                    )
                }

                is AppScreen.GroupSnapshot -> {
                    LaunchedEffect(screen.groupId) {
                        runCatching { backendGroupsRepository.refreshSnapshot(screen.groupId) }
                    }
                    val details by groupsRepository.observeGroupDetails(screen.groupId)
                        .collectAsState(initial = null)
                    val currentDetails = details
                    if (currentDetails != null) {
                        GroupDetailsScreen(
                            details = currentDetails,
                            onBackClick = { router.exit() },
                            onAddExpenseClick = {
                                router.navigateTo(AppScreen.AddExpense(screen.groupId))
                            },
                            onAddMemberClick = { memberName ->
                                scope.launch {
                                    try {
                                        backendGroupsRepository.addMember(screen.groupId, memberName)
                                        snackbarHostState.showSnackbar("Участник добавлен")
                                    } catch (e: ApiHttpException) {
                                        val msg = if (e.statusCode == 403) {
                                            "Добавлять участников без аккаунта может только владелец группы"
                                        } else {
                                            e.body.ifBlank { "Ошибка (${e.statusCode})" }
                                        }
                                        snackbarHostState.showSnackbar(msg)
                                    } catch (e: Exception) {
                                        snackbarHostState.showSnackbar(e.message ?: "Не удалось добавить участника")
                                    }
                                }
                            },
                            onRegenerateLinkClick = {
                                scope.launch {
                                    groupsRepository.regenerateInviteLink(screen.groupId)
                                    snackbarHostState.showSnackbar("Ссылка обновлена")
                                }
                            },
                            onGroupsTabClick = {
                                router.newRootScreen(AppScreen.Groups)
                            },
                            onRemoveMemberClick = { memberId ->
                                scope.launch {
                                    try {
                                        backendGroupsRepository.removeMember(screen.groupId, memberId)
                                        snackbarHostState.showSnackbar("Участник удалён")
                                    } catch (e: ApiHttpException) {
                                        val msg = when (e.statusCode) {
                                            403 -> "Удалять участников может только владелец группы"
                                            409, 422 -> e.body.ifBlank { "Нельзя удалить участника с тратами или балансом" }
                                            else -> e.body.ifBlank { "Ошибка (${e.statusCode})" }
                                        }
                                        snackbarHostState.showSnackbar(msg)
                                    } catch (e: Exception) {
                                        snackbarHostState.showSnackbar(e.message ?: "Не удалось удалить участника")
                                    }
                                }
                            }
                        )
                    }
                }

                is AppScreen.AddExpense -> {
                    val details by groupsRepository.observeGroupDetails(screen.groupId)
                        .collectAsState(initial = null)
                    val currentDetails = details
                    if (currentDetails != null) {
                        AddExpenseScreen(
                            members = currentDetails.members,
                            onCloseClick = { router.exit() },
                            onSubmitExpense = { title, amountMinor, paidById, splitIds ->
                                scope.launch {
                                    try {
                                        val effectiveSplitIds = splitIds.distinct().ifEmpty { listOf(paidById) }
                                        groupsRepository.addExpense(
                                            groupId = screen.groupId,
                                            title = title,
                                            amountMinor = amountMinor,
                                            paidByMemberId = paidById,
                                            splitBetweenMemberIds = effectiveSplitIds
                                        )
                                        router.exit()
                                        snackbarHostState.showSnackbar("Трата добавлена")
                                    } catch (e: Exception) {
                                        snackbarHostState.showSnackbar(
                                            e.message ?: "Не удалось добавить трату"
                                        )
                                    }
                                }
                            },
                            onGroupsTabClick = {
                                router.newRootScreen(AppScreen.Groups)
                            }
                        )
                    }
                }
            }
        }
    }
}