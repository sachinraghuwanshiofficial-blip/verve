package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AiChatMessage
import com.example.data.model.DailySummary
import com.example.data.model.UserProfile
import com.example.data.model.WorkoutSession
import com.example.data.repository.HealthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class VerveViewModel(application: Application) : AndroidViewModel(application) {

    val repository = HealthRepository(application)

    val todaySummary: StateFlow<DailySummary?> = repository.getTodaySummary()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val recentSummaries: StateFlow<List<DailySummary>> = repository.getRecentSummaries(30)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val todayWorkouts: StateFlow<List<WorkoutSession>> = repository.getTodayWorkouts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val chatMessages: StateFlow<List<AiChatMessage>> = repository.getChatMessages()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _isCoachTyping = MutableStateFlow(false)
    val isCoachTyping: StateFlow<Boolean> = _isCoachTyping.asStateFlow()

    private val _hasPermissions = MutableStateFlow(false)
    val hasPermissions: StateFlow<Boolean> = _hasPermissions.asStateFlow()

    private val _userProfile = MutableStateFlow(repository.userProfile)
    val userProfile: StateFlow<UserProfile> = _userProfile.asStateFlow()

    init {
        checkPermissions()
        refreshData()
    }

    fun checkPermissions() {
        viewModelScope.launch {
            _hasPermissions.value = repository.healthConnectManager.hasAnyPermission()
        }
    }

    fun onPermissionsResult(granted: Boolean) {
        viewModelScope.launch {
            _hasPermissions.value = repository.healthConnectManager.hasAnyPermission()
            refreshData()
        }
    }

    fun refreshData() {
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                repository.syncData()
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun sendChatMessage(text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            _isCoachTyping.value = true
            try {
                repository.sendChatMessage(text)
            } finally {
                _isCoachTyping.value = false
            }
        }
    }

    fun deleteAllData(onComplete: () -> Unit) {
        viewModelScope.launch {
            repository.deleteAllData()
            repository.seedInitialHistoricalData()
            onComplete()
        }
    }

    fun exportData(onResult: (String) -> Unit) {
        viewModelScope.launch {
            val json = repository.exportDataAsJson()
            onResult(json)
        }
    }

    fun updateProfile(newProfile: UserProfile) {
        repository.userProfile = newProfile
        _userProfile.value = newProfile
    }
}
