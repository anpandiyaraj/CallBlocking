package com.example.callblocker

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.ContactsContract
import android.provider.Settings
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.lifecycleScope
import com.example.callblocker.data.AppDatabase
import com.example.callblocker.data.AppSettings
import com.example.callblocker.data.BlockedCall
import com.example.callblocker.data.BlockedContact
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : ComponentActivity() {

    private lateinit var db: AppDatabase
    private lateinit var voiceAssistantManager: VoiceAssistantManager

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val recordAudioGranted = permissions[Manifest.permission.RECORD_AUDIO] ?: false
        val readPhoneStateGranted = permissions[Manifest.permission.READ_PHONE_STATE] ?: false
        Log.d("MainActivity", "Permissions - Audio: $recordAudioGranted, PhoneState: $readPhoneStateGranted")
        
        // Request Call Screening Role AFTER permissions are settled
        checkAndRequestCallScreeningRole()
    }

    private val requestRoleLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            Log.d("MainActivity", "Call Screening role granted!")
        } else {
            Log.w("MainActivity", "Call Screening role denied!")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        db = AppDatabase.getInstance(applicationContext)

        // Initialize voice assistant manager
        voiceAssistantManager = VoiceAssistantManager(
            context = this,
            scope = lifecycleScope,
            dao = db.callBlockerDao()
        )

        // Request audio recording & phone permissions on startup
        requestPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.RECORD_AUDIO,
                Manifest.permission.READ_PHONE_STATE,
                Manifest.permission.READ_PHONE_NUMBERS,
                Manifest.permission.READ_CALL_LOG,
                Manifest.permission.WRITE_CALL_LOG,
                Manifest.permission.ANSWER_PHONE_CALLS,
                Manifest.permission.READ_CONTACTS
            )
        )

        setContent {
            CallBlockerTheme {
                MainDashboard(db, voiceAssistantManager)
            }
        }
    }

    private fun checkAndRequestCallScreeningRole() {
        val roleManager = getSystemService(RoleManager::class.java)
        if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
            if (!roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) {
                val intent = roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
                requestRoleLauncher.launch(intent)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        voiceAssistantManager.destroy()
    }
}

