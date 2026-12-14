package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.config.FirebaseConfig
import com.example.data.AdminRecord
import com.example.data.UserProfile
import com.example.ui.components.GlassCard
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.LocalSakinahPalette
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SakinahGold
import com.example.ui.theme.SakinahRose
import com.example.ui.theme.SakinahTeal
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Admin Portal > Users sub-tab for viewing signed-in users and granting or revoking Admin access.
 */
@Composable
fun AdminUsersManagerTab(
    users: List<UserProfile>,
    adminRecords: List<AdminRecord>,
    currentUserUid: String,
    onSetUserAdminStatus: (UserProfile, Boolean, (Boolean) -> Unit) -> Unit,
    onShowMessage: (String) -> Unit,
    bottomContentPadding: Dp
) {
    val palette = LocalSakinahPalette.current
    var searchQuery by remember { mutableStateOf("") }
    var quickEmailInput by remember { mutableStateOf("") }
    var pendingUid by remember { mutableStateOf<String?>(null) }
    var confirmActionUser by remember { mutableStateOf<Pair<UserProfile, Boolean>?>(null) }

    val adminUidSet = remember(adminRecords) {
        adminRecords.map { it.uid.ifBlank { it.id } }.toSet()
    }

    val effectiveUsers = remember(users, adminRecords) {
        val byUid = LinkedHashMap<String, UserProfile>()
        users.forEach { u ->
            val key = u.userId.ifBlank { u.id }
            if (key.isNotBlank()) byUid[key] = u
        }
        // Also ensure any record in /admins without a /users doc still appears
        adminRecords.forEach { rec ->
            val key = rec.uid.ifBlank { rec.id }
            if (key.isNotBlank() && key !in byUid) {
                byUid[key] = UserProfile(
                    id = key,
                    userId = key,
                    displayName = rec.email.substringBefore("@").ifBlank { "Admin User" },
                    email = rec.email,
                    role = "admin"
                )
            }
        }
        byUid.values.sortedWith(
            compareByDescending<UserProfile> { u ->
                val uid = u.userId.ifBlank { u.id }
                u.email.equals(FirebaseConfig.ADMIN_EMAIL, ignoreCase = true) ||
                    uid in adminUidSet ||
                    u.role.equals("admin", ignoreCase = true)
            }.thenBy { it.displayName.lowercase() }
        )
    }

    val filteredUsers = remember(effectiveUsers, searchQuery) {
        val q = searchQuery.trim()
        if (q.isBlank()) effectiveUsers
        else effectiveUsers.filter { u ->
            u.displayName.contains(q, ignoreCase = true) ||
                u.email.orEmpty().contains(q, ignoreCase = true)
        }
    }

    val totalAdminCount = remember(effectiveUsers, adminUidSet) {
        effectiveUsers.count { u ->
            val uid = u.userId.ifBlank { u.id }
            u.email.equals(FirebaseConfig.ADMIN_EMAIL, ignoreCase = true) ||
                uid in adminUidSet ||
                u.role.equals("admin", ignoreCase = true)
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Summary + Quick Grant Admin by Email card
        item(key = "admin_users_header_card") {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(SakinahGold.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AdminPanelSettings,
                            contentDescription = null,
                            tint = SakinahGold,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Users & Admin Roles",
                            style = MaterialTheme.typography.titleLarge,
                            color = SakinahGold
                        )
                        Text(
                            text = "${effectiveUsers.size} registered • $totalAdminCount ${if (totalAdminCount == 1) "admin" else "admins"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                Text(
                    text = "Quick Make Admin by Email",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = quickEmailInput,
                        onValueChange = { quickEmailInput = it },
                        placeholder = { Text("Enter user's Google email") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = GlassSurface,
                            unfocusedContainerColor = GlassSurface,
                            focusedBorderColor = SakinahTeal,
                            unfocusedBorderColor = GlassBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_quick_email_input")
                    )
                    Button(
                        onClick = {
                            val email = quickEmailInput.trim()
                            if (email.isBlank() || !email.contains("@")) {
                                onShowMessage("Enter a valid email address.")
                                return@Button
                            }
                            val matched = effectiveUsers.firstOrNull {
                                it.email.equals(email, ignoreCase = true)
                            }
                            if (matched == null) {
                                onShowMessage("User not found yet. Ask them to sign into Sakinah once, then tap Make Admin.")
                                return@Button
                            }
                            val matchedUid = matched.userId.ifBlank { matched.id }
                            val alreadyAdmin = matched.email.equals(FirebaseConfig.ADMIN_EMAIL, ignoreCase = true) ||
                                matchedUid in adminUidSet
                            if (alreadyAdmin) {
                                onShowMessage("${matched.displayName.ifBlank { email }} is already an Admin.")
                                return@Button
                            }
                            confirmActionUser = matched to true
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SakinahTeal,
                            contentColor = ObsidianVoid
                        ),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("admin_quick_make_admin_button")
                    ) {
                        Text("Make Admin", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Search Users Bar
        item(key = "admin_users_search") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search users by name or email...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = SakinahTeal) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = GlassSurface,
                    unfocusedContainerColor = GlassSurface,
                    focusedBorderColor = SakinahTeal,
                    unfocusedBorderColor = GlassBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_users_search_input")
            )
        }

        if (filteredUsers.isEmpty()) {
            item(key = "admin_users_empty") {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = TextSecondary,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = if (searchQuery.isBlank()) "No registered users yet" else "No matching users",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "Users who sign into Sakinah appear here so you can grant or revoke Admin access.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        } else {
            items(filteredUsers, key = { it.userId.ifBlank { it.id } }) { user ->
                val uid = user.userId.ifBlank { user.id }
                val isPrimaryOwner = user.email.equals(FirebaseConfig.ADMIN_EMAIL, ignoreCase = true)
                val isUserAdmin = isPrimaryOwner || uid in adminUidSet || user.role.equals("admin", ignoreCase = true)
                val isSelf = uid == currentUserUid
                val isBusy = pendingUid == uid
                val initials = user.displayName
                    .trim()
                    .split(" ")
                    .filter { it.isNotBlank() }
                    .take(2)
                    .joinToString("") { it.first().uppercase() }
                    .ifBlank { user.email?.firstOrNull()?.uppercase() ?: "U" }

                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_user_row_$uid")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isUserAdmin) SakinahGold.copy(alpha = 0.18f)
                                    else Color.White.copy(alpha = 0.08f)
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isUserAdmin) SakinahGold.copy(alpha = 0.6f) else GlassBorder,
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = initials,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isUserAdmin) SakinahGold else TextPrimary
                            )
                        }

                        Spacer(Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = user.displayName.ifBlank { "Sakinah Listener" },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                val badgeText = when {
                                    isPrimaryOwner -> "OWNER"
                                    isUserAdmin -> "ADMIN"
                                    else -> "USER"
                                }
                                val badgeColor = when {
                                    isPrimaryOwner -> SakinahGold
                                    isUserAdmin -> SakinahTeal
                                    else -> TextSecondary
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = badgeColor.copy(alpha = 0.16f),
                                    border = BorderStroke(0.75.dp, badgeColor.copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = badgeText,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = badgeColor,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (!user.email.isNullOrBlank()) {
                                Text(
                                    text = user.email,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(Modifier.width(8.dp))

                        when {
                            isBusy -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.dp,
                                    color = SakinahTeal
                                )
                            }
                            isPrimaryOwner || (isSelf && isUserAdmin) -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VerifiedUser,
                                        contentDescription = "Protected Admin",
                                        tint = SakinahGold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (isSelf) "You" else "Owner",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SakinahGold
                                    )
                                }
                            }
                            isUserAdmin -> {
                                OutlinedButton(
                                    onClick = { confirmActionUser = user to false },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, SakinahRose.copy(alpha = 0.55f)),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("admin_revoke_button_$uid")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PersonRemove,
                                        contentDescription = null,
                                        tint = SakinahRose,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "Remove",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = SakinahRose
                                    )
                                }
                            }
                            else -> {
                                Button(
                                    onClick = { confirmActionUser = user to true },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = SakinahTeal,
                                        contentColor = ObsidianVoid
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("admin_grant_button_$uid")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shield,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "Make Admin",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Confirmation Dialog before granting or revoking Admin privileges
    confirmActionUser?.let { (targetUser, makeAdmin) ->
        val label = targetUser.displayName.ifBlank { targetUser.email ?: "this user" }
        AlertDialog(
            onDismissRequest = { confirmActionUser = null },
            containerColor = palette.glassSurfaceElevated,
            titleContentColor = if (makeAdmin) SakinahTeal else SakinahRose,
            textContentColor = TextPrimary,
            title = {
                Text(if (makeAdmin) "Make Admin?" else "Remove Admin Access?")
            },
            text = {
                Text(
                    if (makeAdmin) {
                        "Grant Admin Portal access to $label (${targetUser.email.orEmpty()})? They will be able to manage reciters, surahs, stories, and broadcasts."
                    } else {
                        "Revoke Admin Portal access from $label (${targetUser.email.orEmpty()})? They will return to standard listener permissions."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val uid = targetUser.userId.ifBlank { targetUser.id }
                        confirmActionUser = null
                        pendingUid = uid
                        onSetUserAdminStatus(targetUser, makeAdmin) { ok ->
                            pendingUid = null
                            if (ok && makeAdmin) {
                                quickEmailInput = ""
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (makeAdmin) SakinahTeal else SakinahRose,
                        contentColor = if (makeAdmin) ObsidianVoid else Color.White
                    )
                ) {
                    Text(if (makeAdmin) "Make Admin" else "Remove Admin")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmActionUser = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}
