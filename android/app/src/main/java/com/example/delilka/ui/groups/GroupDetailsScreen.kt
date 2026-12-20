package com.example.delilka.ui.groups

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Link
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
import androidx.compose.ui.graphics.Color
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

private val ScreenBg = Color(0xFFF6F7FC)
private val PrimaryPurple = Color(0xFF5655F6)
private val SoftPurpleBg = Color(0xFFE7E6FF)
private val TextPrimary = Color(0xFF1A1C1E)
private val TextSecondary = Color(0xFF8C92A4)
private val RedDebt = Color(0xFFEF4444)
private val GreenCredit = Color(0xFF00B37E)

@Composable
fun GroupDetailsScreen(
    details: GroupDetails,
    onBackClick: () -> Unit,
    onAddExpenseClick: () -> Unit,
    onAddMemberClick: (String) -> Unit,
    onRemoveMemberClick: (String) -> Unit,
    onRegenerateLinkClick: () -> Unit,
    onGroupsTabClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showAddMemberDialog by remember { mutableStateOf(false) }
    var newMemberName by remember { mutableStateOf("") }
    var memberToDelete by remember { mutableStateOf<MemberBalanceUi?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = ScreenBg,
        topBar = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = Color.White,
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
                            tint = TextPrimary,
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
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = details.subtitle,
                            fontSize = 13.sp,
                            color = TextSecondary
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddExpenseClick,
                shape = CircleShape,
                containerColor = PrimaryPurple,
                contentColor = Color.White,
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
                    if (tab == MainTab.Groups) onGroupsTabClick()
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
                SummaryBalanceCard(
                    youOweMinor = details.youOweMinor,
                    owedToYouMinor = details.owedToYouMinor
                )
            }

            item {
                InviteLinkBar(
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
                        color = TextPrimary
                    )
                    Text(
                        text = "+ Участник",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PrimaryPurple,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(SoftPurpleBg)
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
                            .background(Color.White)
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Все расчёты закрыты — нажмите +, чтобы добавить трату",
                            fontSize = 14.sp,
                            color = TextSecondary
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
                        onDeleteClick = { memberToDelete = item }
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
                        Text("Добавить")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAddMemberDialog = false }) {
                        Text("Отмена")
                    }
                }
            )
        }

        val targetMember = memberToDelete
        if (targetMember != null) {
            AlertDialog(
                onDismissRequest = { memberToDelete = null },
                title = { Text("Удалить участника?") },
                text = {
                    Text(
                        text = if (targetMember.balanceMinor != 0L) {
                            "Удалить «${targetMember.member.name}» из группы? Если по участнику есть незакрытые траты или долги, сервер может отклонить удаление."
                        } else {
                            "Удалить «${targetMember.member.name}» из группы?"
                        }
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val id = targetMember.member.id
                            memberToDelete = null
                            onRemoveMemberClick(id)
                        }
                    ) {
                        Text("Удалить", color = RedDebt)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { memberToDelete = null }) {
                        Text("Отмена")
                    }
                }
            )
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
                ambientColor = Color(0xFF8B88FF).copy(alpha = 0.14f),
                spotColor = Color(0xFF8B88FF).copy(alpha = 0.14f)
            )
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White)
            .padding(vertical = 20.dp, horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Ты должен",
                fontSize = 13.sp,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = formatRublesWhole(youOweMinor),
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = RedDebt
            )
        }

        Box(
            modifier = Modifier
                .width(1.dp)
                .height(48.dp)
                .background(Color(0xFFEBEDF5))
        )

        Spacer(modifier = Modifier.width(20.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Тебе должны",
                fontSize = 13.sp,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = formatRublesWhole(owedToYouMinor),
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = GreenCredit
            )
        }
    }
}

@Composable
private fun InviteLinkBar(
    inviteLink: String,
    onCopyClick: () -> Unit,
    onRegenerateClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.Link,
            contentDescription = null,
            tint = PrimaryPurple,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = inviteLink,
            fontSize = 13.sp,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(SoftPurpleBg)
                .clickable(onClick = onCopyClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.ContentCopy,
                contentDescription = "Скопировать ссылку",
                tint = PrimaryPurple,
                modifier = Modifier.size(16.dp)
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFFF4F5F9))
                .clickable(onClick = onRegenerateClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Refresh,
                contentDescription = "Обновить ссылку",
                tint = TextSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun MemberBalanceRow(
    item: MemberBalanceUi,
    onDeleteClick: () -> Unit
) {
    val isOwedToYou = item.balanceMinor > 0L
    val subtitle = if (isOwedToYou) "Тебе должны" else "Ты должен"
    val amountColor = if (isOwedToYou) GreenCredit else RedDebt

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 6.dp,
                shape = RoundedCornerShape(18.dp),
                ambientColor = Color(0xFF8B88FF).copy(alpha = 0.10f),
                spotColor = Color(0xFF8B88FF).copy(alpha = 0.10f)
            )
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White)
            .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(item.member.badgeColor),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = item.member.initials,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.member.name,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 13.sp,
                color = TextSecondary
            )
        }

        Text(
            text = formatRublesWhole(abs(item.balanceMinor)),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = amountColor
        )

        IconButton(onClick = onDeleteClick) {
            Icon(
                imageVector = Icons.Outlined.Delete,
                contentDescription = "Удалить участника",
                tint = TextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private fun formatRublesWhole(minor: Long): String {
    val rubles = minor / 100
    val kopeks = minor % 100
    return if (kopeks == 0L) "$rubles ₽" else "$rubles,${kopeks.toString().padStart(2, '0')} ₽"
}

@Preview(showBackground = true)
@Composable
fun GroupDetailsScreenPreview() {
    val memberMe = GroupMemberUi(
        id = "m-1",
        name = "Вы",
        initials = "В",
        badgeColor = Color(0xFFCFF5E7),
        isCurrentUser = true
    )
    val memberAlex = GroupMemberUi(
        id = "m-2",
        name = "Саша",
        initials = "С",
        badgeColor = Color(0xFFE0DEFF)
    )
    val memberMasha = GroupMemberUi(
        id = "m-3",
        name = "Маша",
        initials = "М",
        badgeColor = Color(0xFFFCE2C4)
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