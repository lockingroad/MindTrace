package com.mindtrace.app.ui.record

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mindtrace.app.data.local.entity.ScreenRecord
import com.mindtrace.app.data.repository.ScreenRecordRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 记录详情 ViewModel
 */
@HiltViewModel
class RecordDetailViewModel @Inject constructor(
    private val repository: ScreenRecordRepository
) : ViewModel() {

    private val _record = MutableStateFlow<ScreenRecord?>(null)
    val record: StateFlow<ScreenRecord?> = _record.asStateFlow()

    fun loadRecord(id: Long) {
        viewModelScope.launch {
            _record.value = repository.getRecordById(id)
        }
    }
}
