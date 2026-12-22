package com.example.delilka.navigation

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.delilka.data.GroupsRepository
import com.example.delilka.data.remote.ApiHttpException
import com.example.delilka.data.remote.BackendGroupsRepository
import com.example.delilka.data.remote.DelilkaApiClient
import com.example.delilka.data.remote.SessionStore
import com.example.delilka.ui.LoginScreen
import com.example.delilka.ui.ProfileScreen
import com.example.delilka.ui.RegistrationScreen
import com.example.delilka.ui.groups.AddExpenseScreen
import com.example.delilka.ui.groups.CreateGroupScreen
import com.example.delilka.ui.groups.CreateGroupViewModel
import com.example.delilka.ui.groups.GroupDetailsScreen
import com.example.delilka.ui.groups.GroupMemberProfileScreen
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
    val context = LocalContext.current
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

    fun copyToClipboard(label: String, text: String, successMessage: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        scope.launch { snackbarHostState.showSnackbar(successMessage) }
    }

    var authError by remember { mutableStateOf<String?>(null) }
    var isAuthLoading by remember { mutableStateOf(false) }

    fun performLogout() {
        scope.launch {
            apiClient.logout()
            sessionStore.clearSession(emitExpiredEvent = false)
            authError = null
            router.newRootScreen(AppScreen.Login)
        }
    }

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
                        },
                        onProfileTabClick = {
                            router.navigateTo(AppScreen.Profile)
                        },
                        onHistoryTabClick = {
                            scope.launch { snackbarHostState.showSnackbar("История появится позже") }
                        }
                    )
                }

                is AppScreen.Profile -> {
                    val session = sessionStore.getSession()
                    val userId = session?.userId.orEmpty()
                    val displayName = session?.userName?.takeIf { it.isNotBlank() }
                        ?: userId.ifBlank { "Пользователь" }
                    ProfileScreen(
                        name = displayName,
                        phoneOrHandle = if (userId.isNotBlank()) "@${userId.take(8)}" else "",
                        onLogoutClick = ::performLogout,
                        onGroupsTabClick = {
                            router.newRootScreen(AppScreen.Groups)
                        },
                        onHistoryTabClick = {
                            scope.launch {
                                snackbarHostState.showSnackbar("История появится позже")
                            }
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
                            onMemberClick = { memberId ->
                                router.navigateTo(AppScreen.MemberProfile(screen.groupId, memberId))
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
                                    try {
                                        backendGroupsRepository.regenerateInviteLink(screen.groupId)
                                        snackbarHostState.showSnackbar("Ссылка обновлена")
                                    } catch (e: ApiHttpException) {
                                        val msg = when (e.statusCode) {
                                            403 -> "Создавать ссылки может только владелец группы"
                                            else -> e.body.ifBlank { "Ошибка (${e.statusCode})" }
                                        }
                                        snackbarHostState.showSnackbar(msg)
                                    } catch (e: Exception) {
                                        snackbarHostState.showSnackbar(e.message ?: "Не удалось обновить ссылку")
                                    }
                                }
                            },
                            onGroupsTabClick = {
                                router.newRootScreen(AppScreen.Groups)
                            },
                            onHistoryTabClick = {
                                scope.launch { snackbarHostState.showSnackbar("История появится позже") }
                            },
                            onProfileTabClick = {
                                router.navigateTo(AppScreen.Profile)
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

                is AppScreen.MemberProfile -> {
                    val details by groupsRepository.observeGroupDetails(screen.groupId)
                        .collectAsState(initial = null)
                    val currentDetails = details
                    val member = currentDetails?.members?.firstOrNull { it.id == screen.memberId }
                    if (currentDetails != null && member != null) {
                        val balanceItem = currentDetails.balances.firstOrNull { it.member.id == screen.memberId }
                        val balanceMinor = balanceItem?.balanceMinor ?: 0L
                        val currentUserId = sessionStore.getSession()?.userId
                        val meMember = currentDetails.members.firstOrNull { it.isCurrentUser }
                        val isOwner = meMember != null && meMember.id == currentDetails.members.firstOrNull()?.id

                        GroupMemberProfileScreen(
                            member = member,
                            username = "@${member.id.take(8)}",
                            balanceMinor = balanceMinor,
                            paymentDetails = null,
                            isCurrentUserOwner = isOwner && currentUserId != null,
                            isMemberAddedByAdmin = false,
                            onBackClick = { router.exit() },
                            onRemoveMemberClick = { memberId ->
                                scope.launch {
                                    try {
                                        backendGroupsRepository.removeMember(screen.groupId, memberId)
                                        router.exit()
                                        snackbarHostState.showSnackbar("Участник удалён")
                                    } catch (e: ApiHttpException) {
                                        snackbarHostState.showSnackbar(e.body.ifBlank { "Ошибка (${e.statusCode})" })
                                    } catch (e: Exception) {
                                        snackbarHostState.showSnackbar(e.message ?: "Не удалось удалить участника")
                                    }
                                }
                            },
                            onSbpTransferClick = {
                                copyToClipboard(
                                    label = "payment_details",
                                    text = "Реквизиты не заданы (${member.name})",
                                    successMessage = "Реквизиты скопированы"
                                )
                            },
                            onMarkPaidClick = {
                                scope.launch {
                                    if (balanceMinor == 0L) {
                                        snackbarHostState.showSnackbar("Долгов нет")
                                        return@launch
                                    }
                                    try {
                                        backendGroupsRepository.markMemberPaidZero(
                                            groupId = screen.groupId,
                                            memberId = member.id,
                                            tryBackendDeleteExpenses = true
                                        )
                                        val msg = if (balanceMinor > 0L) {
                                            "Оплата от ${member.name} подтверждена"
                                        } else {
                                            "Оплата для ${member.name} отмечена"
                                        }
                                        snackbarHostState.showSnackbar(msg)
                                    } catch (e: Exception) {
                                        snackbarHostState.showSnackbar(e.message ?: "Не удалось обновить статус оплаты")
                                    }
                                }
                            },
                            onConfirmOrCloseDebtByAdminClick = {
                                scope.launch {
                                    if (balanceMinor == 0L) {
                                        snackbarHostState.showSnackbar("Нет долга для закрытия")
                                        return@launch
                                    }
                                    try {
                                        backendGroupsRepository.markMemberPaidZero(
                                            groupId = screen.groupId,
                                            memberId = member.id,
                                            tryBackendDeleteExpenses = true
                                        )
                                        snackbarHostState.showSnackbar("Долг ${member.name} закрыт")
                                    } catch (e: Exception) {
                                        snackbarHostState.showSnackbar(e.message ?: "Не удалось закрыть долг")
                                    }
                                }
                            },
                            onRemindClick = {
                                val groupName = backendGroupsRepository.groupNameOrDefault(screen.groupId)
                                val rub = balanceMinor / 100.0
                                copyToClipboard(
                                    label = "balance_summary",
                                    text = "Группа «$groupName»: ${member.name}, баланс ${"%.2f".format(rub)} ₽",
                                    successMessage = "Расчёт скопирован в буфер"
                                )
                            },
                            onEditDetailsClick = {
                                router.navigateTo(AppScreen.Profile)
                            },
                            onGroupsTabClick = {
                                router.newRootScreen(AppScreen.Groups)
                            },
                            onHistoryTabClick = {
                                scope.launch { snackbarHostState.showSnackbar("История появится позже") }
                            },
                            onProfileTabClick = {
                                router.navigateTo(AppScreen.Profile)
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
                                        backendGroupsRepository.addExpense(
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