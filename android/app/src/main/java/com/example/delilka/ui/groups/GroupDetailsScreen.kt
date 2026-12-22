package com.example.delilka.ui.groups

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.delilka.component.AppBottomBar
import com.example.delilka.component.MainTab
import com.example.delilka.component.UriAvatarImage
import com.example.delilka.domain.GroupDetails
import com.example.delilka.domain.GroupMemberUi
import com.example.delilka.domain.MemberBalanceUi
import kotlin.math.abs

@Composable
fun GroupDetailsScreen(
    details: GroupDetails,
    onBackClick: () -> Unit,
    onAddExpenseClick: () -> Unit,
    onAddMemberClick: (String) -> Unit,
    onRemoveMemberClick: (String) -> Unit,
    onRegenerateLinkClick: () -> Unit,
    onGroupsTabClick: () -> Unit,
    modifier: Modifier = Modifier,
    onMemberClick: (String) -> Unit = {},
    onProfileTabClick: () -> Unit = {},
    onHistoryTabClick: () -> Unit = {}
) {
    val context = LocalContext.current
    var showAddMemberDialog by remember { mutableStateOf(false) }
    var newMemberName by remember { mutableStateOf("") }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = DelilkaPalette.Background,
        topBar = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = DelilkaPalette.Surface,
                shadowElevation = 1.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(start = 4.dp, end = 16.dp, top = 10.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Назад",
                            tint = DelilkaPalette.TextPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    if (details.avatarUri != null) {
                        UriAvatarImage(
                            avatarUri = details.avatarUri,
                            contentDescription = details.name,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = details.name,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = DelilkaPalette.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = details.subtitle,
                            fontSize = 13.sp,
                            color = DelilkaPalette.TextSecondary
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddExpenseClick,
                shape = CircleShape,
                containerColor = DelilkaPalette.Primary,
                contentColor = DelilkaPalette.Surface,
                modifier = Modifier.size(60.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Добавить трату",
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
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                InviteLinkSection(
                    inviteLink = details.inviteLink,
                    onCopyClick = {
                        val clipboard =
                            context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(
                            ClipData.newPlainText("Ссылка на приглашение", details.inviteLink)
                        )
                        Toast.makeText(context, "Ссылка скопирована", Toast.LENGTH_SHORT).show()
                    },
                    onRegenerateClick = onRegenerateLinkClick
                )
            }

            item {
                SummaryBalanceCard(
                    youOweMinor = details.youOweMinor,
                    owedToYouMinor = details.owedToYouMinor
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Баланс",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = DelilkaPalette.TextPrimary
                    )
                    Text(
                        text = "+ Участник",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = DelilkaPalette.Primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(DelilkaPalette.PrimaryLight)
                            .clickable {
                                newMemberName = ""
                                showAddMemberDialog = true
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            if (details.balances.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(DelilkaPalette.Surface)
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Все расчёты закрыты — нажмите +, чтобы добавить трату",
                            fontSize = 14.sp,
                            color = DelilkaPalette.TextSecondary
                        )
                    }
                }
            } else {
                items(
                    items = details.balances,
                    key = { it.member.id }
                ) { item ->
                    MemberBalanceRow(
                        item = item,
                        onMemberClick = onMemberClick
                    )
                }
            }
        }

        if (showAddMemberDialog) {
            AlertDialog(
                onDismissRequest = { showAddMemberDialog = false },
                title = { Text("Добавить участника") },
                text = {
                    OutlinedTextField(
                        value = newMemberName,
                        onValueChange = { newMemberName = it },
                        singleLine = true,
                        placeholder = { Text("Имя (например, Саша)") }
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val trimmed = newMemberName.trim()
                            if (trimmed.isNotEmpty()) {
                                showAddMemberDialog = false
                                onAddMemberClick(trimmed)
                            }
                        }
                    ) {
                        Text("Добавить", color = DelilkaPalette.Primary)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAddMemberDialog = false }) {
                        Text("Отмена")
                    }
                }
            )
        }
    }
}

