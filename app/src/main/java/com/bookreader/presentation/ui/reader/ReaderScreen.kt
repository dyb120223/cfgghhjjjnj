package com.bookreader.presentation.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.bookreader.domain.model.Chapter
import com.bookreader.presentation.ui.theme.*
import com.bookreader.presentation.viewmodel.BackgroundMode
import com.bookreader.presentation.viewmodel.ReaderUiState
import com.bookreader.presentation.viewmodel.ReaderViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    onNavigateBack: () -> Unit,
    viewModel: ReaderViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var showTopBar by remember { mutableStateOf(true) }

    val backgroundColor = when (uiState.backgroundMode) {
        BackgroundMode.WHITE -> Color.White
        BackgroundMode.SEPIA -> SepiaBackground
        BackgroundMode.DARK -> DarkBackground
    }

    val textColor = when (uiState.backgroundMode) {
        BackgroundMode.WHITE -> TextPrimary
        BackgroundMode.SEPIA -> TextPrimary
        BackgroundMode.DARK -> DarkText
    }

    Scaffold(
        topBar = {
            if (showTopBar) {
                TopAppBar(
                    title = { Text(uiState.book?.title ?: "", maxLines = 1) },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "返回")
                        }
                    },
                    actions = {
                        IconButton(onClick = { viewModel.toggleChapterList() }) {
                            Icon(Icons.Default.List, contentDescription = "目录")
                        }
                        IconButton(onClick = { viewModel.toggleSettings() }) {
                            Icon(Icons.Default.Settings, contentDescription = "设置")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = if (uiState.backgroundMode == BackgroundMode.DARK) DarkSurface else Primary,
                        titleContentColor = Color.White,
                        navigationIconContentColor = Color.White,
                        actionIconContentColor = Color.White
                    )
                )
            }
        },
        bottomBar = {
            if (showTopBar) {
                BottomReaderBar(
                    currentPage = uiState.currentPage,
                    totalPages = uiState.totalPages,
                    onPreviousPage = viewModel::previousPage,
                    onNextPage = viewModel::nextPage
                )
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(backgroundColor)
                .padding(paddingValues)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { showTopBar = !showTopBar }
                    )
                }
        ) {
            when {
                uiState.isLoading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = Primary
                    )
                }
                uiState.errorMessage != null -> {
                    Text(
                        text = uiState.errorMessage ?: "Error",
                        color = textColor,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                else -> {
                    when (uiState.book?.format) {
                        com.bookreader.domain.model.BookFormat.PDF -> {
                            PdfReaderContent(
                                uiState = uiState,
                                backgroundColor = backgroundColor,
                                textColor = textColor
                            )
                        }
                        else -> {
                            TextReaderContent(
                                uiState = uiState,
                                backgroundColor = backgroundColor,
                                textColor = textColor
                            )
                        }
                    }
                }
            }

            if (uiState.showSettings) {
                ReaderSettingsSheet(
                    uiState = uiState,
                    onFontSizeChange = viewModel::setFontSize,
                    onBackgroundModeChange = viewModel::setBackgroundMode,
                    onLineSpacingChange = viewModel::setLineSpacing,
                    onDismiss = viewModel::toggleSettings,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }

            if (uiState.showChapterList) {
                ChapterListSheet(
                    chapters = uiState.chapters,
                    currentChapterIndex = uiState.currentPage,
                    onChapterClick = viewModel::goToChapter,
                    onDismiss = viewModel::toggleChapterList
                )
            }
        }
    }
}

@Composable
private fun TextReaderContent(
    uiState: ReaderUiState,
    backgroundColor: Color,
    textColor: Color
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = uiState.content,
            fontSize = uiState.fontSize.sp,
            lineHeight = (uiState.fontSize * uiState.lineSpacing).sp,
            color = textColor,
            textAlign = TextAlign.Justify
        )
    }
}

@Composable
private fun PdfReaderContent(
    uiState: ReaderUiState,
    backgroundColor: Color,
    textColor: Color
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "PDF阅读模式\n第 ${uiState.currentPage + 1} / ${uiState.totalPages} 页",
            color = textColor,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun BottomReaderBar(
    currentPage: Int,
    totalPages: Int,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onPreviousPage,
                enabled = currentPage > 0
            ) {
                Icon(Icons.Default.ChevronLeft, contentDescription = "上一页")
            }

            Text(
                text = "${currentPage + 1} / $totalPages",
                style = MaterialTheme.typography.bodyMedium
            )

            IconButton(
                onClick = onNextPage,
                enabled = currentPage < totalPages - 1
            ) {
                Icon(Icons.Default.ChevronRight, contentDescription = "下一页")
            }
        }
    }
}

@Composable
private fun ReaderSettingsSheet(
    uiState: ReaderUiState,
    onFontSizeChange: (Int) -> Unit,
    onBackgroundModeChange: (BackgroundMode) -> Unit,
    onLineSpacingChange: (Float) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = "阅读设置",
                style = MaterialTheme.typography.titleMedium
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Text("字体大小", style = MaterialTheme.typography.bodyMedium)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(onClick = { onFontSizeChange(uiState.fontSize - 2) }) {
                    Icon(Icons.Default.TextDecrease, contentDescription = "减小字体")
                }
                Slider(
                    value = uiState.fontSize.toFloat(),
                    onValueChange = { onFontSizeChange(it.toInt()) },
                    valueRange = 12f..32f,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { onFontSizeChange(uiState.fontSize + 2) }) {
                    Icon(Icons.Default.TextIncrease, contentDescription = "增大字体")
                }
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Text("背景模式", style = MaterialTheme.typography.bodyMedium)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BackgroundMode.entries.forEach { mode ->
                    FilterChip(
                        selected = uiState.backgroundMode == mode,
                        onClick = { onBackgroundModeChange(mode) },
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
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Text("行间距", style = MaterialTheme.typography.bodyMedium)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                listOf(1.0f, 1.25f, 1.5f, 2.0f).forEach { spacing ->
                    FilterChip(
                        selected = uiState.lineSpacing == spacing,
                        onClick = { onLineSpacingChange(spacing) },
                        label = { Text("${spacing}x") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.End)
            ) {
                Text("关闭")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChapterListSheet(
    chapters: List<Chapter>,
    currentChapterIndex: Int,
    onChapterClick: (Chapter) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = "目录",
                style = MaterialTheme.typography.titleMedium
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            LazyColumn {
                items(chapters) { chapter ->
                    ListItem(
                        headlineContent = { Text(chapter.title) },
                        modifier = Modifier.clickable { onChapterClick(chapter) },
                        colors = if (chapter.index == currentChapterIndex) {
                            ListItemDefaults.colors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        } else {
                            ListItemDefaults.colors()
                        }
                    )
                }
            }
        }
    }
}
