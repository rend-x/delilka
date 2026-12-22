package com.example.delilka.ui.groups

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.delilka.component.AppBottomBar
import com.example.delilka.component.MainTab
import com.example.delilka.component.UriAvatarImage
import kotlin.math.abs

@Composable
fun GroupsScreen(
    groups: List<GroupItemUi>,
    onGroupClick: (String) -> Unit,
    onCreateGroupClick: () -> Unit,
    modifier: Modifier = Modifier,
    onProfileTabClick: () -> Unit = {},
    onHistoryTabClick: () -> Unit = {}
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = DelilkaPalette.Background,
        topBar = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = DelilkaPalette.Surface,
                shadowElevation = 1.dp
            ) {
                Text(
                    text = "Мои группы",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = DelilkaPalette.TextPrimary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                )
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onCreateGroupClick,
                shape = CircleShape,
                containerColor = DelilkaPalette.Primary,
                contentColor = DelilkaPalette.Surface,
                modifier = Modifier.size(60.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Создать группу",
                    modifier = Modifier.size(28.dp)
                )
            }
        },
        bottomBar = {
            AppBottomBar(
                selectedTab = MainTab.Groups,
                onTabSelected = { tab ->
                    when (tab) {
                        MainTab.Groups -> Unit
                        MainTab.History -> onHistoryTabClick()
                        MainTab.Profile -> onProfileTabClick()
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(items = groups, key = { it.id }) { item ->
                GroupCard(
                    item = item,
                    onClick = { onGroupClick(item.id) }
                )
            }
        }
    }
}

@Composable
private fun GroupCard(
    item: GroupItemUi,
    onClick: () -> Unit
) {
    val (owedToYou, youOwe) = resolveGroupDebts(item)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 6.dp,
                shape = RoundedCornerShape(16.dp),
                ambientColor = DelilkaPalette.Primary.copy(alpha = 0.08f),
                spotColor = DelilkaPalette.Primary.copy(alpha = 0.08f)
            )
            .clip(RoundedCornerShape(16.dp))
            .background(DelilkaPalette.Surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(item.iconBgColor),
            contentAlignment = Alignment.Center
        ) {
            if (item.avatarUri != null) {
                UriAvatarImage(
                    avatarUri = item.avatarUri,
                    contentDescription = item.name,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(text = item.emoji, fontSize = 24.sp)
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = DelilkaPalette.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = formatMembersCount(item.membersCount),
                fontSize = 13.sp,
                color = DelilkaPalette.TextSecondary
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(horizontalAlignment = Alignment.End) {
            when {
                owedToYou > 0L && youOwe > 0L -> {
                    Text(
                        text = formatRublesSpaced(owedToYou),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = DelilkaPalette.CreditText
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = formatRublesSpaced(youOwe),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = DelilkaPalette.DebtText
                    )
                }

                owedToYou > 0L -> {
                    Text(
                        text = formatRublesSpaced(owedToYou),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = DelilkaPalette.CreditText
                    )
                }

                youOwe > 0L -> {
                    Text(
                        text = formatRublesSpaced(youOwe),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = DelilkaPalette.DebtText
                    )
                }

                else -> {
                    Text(
                        text = "0 ₽",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = DelilkaPalette.TextSecondary
                    )
                }
            }
        }
    }
}

private fun resolveGroupDebts(item: GroupItemUi): Pair<Long, Long> {
    if (item.owedToYouMinor > 0L || item.youOweMinor > 0L) {
        return item.owedToYouMinor to item.youOweMinor
    }
    return when {
        item.myBalanceMinor > 0L -> item.myBalanceMinor to 0L
        item.myBalanceMinor < 0L -> 0L to abs(item.myBalanceMinor)
        else -> 0L to 0L
    }
}

private fun formatMembersCount(count: Int): String {
    val mod100 = count % 100
    val word = if (mod100 in 11..14) {
        "участников"
    } else {
        when (count % 10) {
            1 -> "участник"
            2, 3, 4 -> "участника"
            else -> "участников"
        }
    }
    return "$count $word"
}

private fun formatRublesSpaced(minor: Long): String {
    val safe = abs(minor)
    val rubles = safe / 100
    val kopeks = safe % 100
    val rublesStr = rubles.toString()
        .reversed()
        .chunked(3)
        .joinToString(" ")
        .reversed()
    return if (kopeks == 0L) "$rublesStr ₽" else "$rublesStr,${kopeks.toString().padStart(2, '0')} ₽"
}