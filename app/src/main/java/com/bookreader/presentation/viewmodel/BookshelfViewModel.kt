package com.bookreader.presentation.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookreader.domain.model.Book
import com.bookreader.domain.usecase.*
import com.bookreader.service.HttpUploadService
import com.bookreader.service.UploadState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BookshelfUiState(
    val books: List<Book> = emptyList(),
    val isLoading: Boolean = false,
    val searchQuery: String = "",
    val isGridView: Boolean = true,
    val selectedBook: Book? = null,
    val showDeleteDialog: Boolean = false,
    val uploadState: UploadState = UploadState(),
    val errorMessage: String? = null
)

@HiltViewModel
class BookshelfViewModel @Inject constructor(
    private val getAllBooksUseCase: GetAllBooksUseCase,
    private val searchBooksUseCase: SearchBooksUseCase,
    private val importBookUseCase: ImportBookUseCase,
    private val deleteBookUseCase: DeleteBookUseCase,
    private val updateSortOrderUseCase: UpdateBookSortOrderUseCase,
    private val httpUploadService: HttpUploadService
) : ViewModel() {

    private val _uiState = MutableStateFlow(BookshelfUiState())
    val uiState: StateFlow<BookshelfUiState> = _uiState.asStateFlow()

    private val searchQuery = MutableStateFlow("")

    init {
        loadBooks()
        observeUploadState()
        startHttpServer()
    }

    private fun loadBooks() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            
            searchQuery.flatMapLatest { query ->
                if (query.isBlank()) {
                    getAllBooksUseCase()
                } else {
                    searchBooksUseCase(query)
                }
            }.collect { books ->
                _uiState.update { it.copy(books = books, isLoading = false) }
            }
        }
    }

    private fun observeUploadState() {
        viewModelScope.launch {
            httpUploadService.state.collect { uploadState ->
                _uiState.update { it.copy(uploadState = uploadState) }
            }
        }
    }

    private fun startHttpServer() {
        httpUploadService.start()
    }

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun toggleViewMode() {
        _uiState.update { it.copy(isGridView = !it.isGridView) }
    }

    fun importBook(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            importBookUseCase(uri.toString())
                .onSuccess {
                    _uiState.update { it.copy(isLoading = false, errorMessage = null) }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.message) }
                }
        }
    }

    fun selectBookForDeletion(book: Book) {
        _uiState.update { it.copy(selectedBook = book, showDeleteDialog = true) }
    }

    fun dismissDeleteDialog() {
        _uiState.update { it.copy(selectedBook = null, showDeleteDialog = false) }
    }

    fun confirmDelete() {
        val book = _uiState.value.selectedBook ?: return
        viewModelScope.launch {
            deleteBookUseCase(book)
            _uiState.update { it.copy(selectedBook = null, showDeleteDialog = false) }
        }
    }

    fun moveBook(fromIndex: Int, toIndex: Int) {
        val books = _uiState.value.books.toMutableList()
        val item = books.removeAt(fromIndex)
        books.add(toIndex, item)
        _uiState.update { it.copy(books = books) }
        
        viewModelScope.launch {
            updateSortOrderUseCase(books)
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    override fun onCleared() {
        super.onCleared()
        httpUploadService.stop()
    }
}
