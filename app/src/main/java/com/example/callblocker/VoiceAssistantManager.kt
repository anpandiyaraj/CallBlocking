package com.example.callblocker

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.util.Log
import com.example.callblocker.data.AppSettings
import com.example.callblocker.data.BlockedContact
import com.example.callblocker.data.CallBlockerDao
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.Locale

class VoiceAssistantManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val dao: CallBlockerDao
) {

    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening

    private val _recognizedText = MutableStateFlow("")
    val recognizedText: StateFlow<String> = _recognizedText

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private val _isTtsReady = MutableStateFlow(false)

    init {
        // Initialize TextToSpeech
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val localeResult = tts?.setLanguage(Locale.getDefault())
                if (localeResult == TextToSpeech.LANG_MISSING_DATA || localeResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                    Log.e(TAG, "TTS Language is not supported or missing data.")
                } else {
                    _isTtsReady.value = true
                    Log.d(TAG, "TTS Initialization successful.")
                }
            } else {
                Log.e(TAG, "TTS Initialization failed.")
            }
        }
    }

    fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            val msg = "Speech recognition is not available on this device."
            _error.value = msg
            speak(msg)
            return
        }

        // Must run on main thread
        scope.launch(Dispatchers.Main) {
            try {
                // Cancel existing recognition if active
                speechRecognizer?.destroy()

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                }

                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                    setRecognitionListener(object : RecognitionListener {
                        override fun onReadyForSpeech(params: Bundle?) {
                            _isListening.value = true
                            _error.value = null
                            _recognizedText.value = "Listening..."
                            Log.d(TAG, "SpeechRecognizer is ready for speech.")
                        }

                        override fun onBeginningOfSpeech() {
                            Log.d(TAG, "SpeechRecognizer: Speech started.")
                        }

                        override fun onRmsChanged(rmsdB: Float) {}

                        override fun onBufferReceived(buffer: ByteArray?) {}

                        override fun onEndOfSpeech() {
                            _isListening.value = false
                            Log.d(TAG, "SpeechRecognizer: Speech ended.")
                        }

                        override fun onError(errorCode: Int) {
                            _isListening.value = false
                            val errorMsg = getErrorMessage(errorCode)
                            _error.value = errorMsg
                            Log.e(TAG, "SpeechRecognizer Error: $errorMsg ($errorCode)")
                            
                            // Only speak error if it isn't an obvious user cancel or silence timeout
                            if (errorCode != SpeechRecognizer.ERROR_NO_MATCH && errorCode != SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                                speak("Voice recognition error: $errorMsg")
                            }
                        }

                        override fun onResults(results: Bundle?) {
                            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            val text = matches?.firstOrNull() ?: ""
                            _recognizedText.value = text
                            Log.d(TAG, "SpeechRecognizer Result: $text")
                            if (text.isNotEmpty()) {
                                processCommand(text)
                            }
                        }

                        override fun onPartialResults(partialResults: Bundle?) {
                            val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            val text = matches?.firstOrNull() ?: ""
                            if (text.isNotEmpty()) {
                                _recognizedText.value = text
                            }
                        }

                        override fun onEvent(eventType: Int, params: Bundle?) {}
                    })

                    startListening(intent)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to initialize SpeechRecognizer", e)
                _error.value = e.message
            }
        }
    }

    fun stopListening() {
        scope.launch(Dispatchers.Main) {
            speechRecognizer?.stopListening()
            _isListening.value = false
        }
    }

    fun speak(text: String) {
        if (_isTtsReady.value) {
            Log.d(TAG, "Speaking: $text")
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "VoiceAssistantTTS")
        } else {
            Log.w(TAG, "TTS not initialized yet. Skipping speech: $text")
        }
    }

    private fun processCommand(text: String) {
        scope.launch(Dispatchers.IO) {
            val trimmed = text.trim()

            // 1. Add [Name] [Digits]
            // We use a regex that matches "add", then any name (allowing multiple words), then digits at the end
            val addRegex = Regex("(?i)^add\\s+(.+?)\\s+(\\+?[\\d\\s-]+)$")

            // 2. Remove [Name/Digits]
            val removeRegex = Regex("(?i)^remove\\s+(.+)$")

            // 3. Pause blocker
            val pauseRegex = Regex("(?i)^pause\\s+blocker$")

            // 4. Resume blocker
            val resumeRegex = Regex("(?i)^resume\\s+blocker$")

            when {
                addRegex.matches(trimmed) -> {
                    val matchResult = addRegex.matchEntire(trimmed)!!
                    val name = matchResult.groupValues[1].trim()
                    val rawPhone = matchResult.groupValues[2]
                    // Normalize phone number to only digits and + prefix
                    val normalizedPhone = rawPhone.filter { it.isDigit() || it == '+' }

                    val contact = BlockedContact(
                        name = name,
                        phoneNumber = normalizedPhone,
                        isPermanentlyBlocked = true
                    )
                    dao.insertBlockedContact(contact)
                    speak("Added $name with phone number $rawPhone to the blocklist")
                }

                removeRegex.matches(trimmed) -> {
                    val matchResult = removeRegex.matchEntire(trimmed)!!
                    val query = matchResult.groupValues[1].trim()

                    val contacts = dao.getAllBlockedContactsSync()
                    val matched = contacts.filter { contact ->
                        contact.name.equals(query, ignoreCase = true) ||
                                contact.phoneNumber.filter { it.isDigit() } == query.filter { it.isDigit() }
                    }

                    if (matched.isNotEmpty()) {
                        matched.forEach { dao.deleteBlockedContact(it) }
                        speak("Removed ${matched.first().name} from blocked list")
                    } else {
                        speak("No blocked contact found matching $query")
                    }
                }

                pauseRegex.matches(trimmed) -> {
                    dao.insertAppSettings(AppSettings(id = 0, isBlockedPaused = true))
                    speak("Interception processes temporarily paused")
                }

                resumeRegex.matches(trimmed) -> {
                    dao.insertAppSettings(AppSettings(id = 0, isBlockedPaused = false))
                    speak("Interception processes resumed")
                }

                else -> {
                    speak("Command not recognized. Try saying add John 1234567, remove John, pause blocker, or resume blocker.")
                }
            }
        }
    }

    private fun getErrorMessage(error: Int): String {
        return when (error) {
            SpeechRecognizer.ERROR_AUDIO -> "Audio recording error"
            SpeechRecognizer.ERROR_CLIENT -> "Client side error"
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Insufficient permissions"
            SpeechRecognizer.ERROR_NETWORK -> "Network error"
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network timeout"
            SpeechRecognizer.ERROR_NO_MATCH -> "No speech recognized"
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer busy"
            SpeechRecognizer.ERROR_SERVER -> "Server error"
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech input detected"
            else -> "Unknown error"
        }
    }

    fun destroy() {
        scope.launch(Dispatchers.Main) {
            speechRecognizer?.destroy()
            speechRecognizer = null
        }
        tts?.stop()
        tts?.shutdown()
        _isTtsReady.value = false
    }

    companion object {
        private const val TAG = "VoiceAssistantManager"
    }
}
