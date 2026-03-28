package com.bookreader.presentation.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookreader.data.parser.EpubParser
import com.bookreader.data.parser.PdfParser
import com.bookreader.data.parser.TxtParser
import com.bookreader.data.parser.mobi.MobiParser
import com.bookreader.domain.model.Book
import com.bookreader.domain.model.BookFormat
import com.bookreader.domain.model.Chapter
import com.bookreader.domain.repository.BookRepository
import com.bookreader.domain.usecase.UpdateReadingProgressUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ReaderUiState(
    val book: Book? = null,
    val currentPage: Int = 0,
    val totalPages: Int = 0,
    val content: String = "",
    val chapters: List<Chapter> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val fontSize: Int = 16,
    val backgroundMode: BackgroundMode = BackgroundMode.WHITE,
    val lineSpacing: Float = 1.25f,
    val showSettings: Boolean = false,
    val showChapterList: Boolean = false
)

enum class BackgroundMode {
    WHITE, SEPIA, DARK
}

@HiltViewModel
class ReaderViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: BookRepository,
    private val epubParser: EpubParser,
    private val txtParser: TxtParser,
    private val pdfParser: PdfParser,
    private val mobiParser: MobiParser,
    private val updateReadingProgressUseCase: UpdateReadingProgressUseCase
) : ViewModel() {

    private val bookId: Long = savedStateHandle.get<Long>("bookId") ?: 0L

    private val _uiState = MutableStateFlow(ReaderUiState())
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

    init {
        loadBook()
    }

    private fun loadBook() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            
            val book = repository.getBookById(bookId)
            if (book == null) {
                _uiState.update { it.copy(isLoading = false, errorMessage = "Book not found") }
                return@launch
            }
            
            _uiState.update { 
                it.copy(
                    book = book,
                    currentPage = book.currentPosition,
                    isLoading = false
                )
            }
            
            loadChapters(book)
            loadContent(book, book.currentPosition)
        }
    }

    private fun loadChapters(book: Book) {
        viewModelScope.launch {
            when (book.format) {
                BookFormat.EPUB -> {
                    epubParser.getChapterList(book.filePath).onSuccess { chapterPairs ->
                        val chapters = chapterPairs.mapIndexed { index, (title, _) ->
                            Chapter(id = index.toString(), title = title, index = index, startPage = index, endPage = index)
                        }
                        _uiState.update { it.copy(chapters = chapters) }
                    }
                }
                BookFormat.TXT -> {
                    txtParser.getChapterList(book.filePath).onSuccess { chapterPairs ->
                        val chapters = chapterPairs.mapIndexed { index, (title, startPage) ->
                            Chapter(id = index.toString(), title = title, index = index, startPage = startPage, endPage = startPage)
                        }
                        _uiState.update { it.copy(chapters = chapters) }
                    }
                }
                BookFormat.MOBI, BookFormat.AZW3 -> {
                    mobiParser.getChapterList(book.filePath).onSuccess { chapterPairs ->
                        val chapters = chapterPairs.mapIndexed { index, (title, startPage) ->
                            Chapter(id = index.toString(), title = title, index = index, startPage = startPage, endPage = startPage)
                        }
                        _uiState.update { it.copy(chapters = chapters) }
                    }
                }
                else -> {}
            }
        }
    }

    private fun loadContent(book: Book, page: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            
            val result = when (book.format) {
                BookFormat.EPUB -> epubParser.getContent(book.filePath, page)
                BookFormat.TXT -> txtParser.getContent(book.filePath, page)
                BookFormat.MOBI, BookFormat.AZW3 -> mobiParser.getContent(book.filePath, page)
                else -> Result.failure(Exception("Unsupported format"))
            }
            
            result.onSuccess { content ->
                val totalPages = when (book.format) {
                    BookFormat.EPUB -> _uiState.value.chapters.size
                    BookFormat.TXT -> txtParser.getTotalPages(book.filePath)
                    BookFormat.MOBI, BookFormat.AZW3 -> mobiParser.getTotalPages(book.filePath)
                    else -> 0
                }
                _uiState.update { 
                    it.copy(
                        content = content,
                        totalPages = totalPages,
                        currentPage = page,
                        isLoading = false
                    ) 
                }
            }.onFailure { e ->
                _uiState.update { it.copy(errorMessage = e.message, isLoading = false) }
            }
        }
    }

    fun goToPage(page: Int) {
        val book = _uiState.value.book ?: return
        if (page < 0 || page >= _uiState.value.totalPages) return
        loadContent(book, page)
        saveProgress(page)
    }

    fun nextPage() {
        val currentPage = _uiState.value.currentPage
        goToPage(currentPage + 1)
    }

    fun previousPage() {
        val currentPage = _uiState.value.currentPage
        goToPage(currentPage - 1)
    }

    fun goToChapter(chapter: Chapter) {
        goToPage(chapter.index)
        _uiState.update { it.copy(showChapterList = false) }
    }

    private fun saveProgress(page: Int) {
        viewModelScope.launch {
            updateReadingProgressUseCase(bookId, page)
        }
    }

    fun setFontSize(size: Int) {
        _uiState.update { it.copy(fontSize = size.coerceIn(12, 32)) }
    }

    fun setBackgroundMode(mode: BackgroundMode) {
        _uiState.update { it.copy(backgroundMode = mode) }
    }

    fun setLineSpacing(spacing: Float) {
        _uiState.update { it.copy(lineSpacing = spacing.coerceIn(1.0f, 2.0f)) }
    }

    fun toggleSettings() {
        _uiState.update { it.copy(showSettings = !it.showSettings) }
    }

    fun toggleChapterList() {
        _uiState.update { it.copy(showChapterList = !it.showChapterList) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }
}
