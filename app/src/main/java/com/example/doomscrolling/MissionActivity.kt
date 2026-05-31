package com.example.doomscrolling

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MissionActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val minutesUsed = intent.getLongExtra("EXTRA_MINUTES", 0)
        val currentLevel = intent.getIntExtra("EXTRA_USER_LEVEL", 1)

        val missionDisplayList = MainActivity.MISSION_LIST.map { spec ->
            val isMet = spec.condition(minutesUsed)
            var desc = spec.description
            if (spec.id.contains("under")) {
                desc += " ($minutesUsed phút)"
            }
            MissionItemData(
                title = spec.title,
                description = desc,
                rewardXp = spec.reward,
                requiredLevel = spec.requiredLevel,
                isCompleted = isMet
            )
        }

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = Color(0xFF121212),
                    surface = Color(0xFF1E1E1E)
                )
            ) {
                MissionScreen(
                    missions = missionDisplayList,
                    currentLevel = currentLevel,
                    onBackClick = { finish() }
                )
            }
        }
    }
}

data class MissionItemData(
    val title: String,
    val description: String,
    val rewardXp: Int,
    val requiredLevel: Int,
    val isCompleted: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MissionScreen(
    missions: List<MissionItemData>,
    currentLevel: Int,
    onBackClick: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Nhiệm vụ", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF1E1E1E),
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(missions) { mission ->
                MissionCard(mission = mission, currentLevel = currentLevel)
            }
        }
    }
}

@Composable
fun MissionCard(mission: MissionItemData, currentLevel: Int) {
    val isLocked = currentLevel < mission.requiredLevel
    
    val alphaValue = if (isLocked) 0.5f else 1.0f

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(alphaValue),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E)),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isLocked) "Nhiệm vụ Lv ${mission.requiredLevel}" else mission.title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (isLocked) "Cần đạt Level ${mission.requiredLevel} để mở khóa bí mật này." else mission.description,
                    fontSize = 14.sp,
                    color = Color.Gray
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (isLocked) "?? XP" else "+${mission.rewardXp} XP",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isLocked) Color.Gray else Color(0xFFFFD700)
                )
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            if (isLocked) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Locked",
                    tint = Color.Gray,
                    modifier = Modifier.size(32.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Status",
                    tint = if (mission.isCompleted) Color(0xFF4CAF50) else Color.DarkGray,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
    }
}