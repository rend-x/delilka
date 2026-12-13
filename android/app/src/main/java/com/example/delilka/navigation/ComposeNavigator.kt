package com.example.delilka.navigation

import androidx.compose.runtime.mutableStateListOf
import com.github.terrakok.cicerone.Back
import com.github.terrakok.cicerone.BackTo
import com.github.terrakok.cicerone.Command
import com.github.terrakok.cicerone.Forward
import com.github.terrakok.cicerone.Navigator
import com.github.terrakok.cicerone.Replace

class ComposeNavigator(
    initialScreen: AppScreen,
    private val onExitApp: () -> Unit
) : Navigator {

    val backStack = mutableStateListOf(initialScreen)

    val currentScreen: AppScreen
        get() = backStack.last()

    override fun applyCommands(commands: Array<out Command>) {
        for (command in commands) {
            applyCommand(command)
        }
    }

    private fun applyCommand(command: Command) {
        when (command) {
            is Forward -> {
                val screen = command.screen as? AppScreen ?: return
                backStack.add(screen)
            }

            is Replace -> {
                val screen = command.screen as? AppScreen ?: return
                if (backStack.isNotEmpty()) {
                    backStack[backStack.lastIndex] = screen
                } else {
                    backStack.add(screen)
                }
            }

            is Back -> {
                if (backStack.size > 1) {
                    backStack.removeAt(backStack.lastIndex)
                } else {
                    onExitApp()
                }
            }

            is BackTo -> {
                val target = command.screen as? AppScreen
                if (target == null) {
                    while (backStack.size > 1) {
                        backStack.removeAt(backStack.lastIndex)
                    }
                } else {
                    val index = backStack.indexOfLast { it == target }
                    if (index != -1) {
                        while (backStack.lastIndex > index) {
                            backStack.removeAt(backStack.lastIndex)
                        }
                    }
                }
            }
        }
    }
}