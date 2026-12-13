package com.example.delilka.ui.groups

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.delilka.component.AppBottomBar
import com.example.delilka.component.GroupCard
import com.example.delilka.component.MainTab

@Composable
fun GroupsScreen(
    groups: List<GroupItemUi>,
    selectedTab: MainTab = MainTab.GROUPS,
    onTabSelected: (MainTab) -> Unit = {},
    onGroupClick: (String) -> Unit = {},
    onCreateGroupClick: () -> Unit = {}
) {
    Scaffold(
        containerColor = Color(0xFFF5F6FA),
        topBar = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = Color.White
            ) {
                Box(
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 18.dp)
                ) {
                    Text(
                        text = "Мои группы",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1A1C1E)
                    )
                }
            }
        },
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
                Text(
                    text = "+",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Normal
                )
            }
        }
    ) { innerPadding ->
        if (groups.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "У вас пока нет групп.\nНажмите «+», чтобы создать первую поездку или встречу.",
                    fontSize = 15.sp,
                    color = Color(0xFF8A9099)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFFF5F6FA))
                    .padding(innerPadding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(
                    items = groups,
                    key = { it.id }
                ) { group ->
                    GroupCard(
                        group = group,
                        onClick = { onGroupClick(group.id) }
                    )
                }
            }
        }
    }
}

@Preview(
    showBackground = true,
    showSystemUi = true,
    device = "spec:width=375dp,height=812dp,dpi=440"
)
@Composable
private fun GroupsScreenPreview() {
    GroupsScreen(
        groups = listOf(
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
}