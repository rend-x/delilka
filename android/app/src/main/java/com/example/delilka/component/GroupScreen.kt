package com.example.delilka.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.delilka.ui.component.AppTopBar
import com.example.delilka.ui.component.EmptyStateView
import com.example.delilka.ui.groups.GroupsUiState

@Composable
fun GroupsScreen(
    state: GroupsUiState,
    selectedTab: MainTab = MainTab.Groups,
    onTabSelected: (MainTab) -> Unit = {},
    onGroupClick: (String) -> Unit = {},
    onCreateGroupClick: () -> Unit = {}
) {
    Scaffold(
        containerColor = Color(0xFFF5F6FA),
        topBar = { AppTopBar(title = "Мои группы") },
        bottomBar = {
            AppBottomBar(
                selectedTab = selectedTab,
                onTabSelected = onTabSelected
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onCreateGroupClick,
                modifier = Modifier.size(58.dp),
                shape = CircleShape,
                containerColor = Color(0xFF5B5FEF),
                contentColor = Color.White,
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp)
            ) {
                Text(text = "+", fontSize = 28.sp)
            }
        }
    ) { innerPadding ->
        when {
            state.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = Color(0xFF5B5FEF))
                }
            }

            state.groups.isEmpty() -> {
                EmptyStateView(
                    title = "Пока нет групп",
                    subtitle = "Нажмите «+», чтобы создать поездку или общие расходы",
                    modifier = Modifier.padding(innerPadding)
                )
            }

            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(items = state.groups, key = { it.id }) { group ->
                        GroupCard(
                            group = group,
                            onClick = { onGroupClick(group.id) }
                        )
                    }
                }
            }
        }
    }
}