@Composable
private fun InviteLinkSection(
    inviteLink: String,
    onCopyClick: () -> Unit,
    onRegenerateClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Поделись ссылкой, чтобы пригласить участников в группу",
            fontSize = 13.sp,
            color = DelilkaPalette.TextSecondary
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(DelilkaPalette.Surface)
                .border(1.dp, DelilkaPalette.Border, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = inviteLink,
                fontSize = 14.sp,
                color = DelilkaPalette.Primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(DelilkaPalette.PrimaryLight)
                    .clickable(onClick = onCopyClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.ContentCopy,
                    contentDescription = "Скопировать ссылку",
                    tint = DelilkaPalette.Primary,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(DelilkaPalette.Background)
                    .clickable(onClick = onRegenerateClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = "Обновить ссылку",
                    tint = DelilkaPalette.TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun SummaryBalanceCard(
    youOweMinor: Long,
    owedToYouMinor: Long
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 8.dp,
                shape = RoundedCornerShape(20.dp),
                ambientColor = DelilkaPalette.Primary.copy(alpha = 0.14f),
                spotColor = DelilkaPalette.Primary.copy(alpha = 0.14f)
            )
            .clip(RoundedCornerShape(20.dp))
            .background(DelilkaPalette.Surface)
            .padding(vertical = 20.dp, horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Ты должен",
                fontSize = 13.sp,
                color = DelilkaPalette.TextSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = formatRublesWhole(youOweMinor),
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = DelilkaPalette.DebtText
            )
        }

        Box(
            modifier = Modifier
                .width(1.dp)
                .height(48.dp)
                .background(DelilkaPalette.Divider)
        )

        Spacer(modifier = Modifier.width(20.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Тебе должны",
                fontSize = 13.sp,
                color = DelilkaPalette.TextSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = formatRublesWhole(owedToYouMinor),
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = DelilkaPalette.CreditText
            )
        }
    }
}

@Composable
private fun MemberBalanceRow(
    item: MemberBalanceUi,
    onMemberClick: (String) -> Unit
) {
    val (subtitle, amountColor) = when {
        item.balanceMinor > 0L -> "Тебе должны" to DelilkaPalette.CreditText
        item.balanceMinor < 0L -> "Ты должен" to DelilkaPalette.DebtText
        else -> "В расчёте" to DelilkaPalette.TextSecondary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 6.dp,
                shape = RoundedCornerShape(18.dp),
                ambientColor = DelilkaPalette.Primary.copy(alpha = 0.10f),
                spotColor = DelilkaPalette.Primary.copy(alpha = 0.10f)
            )
            .clip(RoundedCornerShape(18.dp))
            .background(DelilkaPalette.Surface)
            .clickable { onMemberClick(item.member.id) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MemberBadgeAvatar(
            initials = item.member.initials,
            badgeColor = item.member.badgeColor
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.member.name,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = DelilkaPalette.TextPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 13.sp,
                color = DelilkaPalette.TextSecondary
            )
        }

        Text(
            text = formatRublesWhole(abs(item.balanceMinor)),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = amountColor
        )
    }
}

private fun formatRublesWhole(minor: Long): String {
    val safeMinor = abs(minor)
    val rubles = safeMinor / 100
    val kopeks = safeMinor % 100
    return if (kopeks == 0L) "$rubles ₽" else "$rubles,${kopeks.toString().padStart(2, '0')} ₽"
}

@Preview(showBackground = true)
@Composable
fun GroupDetailsScreenPreview() {
    val memberMe = GroupMemberUi(
        id = "m-1",
        name = "Вы",
        initials = "В",
        badgeColor = DelilkaPalette.AvatarMintBg,
        isCurrentUser = true
    )
    val memberAlex = GroupMemberUi(
        id = "m-2",
        name = "Саша",
        initials = "С",
        badgeColor = DelilkaPalette.AvatarLavenderBg
    )
    val memberMasha = GroupMemberUi(
        id = "m-3",
        name = "Маша",
        initials = "М",
        badgeColor = DelilkaPalette.AvatarPeachBg
    )

    val sampleDetails = GroupDetails(
        id = "g-1",
        name = "Поездка в горы",
        subtitle = "3 участника",
        inviteLink = "https://app.example.com/join/demo-invite",
        avatarUri = null,
        members = listOf(memberMe, memberAlex, memberMasha),
        youOweMinor = 7500L,
        owedToYouMinor = 15000L,
        balances = listOf(
            MemberBalanceUi(member = memberAlex, balanceMinor = 15000L),
            MemberBalanceUi(member = memberMasha, balanceMinor = -7500L)
        )
    )

    GroupDetailsScreen(
        details = sampleDetails,
        onBackClick = {},
        onAddExpenseClick = {},
        onAddMemberClick = {},
        onRemoveMemberClick = {},
        onRegenerateLinkClick = {},
        onGroupsTabClick = {}
    )
}