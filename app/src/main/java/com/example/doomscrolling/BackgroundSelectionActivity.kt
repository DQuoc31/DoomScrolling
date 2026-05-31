package com.example.doomscrolling

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class BackgroundSelectionActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val userLevel = intent.getIntExtra("CURRENT_USER_LEVEL", 1)

        val backgroundList = listOf(
            BackgroundItemData(R.drawable.bg01, 1),
            BackgroundItemData(R.drawable.bg02, 2),
            BackgroundItemData(R.drawable.bg03, 5),
            BackgroundItemData(R.drawable.bg01, 10)
        )

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = Color(0xFF121212),
                    surface = Color(0xFF1E1E1E)
                )
            ) {
                BackgroundSelectionScreen(
                    backgrounds = backgroundList,
                    currentLevel = userLevel,
                    onBackClick = { finish() },
                    onBackgroundSelected = { bgId ->
                        selectBackground(bgId)
                    },
                    onLockedClick = { reqLevel ->
                        Toast.makeText(this, "Bạn cần đạt Level $reqLevel để mở khóa!", Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }
    }

    private fun selectBackground(drawableId: Int) {
        val returnIntent = Intent()
        returnIntent.putExtra("SELECTED_BG_ID", drawableId)
        setResult(Activity.RESULT_OK, returnIntent)
        finish()
    }
}

data class BackgroundItemData(val imageResId: Int, val requiredLevel: Int)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackgroundSelectionScreen(
    backgrounds: List<BackgroundItemData>,
    currentLevel: Int,
    onBackClick: () -> Unit,
    onBackgroundSelected: (Int) -> Unit,
    onLockedClick: (Int) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Đổi Giao Diện", fontWeight = FontWeight.Bold) },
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
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(backgrounds) { bg ->
                BackgroundCard(
                    background = bg,
                    currentLevel = currentLevel,
                    onBackgroundSelected = onBackgroundSelected,
                    onLockedClick = onLockedClick
                )
            }
        }
    }
}

@Composable
fun BackgroundCard(
    background: BackgroundItemData,
    currentLevel: Int,
    onBackgroundSelected: (Int) -> Unit,
    onLockedClick: (Int) -> Unit
) {
    val isLocked = currentLevel < background.requiredLevel

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.6f) // Portrait aspect ratio for backgrounds
            .clickable {
                if (isLocked) {
                    onLockedClick(background.requiredLevel)
                } else {
                    onBackgroundSelected(background.imageResId)
                }
            },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(id = background.imageResId),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            
            if (isLocked) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.6f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Locked",
                            tint = Color.White,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.Black.copy(alpha = 0.7f)
                        ) {
                            Text(
                                text = "Cần Lv ${background.requiredLevel}",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}