package com.likkho.diary.nativeapp.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.likkho.diary.nativeapp.data.NativeVaultRepository
import com.likkho.diary.nativeapp.model.PersonalDocument
import com.likkho.diary.nativeapp.model.SavedPasswordItem
import com.likkho.diary.nativeapp.model.VaultMode
import com.likkho.diary.nativeapp.ui.components.LikkhoHairlineBorder
import com.likkho.diary.nativeapp.ui.theme.LikkhoFontFamilies
import com.likkho.diary.nativeapp.ui.theme.LikkhoTheme

enum class EverydayVaultSection(
    val label: String,
    val icon: ImageVector
) {
    DOCUMENTS("Documents", Icons.Outlined.Description),
    PASSWORDS("Passwords", Icons.Outlined.VpnKey)
}

/**
 * Main Space Tab 2: Unified Everyday Vault merging [DocumentsTabScreen] and [PasswordsTabScreen]
 * under a clean `[ Documents | Passwords ]` segmented switcher.
 */
@Composable
fun EverydayVaultTabScreen(
    documents: List<PersonalDocument>,
    savedPasswords: List<SavedPasswordItem>,
    searchQuery: String,
    vaultMode: VaultMode,
    repository: NativeVaultRepository,
    onDocumentsUpdated: (List<PersonalDocument>) -> Unit,
    onPasswordsUpdated: (List<SavedPasswordItem>) -> Unit,
    onSystemPickerStateChanged: (Boolean) -> Unit = {},
    selectedSection: EverydayVaultSection? = null,
    onSectionChanged: ((EverydayVaultSection) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = LikkhoTheme.colors
    var internalSection by rememberSaveable { mutableStateOf(EverydayVaultSection.DOCUMENTS) }
    val activeSection = selectedSection ?: internalSection

    fun selectSection(next: EverydayVaultSection) {
        if (onSectionChanged != null) {
            onSectionChanged(next)
        } else {
            internalSection = next
        }
    }

    BackHandler(enabled = activeSection != EverydayVaultSection.DOCUMENTS) {
        selectSection(EverydayVaultSection.DOCUMENTS)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            EverydayVaultSection.entries.forEach { section ->
                val selected = activeSection == section
                val itemCount = when (section) {
                    EverydayVaultSection.DOCUMENTS -> documents.size
                    EverydayVaultSection.PASSWORDS -> savedPasswords.size
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .background(
                            if (selected) colors.accent.copy(alpha = 0.12f)
                            else colors.bg
                        )
                        .border(
                            LikkhoHairlineBorder,
                            if (selected) colors.accent else colors.border,
                            RectangleShape
                        )
                        .clickable { selectSection(section) }
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = section.icon,
                        contentDescription = null,
                        tint = if (selected) colors.accent else colors.muted,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = section.label,
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 12.sp,
                        color = if (selected) colors.accent else colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = itemCount.toString(),
                        fontFamily = LikkhoFontFamilies.Mono,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 10.sp,
                        color = if (selected) colors.accent else colors.muted,
                        maxLines = 1
                    )
                }
            }
        }
        HorizontalDivider(thickness = LikkhoHairlineBorder, color = colors.hairline)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            when (activeSection) {
                EverydayVaultSection.DOCUMENTS -> {
                    DocumentsTabScreen(
                        documents = documents,
                        searchQuery = searchQuery,
                        vaultMode = vaultMode,
                        repository = repository,
                        onDocumentsUpdated = onDocumentsUpdated,
                        onSystemPickerStateChanged = onSystemPickerStateChanged,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                EverydayVaultSection.PASSWORDS -> {
                    PasswordsTabScreen(
                        passwords = savedPasswords,
                        searchQuery = searchQuery,
                        vaultMode = vaultMode,
                        repository = repository,
                        onPasswordsUpdated = onPasswordsUpdated,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}
