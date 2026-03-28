package com.bookreader.presentation.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.bookreader.presentation.ui.theme.Primary
import com.bookreader.presentation.viewmodel.BackgroundMode
import com.bookreader.presentation.viewmodel.SettingsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("设置") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
        ) {
            SettingsSection(title = "阅读设置") {
                SettingsItem(
                    icon = Icons.Default.TextFields,
                    title = "字体大小",
                    subtitle = "${uiState.fontSize}sp"
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 32.dp)
                    ) {
                        IconButton(onClick = { viewModel.setFontSize(uiState.fontSize - 2) }) {
                            Icon(Icons.Default.Remove, contentDescription = "减小")
                        }
                        Slider(
                            value = uiState.fontSize.toFloat(),
                            onValueChange = { viewModel.setFontSize(it.toInt()) },
                            valueRange = 12f..32f,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { viewModel.setFontSize(uiState.fontSize + 2) }) {
                            Icon(Icons.Default.Add, contentDescription = "增大")
                        }
                    }
                }

                SettingsItem(
                    icon = Icons.Default.FormatColorFill,
                    title = "背景模式",
                    subtitle = when (uiState.backgroundMode) {
                        BackgroundMode.WHITE -> "白色"
                        BackgroundMode.SEPIA -> "米黄"
                        BackgroundMode.DARK -> "深色"
                    }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 32.dp, end = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BackgroundMode.entries.forEach { mode ->
                            FilterChip(
                                selected = uiState.backgroundMode == mode,
                                onClick = { viewModel.setBackgroundMode(mode) },
                                label = {
                                    Text(
                                        when (mode) {
                                            BackgroundMode.WHITE -> "白色"
                                            BackgroundMode.SEPIA -> "米黄"
                                            BackgroundMode.DARK -> "深色"
                                        }
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                SettingsItem(
                    icon = Icons.Default.FormatLineSpacing,
                    title = "行间距",
                    subtitle = "${uiState.lineSpacing}x"
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 32.dp, end = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(1.0f, 1.25f, 1.5f, 2.0f).forEach { spacing ->
                            FilterChip(
                                selected = uiState.lineSpacing == spacing,
                                onClick = { viewModel.setLineSpacing(spacing) },
                                label = { Text("${spacing}x") },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            SettingsSection(title = "关于") {
                SettingsItem(
                    icon = Icons.Default.Info,
                    title = "版本",
                    subtitle = "1.0.0"
                )

                SettingsItem(
                    icon = Icons.Default.PrivacyTip,
                    title = "隐私说明",
                    subtitle = "本地存储，无网络上传"
                )

                SettingsItem(
                    icon = Icons.Default.LibraryBooks,
                    title = "支持的格式",
                    subtitle = "EPUB, TXT, PDF, MOBI, AZW3, DJVU, PDG, CAJ"
                )
            }
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = Primary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
        content()
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
    }
}

@Composable
private fun SettingsItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    content: @Composable (() -> Unit)? = null
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        ListItem(
            headlineContent = { Text(title) },
            supportingContent = { Text(subtitle) },
            leadingContent = {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Primary
                )
            }
        )
        content?.invoke()
    }
}
