package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Challenge
import com.example.data.model.GameSettings
import com.example.data.model.PlayerProfile
import com.example.data.model.ValidationResult
import com.example.data.repository.ChallengeRepository
import com.example.data.repository.UserPreferencesRepository
import com.example.data.util.ValidationEngine
import com.example.ui.util.SoundManager
import com.example.ui.util.SoundType
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ChallengeViewModel(application: Application) : AndroidViewModel(application) {

    private val safeHandler = CoroutineExceptionHandler { _, throwable ->
        android.util.Log.e("ChallengeViewModel", "Unhandled coroutine error", throwable)
    }

    private val userPrefsRepo = UserPreferencesRepository(application.applicationContext)
    private val challengeRepo = ChallengeRepository(application.applicationContext)

    val playerProfile: StateFlow<PlayerProfile> = userPrefsRepo.playerProfileFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = PlayerProfile()
        )

    private val _currentChallenge = MutableStateFlow<Challenge?>(null)
    val currentChallenge: StateFlow<Challenge?> = _currentChallenge.asStateFlow()

    private val _userCode = MutableStateFlow("")
    val userCode: StateFlow<String> = _userCode.asStateFlow()

    private val _selectedOptionIndex = MutableStateFlow(-1)
    val selectedOptionIndex: StateFlow<Int> = _selectedOptionIndex.asStateFlow()

    private val _hintRevealed = MutableStateFlow(false)
    val hintRevealed: StateFlow<Boolean> = _hintRevealed.asStateFlow()

    private val _validationResult = MutableStateFlow<ValidationResult?>(null)
    val validationResult: StateFlow<ValidationResult?> = _validationResult.asStateFlow()

    private val _earnedXp = MutableStateFlow(0)
    val earnedXp: StateFlow<Int> = _earnedXp.asStateFlow()

    private val _isFinished = MutableStateFlow(false)
    val isFinished: StateFlow<Boolean> = _isFinished.asStateFlow()

    // Rewarded Ad / Sensei Meditation Scroll simulation state
    private val _isMeditating = MutableStateFlow(false)
    val isMeditating: StateFlow<Boolean> = _isMeditating.asStateFlow()

    private val _meditationCountdown = MutableStateFlow(15)
    val meditationCountdown: StateFlow<Int> = _meditationCountdown.asStateFlow()

    private var meditationJob: Job? = null

    fun loadChallenge(challengeId: String) {
        val found = challengeRepo.getChallengeById(challengeId)
        _currentChallenge.value = found
        _userCode.value = found?.initialCode ?: ""
        _selectedOptionIndex.value = -1
        _hintRevealed.value = false
        _validationResult.value = null
        _earnedXp.value = 0
        _isFinished.value = false
    }

    fun selectOption(index: Int) {
        _selectedOptionIndex.value = index
        _validationResult.value = null
    }

    fun updateCode(code: String) {
        _userCode.value = code
        if (_validationResult.value?.isSuccess == false) {
            _validationResult.value = null
        }
    }

    fun resetCode() {
        _currentChallenge.value?.let {
            _userCode.value = it.initialCode
            _validationResult.value = null
        }
    }

    fun canRevealHint(): Boolean {
        val profile = playerProfile.value
        return profile.hasUnlimitedHints || profile.hintScrollsRemaining > 0 || _hintRevealed.value
    }

    fun revealHint(soundEnabled: Boolean) {
        if (!_hintRevealed.value) {
            if (canRevealHint()) {
                _hintRevealed.value = true
                SoundManager.playSound(SoundType.HINT_REVEAL, soundEnabled)
                viewModelScope.launch(safeHandler) {
                    userPrefsRepo.incrementHintCount()
                }
            }
        }
    }

    fun startSenseiMeditation() {
        if (_isMeditating.value) return
        _isMeditating.value = true
        _meditationCountdown.value = 15
        meditationJob?.cancel()
        meditationJob = viewModelScope.launch(safeHandler) {
            for (i in 15 downTo 1) {
                _meditationCountdown.value = i
                delay(1000)
            }
            _meditationCountdown.value = 0
            _isMeditating.value = false
            // Grant 2 free hint scrolls
            userPrefsRepo.addHintScrolls(2)
            SoundManager.playSound(SoundType.PURCHASE_SUCCESS, true)
        }
    }

    fun cancelMeditation() {
        meditationJob?.cancel()
        _isMeditating.value = false
    }

    fun rewardAdWatchedForHint() {
        _hintRevealed.value = true
        viewModelScope.launch(safeHandler) {
            userPrefsRepo.addHintScrolls(2)
            SoundManager.playSound(SoundType.PURCHASE_SUCCESS, true)
        }
    }

    fun submitAnswer(settings: GameSettings) {
        val challenge = _currentChallenge.value ?: return

        viewModelScope.launch(safeHandler) {
            userPrefsRepo.incrementAttempts()
        }

        val result = if (challenge.isMultipleChoice) {
            ValidationEngine.validateMultipleChoice(challenge, _selectedOptionIndex.value)
        } else {
            ValidationEngine.validateCode(_userCode.value, challenge)
        }

        _validationResult.value = result

        if (result.isSuccess) {
            val baseReward = challenge.xpReward
            val finalReward = if (_hintRevealed.value) {
                val penaltyPercent = settings.difficulty.hintPenaltyPercent
                (baseReward * (100 - penaltyPercent) / 100).coerceAtLeast(10)
            } else {
                baseReward
            }

            _earnedXp.value = finalReward
            _isFinished.value = true

            SoundManager.playSound(
                if (challenge.isCapstone) SoundType.LEVEL_UNLOCK else SoundType.SUCCESS_FANFARE,
                settings.soundEnabled
            )

            viewModelScope.launch(safeHandler) {
                userPrefsRepo.recordLevelCompleted(
                    challengeId = challenge.id,
                    earnedXp = finalReward,
                    usedHint = _hintRevealed.value,
                    badgeEarned = challenge.badge
                )
            }
        } else {
            SoundManager.playSound(SoundType.ERROR_BUZZ, settings.soundEnabled)
        }
    }
}
