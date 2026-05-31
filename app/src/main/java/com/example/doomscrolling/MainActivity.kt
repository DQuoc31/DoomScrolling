package com.example.doomscrolling

import android.app.Activity
import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    companion object {
        val MISSION_LIST = listOf(
            MissionSpec(
                id = "mission_daily_login",
                title = "Điểm danh tân thủ",
                description = "Mở ứng dụng Doomscrolling Blocker.",
                reward = 10,
                requiredLevel = 1,
                condition = { true }
            ),
            MissionSpec(
                id = "mission_under_60",
                title = "Cai nghiện sơ cấp",
                description = "Sử dụng MXH dưới 60 phút.",
                reward = 50,
                requiredLevel = 1,
                condition = { minutes -> minutes < 60 }
            ),
            MissionSpec(
                id = "mission_under_30",
                title = "Thánh kỷ luật",
                description = "Sử dụng MXH dưới 30 phút.",
                reward = 100,
                requiredLevel = 2,
                condition = { minutes -> minutes < 30 }
            ),
            MissionSpec(
                id = "mission_zero_usage",
                title = "Cai nghiện triệt để",
                description = "Không dùng MXH phút nào hôm nay!",
                reward = 200,
                requiredLevel = 5,
                condition = { minutes -> minutes == 0L }
            )
        )
    }

    private val TARGET_APPS = listOf(
        "com.zhiliaoapp.musically", "com.ss.android.ugc.trill",
        "com.facebook.katana",
        "com.instagram.android",
        "com.google.android.youtube"
    )

    private lateinit var sharedPref: SharedPreferences

    // State for Compose
    private var uiState by mutableStateOf(MainUiState())

    private val backgroundLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val bgId = result.data?.getIntExtra("SELECTED_BG_ID", 0) ?: 0
            if (bgId != 0) {
                saveBackgroundPreference(bgId)
                uiState = uiState.copy(backgroundId = bgId)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sharedPref = getSharedPreferences("DoomGameSave", Context.MODE_PRIVATE)

        val initialBgId = sharedPref.getInt("KEY_SAVED_BACKGROUND", 0)
        uiState = uiState.copy(backgroundId = initialBgId)

        checkNewDayRollover()

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF64B5F6),
                    secondary = Color(0xFF81C784),
                    background = Color(0xFF121212),
                    surface = Color(0xFF1E1E1E)
                )
            ) {
                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            refreshData()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                MainScreen(
                    uiState = uiState,
                    onGrantPermissionClick = {
                        startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                    },
                    onRefreshClick = { refreshData() },
                    onChangeBackgroundClick = {
                        val permanentXp = sharedPref.getInt("KEY_PERMANENT_XP", 0)
                        val currentLevel = (permanentXp / 500) + 1
                        val intent = Intent(this, BackgroundSelectionActivity::class.java).apply {
                            putExtra("CURRENT_USER_LEVEL", currentLevel)
                        }
                        backgroundLauncher.launch(intent)
                    },
                    onMissionsClick = {
                        val currentMinutes = getDoomscrollingMinutes()
                        val permanentXp = sharedPref.getInt("KEY_PERMANENT_XP", 0)
                        val currentLevel = (permanentXp / 500) + 1
                        val intent = Intent(this, MissionActivity::class.java).apply {
                            putExtra("EXTRA_MINUTES", currentMinutes)
                            putExtra("EXTRA_USER_LEVEL", currentLevel)
                        }
                        startActivity(intent)
                    }
                )
            }
        }
    }

    private fun refreshData() {
        if (!hasPermission()) {
            uiState = uiState.copy(hasPermission = false)
            return
        }

        val minutesUsed = getDoomscrollingMinutes()
        val continuousMinutes = getCurrentContinuousMinutes()
        val missionBonus = calculateMissionBonusFromList(minutesUsed)
        val todayBonusXp = calculateTodayBonus(minutesUsed) + missionBonus
        val permanentXp = sharedPref.getInt("KEY_PERMANENT_XP", 0)
        val currentLevel = (permanentXp / 500) + 1
        val currentProgress = permanentXp % 500

        uiState = uiState.copy(
            hasPermission = true,
            usageMinutes = minutesUsed,
            continuousMinutes = continuousMinutes,
            totalXp = permanentXp,
            todayXp = todayBonusXp,
            level = currentLevel,
            currentProgress = currentProgress
        )

        sharedPref.edit().putInt("KEY_LAST_KNOWN_DAILY_BONUS", todayBonusXp).apply()
    }

    // --- GAME LOGIC ---
    private fun calculateTodayBonus(minutesUsed: Long): Int {
        val maxQuota = 60
        return if (minutesUsed < maxQuota) {
            ((maxQuota - minutesUsed) * 10).toInt()
        } else 0
    }

    private fun calculateMissionBonusFromList(minutesUsed: Long): Int {
        var totalXp = 0
        val permanentXp = sharedPref.getInt("KEY_PERMANENT_XP", 0)
        val currentLevel = (permanentXp / 500) + 1
        for (mission in MISSION_LIST) {
            if (mission.condition(minutesUsed) && mission.requiredLevel <= currentLevel) {
                totalXp += mission.reward
            }
        }
        return totalXp
    }

    private fun checkNewDayRollover() {
        val currentDateStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val lastSavedDate = sharedPref.getString("KEY_LAST_DATE", "")

        if (lastSavedDate != "" && lastSavedDate != currentDateStr) {
            val yesterdayBonus = sharedPref.getInt("KEY_LAST_KNOWN_DAILY_BONUS", 0)
            val currentPermanent = sharedPref.getInt("KEY_PERMANENT_XP", 0)
            val newPermanent = currentPermanent + yesterdayBonus
            sharedPref.edit()
                .putInt("KEY_PERMANENT_XP", newPermanent)
                .putInt("KEY_LAST_KNOWN_DAILY_BONUS", 0)
                .putString("KEY_LAST_DATE", currentDateStr)
                .apply()
        } else if (lastSavedDate == "") {
            sharedPref.edit().putString("KEY_LAST_DATE", currentDateStr).apply()
        }
    }

    private fun getRankTitle(level: Int): String {
        return when (level) {
            in 1..2 -> "Người cai nghiện tập sự"
            in 3..5 -> "Chiến binh tập trung"
            in 6..10 -> "Bậc thầy kỷ luật"
            in 11..20 -> "Đại tôn sư thời gian"
            in 21..50 -> "Thánh sống không Doomscroll"
            else -> "Vị thần của thế giới thực"
        }
    }

    private fun saveBackgroundPreference(bgId: Int) {
        sharedPref.edit().putInt("KEY_SAVED_BACKGROUND", bgId).apply()
    }

    // --- USAGE STATS ---
    private fun getCurrentContinuousMinutes(): Long {
        if (!hasPermission()) return 0
        return try {
            val usageStatsManager = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val currentTime = System.currentTimeMillis()
            val startTime = currentTime - (1000 * 60 * 30)
            val events = usageStatsManager.queryEvents(startTime, currentTime)

            val eventList = mutableListOf<Triple<Long, Int, String>>()
            while (events.hasNextEvent()) {
                val event = UsageEvents.Event()
                if (events.getNextEvent(event)) {
                    if (TARGET_APPS.contains(event.packageName)) {
                        eventList.add(Triple(event.timeStamp, event.eventType, event.packageName))
                    }
                }
            }
            eventList.sortBy { it.first }

            val usageSessions = mutableListOf<Pair<Long, Long>>()
            var currentStart: Long? = null
            var currentApp: String? = null

            for ((timestamp, eventType, packageName) in eventList) {
                when (eventType) {
                    UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                        if (currentStart == null) {
                            currentStart = timestamp
                            currentApp = packageName
                        }
                    }
                    UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                        if (currentStart != null && currentApp == packageName) {
                            usageSessions.add(Pair(currentStart, timestamp))
                            currentStart = null
                            currentApp = null
                        }
                    }
                }
            }
            if (currentStart != null) {
                usageSessions.add(Pair(currentStart, currentTime))
            }

            if (usageSessions.isNotEmpty()) {
                usageSessions.sortByDescending { it.second }
                val (sessionStart, sessionEnd) = usageSessions[0]
                val duration = sessionEnd - sessionStart
                return duration / (1000 * 60)
            }
            0
        } catch (e: Exception) {
            0
        }
    }

    private fun getDoomscrollingMinutes(): Long {
        if (!hasPermission()) return 0
        val usageStatsManager = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val calendar = Calendar.getInstance()
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        val startTime = calendar.timeInMillis
        val endTime = System.currentTimeMillis()

        val events = usageStatsManager.queryEvents(startTime, endTime)
        var totalTimeMillis = 0L
        val openEvents = HashMap<String, Long>()
        val eventObj = UsageEvents.Event()

        while (events.hasNextEvent()) {
            events.getNextEvent(eventObj)
            if (TARGET_APPS.contains(eventObj.packageName)) {
                when (eventObj.eventType) {
                    UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                        openEvents[eventObj.packageName] = eventObj.timeStamp
                    }
                    UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                        val start = openEvents.remove(eventObj.packageName)
                        if (start != null) {
                            totalTimeMillis += (eventObj.timeStamp - start)
                        }
                    }
                }
            }
        }

        for ((_, start) in openEvents) {
            totalTimeMillis += (endTime - start)
        }
        return totalTimeMillis / 1000 / 60
    }

    private fun hasPermission(): Boolean {
        return try {
            val appOps = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            val mode = appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(),
                packageName
            )
            mode == AppOpsManager.MODE_ALLOWED
        } catch (e: Exception) {
            false
        }
    }

    @Composable
    fun MainScreen(
        uiState: MainUiState,
        onGrantPermissionClick: () -> Unit,
        onRefreshClick: () -> Unit,
        onChangeBackgroundClick: () -> Unit,
        onMissionsClick: () -> Unit
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Background Image
            if (uiState.backgroundId != 0) {
                Image(
                    painter = painterResource(id = uiState.backgroundId),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background))
            }

            // Dark overlay for readability
            Box(modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.5f)))

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp)
                    .windowInsetsPadding(WindowInsets.statusBars),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "LEVEL ${uiState.level}",
                    fontSize = 48.sp,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFFCCFFFF),
                    letterSpacing = 2.sp,
                    modifier = Modifier.padding(top = 20.dp, bottom = 8.dp)
                )

                Text(
                    text = getRankTitle(uiState.level),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(bottom = 24.dp)
                )

                // XP Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 20.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E).copy(alpha = 0.9f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "XP: ${uiState.totalXp}",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFF2E7D32).copy(alpha = 0.2f),
                                modifier = Modifier.padding(4.dp)
                            ) {
                                Text(
                                    text = "+${uiState.todayXp} XP",
                                    color = Color(0xFFA5D6A7),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        LinearProgressIndicator(
                            progress = { uiState.currentProgress / 500f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(12.dp)
                                .clip(RoundedCornerShape(6.dp)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = Color(0xFF333333)
                        )
                        Text(
                            text = "${uiState.currentProgress} / 500",
                            color = Color.Gray,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .align(Alignment.End)
                        )
                    }
                }

                // Time Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 24.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E).copy(alpha = 0.9f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "THỜI GIAN LƯỚT HÔM NAY",
                            fontSize = 12.sp,
                            color = Color.Gray,
                            letterSpacing = 1.5.sp
                        )
                        Text(
                            text = if (uiState.hasPermission) "${uiState.usageMinutes} phút" else "Chưa cấp quyền",
                            fontSize = if (uiState.hasPermission) 48.sp else 32.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            lineHeight = 40.sp,
                            color = Color(0xFF64B5F6),
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                        HorizontalDivider(color = Color(0xFF333333), modifier = Modifier.padding(vertical = 12.dp))
                        Text(
                            text = "Combo liên tục",
                            fontSize = 14.sp,
                            color = Color.Gray
                        )
                        
                        val continuousColor = when {
                            !uiState.hasPermission -> Color.Gray
                            uiState.continuousMinutes > 30 -> Color(0xFFEF5350)
                            uiState.continuousMinutes > 0 -> Color(0xFF81C784)
                            else -> Color.Gray
                        }
                        
                        Text(
                            text = if (uiState.hasPermission) "${uiState.continuousMinutes} phút" else "---",
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            color = continuousColor
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                if (!uiState.hasPermission) {
                    Button(
                        onClick = onGrantPermissionClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(60.dp)
                            .padding(bottom = 12.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F))
                    ) {
                        Text("CẤP QUYỀN TRUY CẬP", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = onRefreshClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(60.dp)
                            .padding(bottom = 12.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF388E3C))
                    ) {
                        Text("CẬP NHẬT TRẠNG THÁI", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Button(
                    onClick = onMissionsClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .padding(bottom = 12.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF57C00))
                ) {
                    Text("NHIỆM VỤ HÀNG NGÀY", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onChangeBackgroundClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp),
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(2.dp, Color.White),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                ) {
                    Text("ĐỔI GIAO DIỆN", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

data class MainUiState(
    val hasPermission: Boolean = false,
    val usageMinutes: Long = 0,
    val continuousMinutes: Long = 0,
    val totalXp: Int = 0,
    val todayXp: Int = 0,
    val level: Int = 1,
    val currentProgress: Int = 0,
    val backgroundId: Int = 0
)

data class MissionSpec(
    val id: String,
    val title: String,
    val description: String,
    val reward: Int,
    val requiredLevel: Int,
    val condition: (Long) -> Boolean
)