@Composable
fun CallBlockerTheme(content: @Composable () -> Unit) {
    val darkColorScheme = darkColorScheme(
        primary = Color(0xFF8AB4F8),
        onPrimary = Color(0xFF00227B),
        primaryContainer = Color(0xFF3C5E9B),
        secondary = Color(0xFFBB86FC),
        background = Color(0xFF121212),
        surface = Color(0xFF1E1E1E),
        onBackground = Color(0xFFE3E3E3),
        onSurface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFF2A2A2A),
        onSurfaceVariant = Color(0xFFC4C4C4)
    )

    MaterialTheme(
        colorScheme = darkColorScheme,
        content = content
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainDashboard(
    db: AppDatabase,
    voiceAssistantManager: VoiceAssistantManager
) {
    val context = LocalContext.current
    val blockedContacts by db.callBlockerDao().getAllBlockedContacts().collectAsState(initial = emptyList())
    val appSettings by db.callBlockerDao().getAppSettings().collectAsState(initial = null)
    val recentBlockedCalls by db.callBlockerDao().getRecentBlockedCalls().collectAsState(initial = emptyList())
    
    val isListening by voiceAssistantManager.isListening.collectAsState()
    val recognizedText by voiceAssistantManager.recognizedText.collectAsState()
    val assistantError by voiceAssistantManager.error.collectAsState()

    val coroutineScope = rememberCoroutineScope()
    val isPaused = appSettings?.isBlockedPaused == true

    // Check Role Status
    var isRoleHeld by remember { mutableStateOf(false) }
    var isBatteryOptimized by remember { mutableStateOf(false) }
    
    val roleManager = context.getSystemService(RoleManager::class.java)
    val powerManager = context.getSystemService(PowerManager::class.java)
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isRoleHeld = roleManager?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true
                isBatteryOptimized = !powerManager.isIgnoringBatteryOptimizations(context.packageName)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
    }

    // Manual input states
    var nameInput by remember { mutableStateOf("") }
    var phoneInput by remember { mutableStateOf("") }
    var isPermanent by remember { mutableStateOf(true) }
    var startTimeInput by remember { mutableStateOf("19:30") }
    var endTimeInput by remember { mutableStateOf("07:30") }
    var selectedDays by remember { mutableStateOf(setOf(1, 2, 3, 4, 5)) } // Mon-Fri default
    var formError by remember { mutableStateOf<String?>(null) }
    
    // Track if we are editing an existing contact
    var editingContactId by remember { mutableStateOf<Int?>(null) }
    
    var showStartTimePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }

    val contactPickerLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickContact()
    ) { uri: Uri? ->
        uri?.let { contactUri ->
            val contentResolver = context.contentResolver
            contentResolver.query(contactUri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idIndex = cursor.getColumnIndex(ContactsContract.Contacts._ID)
                    val nameIndex = cursor.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME)
                    
                    if (nameIndex >= 0) nameInput = cursor.getString(nameIndex)
                    
                    val contactId = if (idIndex >= 0) cursor.getString(idIndex) else ""
                    
                    // Now query for the phone number
                    contentResolver.query(
                        ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                        null,
                        ContactsContract.CommonDataKinds.Phone.CONTACT_ID + " = ?",
                        arrayOf(contactId),
                        null
                    )?.use { phoneCursor ->
                        if (phoneCursor.moveToFirst()) {
                            val phoneNumIndex = phoneCursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                            if (phoneNumIndex >= 0) {
                                phoneInput = phoneCursor.getString(phoneNumIndex).replace(" ", "").replace("-", "")
                            }
                        }
                    }
                }
            }
        }
    }

    val onAddContact: () -> Unit = {
        if (nameInput.trim().isEmpty() || phoneInput.trim().isEmpty()) {
            formError = "Name and phone number cannot be empty."
        } else {
            val timePattern = Regex("^([01]\\d|2[0-3]):[0-5]\\d$")
            if (!isPermanent && (!timePattern.matches(startTimeInput.trim()) || !timePattern.matches(endTimeInput.trim()))) {
                formError = "Time must be in 24h format HH:mm (e.g. 19:30)."
            } else {
                formError = null
                coroutineScope.launch(Dispatchers.IO) {
                    db.callBlockerDao().insertBlockedContact(
                        BlockedContact(
                            id = editingContactId ?: 0,
                            name = nameInput.trim(),
                            phoneNumber = phoneInput.trim(),
                            isPermanentlyBlocked = isPermanent,
                            startBlockTime = if (isPermanent) "00:00" else startTimeInput.trim(),
                            endBlockTime = if (isPermanent) "23:59" else endTimeInput.trim(),
                            daysOfWeek = if (isPermanent) "1,2,3,4,5,6,7" else selectedDays.sorted().joinToString(",")
                        )
                    )
                    // Clear inputs and exit edit mode
                    nameInput = ""
                    phoneInput = ""
                    editingContactId = null
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Hands-Free Call Blocker", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    titleContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // 1. Weekly Grid Header
            WeeklyHeader()

            // 1b. Status & Troubleshooting Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Status & Troubleshooting",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    StatusRow(
                        label = "Call Screening Role",
                        isActive = isRoleHeld,
                        errorText = "Denied - System cannot intercept calls",
                        onFix = {
                            val roleManager = context.getSystemService(RoleManager::class.java)
                            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
                                val intent = roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
                                try {
                                    // Try the official dialog first
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    // Fallback to Default Apps settings if the dialog fails
                                    val settingsIntent = Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
                                    context.startActivity(settingsIntent)
                                }
                            }
                        }
                    )
                    
                    StatusRow(
                        label = "Battery Optimization",
                        isActive = !isBatteryOptimized,
                        errorText = "Enabled - App might be killed",
                        onFix = {
                            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                data = Uri.parse("package:${context.packageName}")
                            }
                            context.startActivity(intent)
                        }
                    )

                    if (!isRoleHeld) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Samsung Tip: If the button above doesn't work, go to Phone App Settings -> Spam and Call ID and ensure this app is selected.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                }
            }

            // 2. Global Active / Paused State Row
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isPaused) Color(0xFF3E2723) else Color(0xFF1B5E20)
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .background(color = if (isPaused) Color.Red else Color.Green, shape = CircleShape)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isPaused) "BLOCKER IS PAUSED" else "BLOCKER IS ACTIVE",
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Switch(
                        checked = !isPaused,
                        onCheckedChange = { checked ->
                            coroutineScope.launch(Dispatchers.IO) {
                                db.callBlockerDao().insertAppSettings(AppSettings(id = 0, isBlockedPaused = !checked))
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.Green,
                            checkedTrackColor = Color.Green.copy(alpha = 0.5f),
                            uncheckedThumbColor = Color.Red,
                            uncheckedTrackColor = Color.Red.copy(alpha = 0.5f)
                        )
                    )
                }
            }

            // 3. Hands-Free Voice Assistant Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Hands-Free Voice Assistant",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
                    val scale by infiniteTransition.animateFloat(
                        initialValue = 1f,
                        targetValue = if (isListening) 1.15f else 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(800, easing = LinearEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "scale"
                    )

                    IconButton(
                        onClick = {
                            if (isListening) {
                                voiceAssistantManager.stopListening()
                            } else {
                                voiceAssistantManager.startListening()
                            }
                        },
                        modifier = Modifier
                            .size(72.dp)
                            .scale(scale)
                            .background(
                                color = if (isListening) Color(0xFFD32F2F) else MaterialTheme.colorScheme.primary,
                                shape = CircleShape
                            )
                    ) {
                        Icon(
                            imageVector = if (isListening) Icons.Filled.Mic else Icons.Filled.MicOff,
                            contentDescription = "Microphone",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = if (isListening) "Listening... Command it!" else "Tap Mic to control blocker hands-free",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isListening) Color(0xFFE57373) else MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (recognizedText.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Heard: \"$recognizedText\"",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp),
                                textAlign = TextAlign.Center,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    assistantError?.let { err ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Error: $err",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Commands: \"add [name] [number]\", \"remove [name]\", \"pause blocker\", \"resume blocker\"",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        textAlign = TextAlign.Center
                    )
                }
            }

            // 4. Manual Entry Form Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = if (editingContactId != null) "Update Block Rule" else "Add Block Rule Manually",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Contact Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                    )

                    OutlinedTextField(
                        value = phoneInput,
                        onValueChange = { phoneInput = it },
                        label = { Text("Phone Number") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Block Permanently (24/7)",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Switch(
                            checked = isPermanent,
                            onCheckedChange = { isPermanent = it }
                        )
                    }

                    AnimatedVisibility(visible = !isPermanent) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Start Time Button/Field
                                Box(modifier = Modifier.weight(1f)) {
                                    OutlinedTextField(
                                        value = formatTo12Hr(startTimeInput),
                                        onValueChange = { },
                                        label = { Text("Start Block") },
                                        readOnly = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        enabled = false,
                                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                                            disabledTextColor = MaterialTheme.colorScheme.onSurface,
                                            disabledBorderColor = MaterialTheme.colorScheme.outline,
                                            disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    )
                                    // Overlay a clickable box because disabled fields don't click
                                    Box(modifier = Modifier.matchParentSize().clickable { showStartTimePicker = true })
                                }

                                // End Time Button/Field
                                Box(modifier = Modifier.weight(1f)) {
                                    OutlinedTextField(
                                        value = formatTo12Hr(endTimeInput),
                                        onValueChange = { },
                                        label = { Text("End Block") },
                                        readOnly = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        enabled = false,
                                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                                            disabledTextColor = MaterialTheme.colorScheme.onSurface,
                                            disabledBorderColor = MaterialTheme.colorScheme.outline,
                                            disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    )
                                    Box(modifier = Modifier.matchParentSize().clickable { showEndTimePicker = true })
                                }
                            }

                            if (showStartTimePicker) {
                                TimePickerDialog(
                                    onDismiss = { showStartTimePicker = false },
                                    onConfirm = { h, m ->
                                        startTimeInput = String.format(Locale.getDefault(), "%02d:%02d", h, m)
                                        showStartTimePicker = false
                                    },
                                    initialHour = startTimeInput.split(":")[0].toInt(),
                                    initialMinute = startTimeInput.split(":")[1].toInt()
                                )
                            }

                            if (showEndTimePicker) {
                                TimePickerDialog(
                                    onDismiss = { showEndTimePicker = false },
                                    onConfirm = { h, m ->
                                        endTimeInput = String.format(Locale.getDefault(), "%02d:%02d", h, m)
                                        showEndTimePicker = false
                                    },
                                    initialHour = endTimeInput.split(":")[0].toInt(),
                                    initialMinute = endTimeInput.split(":")[1].toInt()
                                )
                            }
                            
                            Text(
                                text = "Active Days",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                val dayLabels = listOf("M", "T", "W", "T", "F", "S", "S")
                                dayLabels.forEachIndexed { index, label ->
                                    val dayNum = index + 1
                                    val isSelected = selectedDays.contains(dayNum)
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .background(
                                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                                shape = CircleShape
                                            )
                                            .clickable {
                                                selectedDays = if (isSelected) {
                                                    selectedDays - dayNum
                                                } else {
                                                    selectedDays + dayNum
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    formError?.let { err ->
                        Text(
                            text = err,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (editingContactId == null) {
                            Button(
                                onClick = { contactPickerLauncher.launch(null) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp),
                                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary
                                )
                            ) {
                                Text("Pick Contact")
                            }
                        }

                        Button(
                            onClick = onAddContact,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(if (editingContactId != null) "Update" else "+ Blocklist")
                        }
                    }

                    if (editingContactId != null) {
                        androidx.compose.material3.TextButton(
                            onClick = {
                                editingContactId = null
                                nameInput = ""
                                phoneInput = ""
                            },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text("Cancel Edit", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            // 5. Active Blocked Contacts List
            Text(
                text = "Blocked Call History",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            if (recentBlockedCalls.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                ) {
                    Text(
                        text = "No history yet. Blocked calls will appear here.",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        recentBlockedCalls.take(5).forEach { call ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(text = call.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                    Text(text = call.phoneNumber, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    text = formatTo12Hr(call.time),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                        androidx.compose.material3.TextButton(
                            onClick = {
                                coroutineScope.launch(Dispatchers.IO) {
                                    db.callBlockerDao().clearCallLogs()
                                }
                            },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text("Clear History", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            // 6. Active Blocked Contacts List
            Text(
                text = "Active Blocklist (${blockedContacts.size})",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            if (blockedContacts.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "No blocked contacts active. Use the form above or the Voice Assistant to add rules.",
                        modifier = Modifier.padding(24.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(blockedContacts, key = { it.id }) { contact ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val initials = contact.name.take(2).uppercase()
                                    Text(
                                        text = initials,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = contact.name,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = contact.phoneNumber,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    val scheduleText = if (contact.isPermanentlyBlocked) {
                                        "Always Blocked"
                                    } else {
                                        val days = contact.daysOfWeek.split(",").mapNotNull { it.toIntOrNull() }
                                        val dayLabels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
                                        val activeDays = days.map { dayLabels[it - 1] }.joinToString(", ")
                                        "Blocked: ${formatTo12Hr(contact.startBlockTime)} - ${formatTo12Hr(contact.endBlockTime)}\nDays: $activeDays"
                                    }
                                    Text(
                                        text = scheduleText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (contact.isPermanentlyBlocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.padding(end = 4.dp)
                                    ) {
                                        Text(
                                            text = "24/7",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Switch(
                                            checked = contact.isPermanentlyBlocked,
                                            onCheckedChange = { checked ->
                                                coroutineScope.launch(Dispatchers.IO) {
                                                    db.callBlockerDao().insertBlockedContact(
                                                        contact.copy(isPermanentlyBlocked = checked)
                                                    )
                                                }
                                            },
                                            modifier = Modifier.scale(0.7f)
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            // Fill the form with this contact's details for editing
                                            editingContactId = contact.id
                                            nameInput = contact.name
                                            phoneInput = contact.phoneNumber
                                            isPermanent = contact.isPermanentlyBlocked
                                            if (!contact.isPermanentlyBlocked) {
                                                startTimeInput = contact.startBlockTime
                                                endTimeInput = contact.endBlockTime
                                                selectedDays = contact.daysOfWeek.split(",").mapNotNull { it.toIntOrNull() }.toSet()
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = "Edit",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            coroutineScope.launch(Dispatchers.IO) {
                                                db.callBlockerDao().deleteBlockedContact(contact)
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = "Delete",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StatusRow(
    label: String,
    isActive: Boolean,
    errorText: String,
    onFix: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(color = if (isActive) Color.Green else Color.Red, shape = CircleShape)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
            }
            if (!isActive) {
                Text(
                    text = errorText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
        if (!isActive) {
            androidx.compose.material3.TextButton(
                onClick = onFix,
                modifier = Modifier.height(32.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 0.dp)
            ) {
                Text("Fix", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
fun WeeklyHeader() {
    val today = java.time.LocalDate.now()
    val currentDayOfWeek = today.dayOfWeek.value // 1 = Monday, 7 = Sunday
    val days = (1..7).map { i ->
        val diff = (i - currentDayOfWeek).toLong()
        today.plusDays(diff)
    }
    val daysOfWeekLabels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Active Interception Schedule",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                days.forEachIndexed { index, date ->
                    val isToday = date.isEqual(today)
                    val dayLabel = daysOfWeekLabels[index]
                    val dayNumber = date.dayOfMonth.toString()

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .padding(2.dp)
                            .background(
                                color = if (isToday) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .padding(vertical = 8.dp, horizontal = 4.dp)
                    ) {
                        Text(
                            text = dayLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isToday) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = dayNumber,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isToday) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePickerDialog(
    onDismiss: () -> Unit,
    onConfirm: (hour: Int, minute: Int) -> Unit,
    initialHour: Int = 0,
    initialMinute: Int = 0
) {
    val timePickerState = rememberTimePickerState(
        initialHour = initialHour,
        initialMinute = initialMinute,
        is24Hour = false
    )

    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Select Time",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(bottom = 20.dp)
                )
                TimePicker(state = timePickerState)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    androidx.compose.material3.TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    androidx.compose.material3.TextButton(
                        onClick = { onConfirm(timePickerState.hour, timePickerState.minute) }
                    ) {
                        Text("OK")
                    }
                }
            }
        }
    }
}

fun formatTo12Hr(time24: String): String {
    return try {
        val parts = time24.split(":")
        var hour = parts[0].toInt()
        val minute = parts[1].toInt()
        val amPm = if (hour < 12) "AM" else "PM"
        if (hour == 0) hour = 12
        if (hour > 12) hour -= 12
        String.format(Locale.getDefault(), "%02d:%02d %s", hour, minute, amPm)
    } catch (e: Exception) {
        time24
    }
}
