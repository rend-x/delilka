package com.example.delilka.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.delilka.component.GroupsScreen
import com.example.delilka.data.GroupsRepository
import com.example.delilka.ui.groups.CreateGroupScreen
import com.example.delilka.ui.groups.CreateGroupViewModel
import com.example.delilka.ui.groups.GroupsUiState
import com.example.delilka.ui.LoginScreen
import com.example.delilka.ui.RegistrationScreen
import com.github.terrakok.cicerone.NavigatorHolder
import com.github.terrakok.cicerone.Router
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

@Composable
fun AppNavigationHost(
    isAuthenticated: Boolean,
    onExitApp: () -> Unit,
    router: Router = koinInject(),
    navigatorHolder: NavigatorHolder = koinInject(),
    groupsRepository: GroupsRepository = koinInject()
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

    when (navigator.currentScreen) {
        is AppScreen.Registration -> RegistrationScreen(
            onRegisterClick = { _, _, _ ->
                router.newRootScreen(AppScreen.Groups)
            },
            onLoginNavigateClick = {
                router.navigateTo(AppScreen.Login)
            }
        )

        is AppScreen.Login -> LoginScreen(
            onLoginClick = { _, _ ->
                router.newRootScreen(AppScreen.Groups)
            },
            onRegisterNavigateClick = {
                router.exit()
            }
        )

        is AppScreen.Groups -> {
            val groups by groupsRepository.groups.collectAsState()
            GroupsScreen(
                state = GroupsUiState(groups = groups),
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
                onCreateClick = viewModel::onCreateGroupClick
            )
        }

        is AppScreen.GroupSnapshot -> {
            // Экран снимка группы с screen.groupId
        }

        is AppScreen.AddExpense -> {
            // Экран добавления траты с screen.groupId
        }
    }
}