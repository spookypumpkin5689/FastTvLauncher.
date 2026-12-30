package com.example.fasttv

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap

@Immutable
data class InstalledApp(
    val label: String,
    val packageName: String,
    val icon: Drawable,
    val isTvApp: Boolean
)

class MainActivity : ComponentActivity() {

    // Популярные пакеты SmartTube (YouTube без рекламы и со SponsorBlock)
    private val smartTubePackages = listOf(
        "com.teamsmart.videomanager.tv",
        "org.smarttube.stable",
        "org.smarttube.beta"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val apps = loadAllApps(packageManager)

        setContent {
            AppleTvLauncher(
                apps = apps,
                onLaunchApp = { pkg -> launchPackage(pkg) },
                onLaunchSmartTube = { launchSmartTube() }
            )
        }
    }

    private fun launchPackage(pkg: String) {
        val intent = packageManager.getLeanbackLaunchIntentForPackage(pkg)
            ?: packageManager.getLaunchIntentForPackage(pkg)
        if (intent != null) {
            startActivity(intent)
        } else {
            Toast.makeText(this, "Не удалось открыть приложение", Toast.LENGTH_SHORT).show()
        }
    }

    private fun launchSmartTube() {
        for (pkg in smartTubePackages) {
            val intent = packageManager.getLeanbackLaunchIntentForPackage(pkg)
                ?: packageManager.getLaunchIntentForPackage(pkg)
            if (intent != null) {
                startActivity(intent)
                return
            }
        }
        Toast.makeText(
            this,
            "Установите SmartTube на ТВ, чтобы смотреть YouTube без рекламы",
            Toast.LENGTH_LONG
        ).show()
    }

    private fun loadAllApps(pm: PackageManager): List<InstalledApp> {
        val tvIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        }
        val mobileIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val appsMap = linkedMapOf<String, InstalledApp>()

        // 1. Сначала ТВ-приложения (приоритет баннеру)
        pm.queryIntentActivities(tvIntent, 0).forEach { info ->
            val pkg = info.activityInfo.packageName
            if (pkg != packageName) {
                appsMap[pkg] = InstalledApp(
                    label = info.loadLabel(pm).toString(),
                    packageName = pkg,
                    icon = info.loadBanner(pm) ?: info.loadIcon(pm),
                    isTvApp = true
                )
            }
        }

        // 2. Затем обычные APK и системные приложения без дубликатов
        pm.queryIntentActivities(mobileIntent, 0).forEach { info ->
            val pkg = info.activityInfo.packageName
            if (pkg != packageName && !appsMap.containsKey(pkg)) {
                appsMap[pkg] = InstalledApp(
                    label = info.loadLabel(pm).toString(),
                    packageName = pkg,
                    icon = info.loadIcon(pm),
                    isTvApp = false
                )
            }
        }

        return appsMap.values.sortedWith(
            compareByDescending<InstalledApp> { it.isTvApp }
                .thenBy { it.label.lowercase() }
        )
    }
}

@Composable
fun AppleTvLauncher(
    apps: List<InstalledApp>,
    onLaunchApp: (String) -> Unit,
    onLaunchSmartTube: () -> Unit
) {
    var focusedTitle by remember { mutableStateOf(apps.firstOrNull()?.label ?: "Приложения") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF1A1A22), Color(0xFF0A0A0E))
                )
            )
            .padding(horizontal = 48.dp, vertical = 28.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Верхняя панель в стиле Apple TV + быстрая кнопка YouTube без рекламы (SmartTube)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = focusedTitle,
                        color = Color.White,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${apps.size} приложений",
                        color = Color.White.copy(alpha = 0.55f),
                        fontSize = 14.sp
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                QuickActionPill(
                    title = "YouTube без рекламы",
                    onFocused = { focusedTitle = "SmartTube (без рекламы)" },
                    onClick = onLaunchSmartTube
                )
            }

            // Быстрая сетка всех карточек без тормозов
            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                horizontalArrangement = Arrangement.spacedBy(22.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
                contentPadding = PaddingValues(bottom = 32.dp)
            ) {
                items(
                    items = apps,
                    key = { it.packageName }
                ) { app ->
                    AppCard(
                        app = app,
                        onFocused = { focusedTitle = app.label },
                        onClick = { onLaunchApp(app.packageName) }
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickActionPill(
    title: String,
    onFocused: () -> Unit,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.06f else 1f,
        animationSpec = tween(durationMillis = 100),
        label = "pill_scale"
    )

    Box(
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(50))
            .background(if (isFocused) Color(0xFFE53935) else Color(0xFF282832))
            .focusable()
            .onFocusChanged {
                isFocused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .clickable { onClick() }
            .border(
                width = if (isFocused) 2.dp else 0.dp,
                color = if (isFocused) Color.White else Color.Transparent,
                shape = RoundedCornerShape(50)
            )
            .padding(horizontal = 22.dp, vertical = 10.dp)
    ) {
        Text(
            text = title,
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun AppCard(
    app: InstalledApp,
    onFocused: () -> Unit,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.09f else 1f,
        animationSpec = tween(durationMillis = 110),
        label = "app_scale"
    )

    val bitmap = remember(app.packageName) {
        app.icon.toBitmap(width = 320, height = 180).asImageBitmap()
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF26262F))
                .focusable()
                .onFocusChanged {
                    isFocused = it.isFocused
                    if (it.isFocused) onFocused()
                }
                .clickable { onClick() }
                .border(
                    width = if (isFocused) 2.5.dp else 0.dp,
                    color = if (isFocused) Color.White else Color.Transparent,
                    shape = RoundedCornerShape(14.dp)
                )
        ) {
            Image(
                bitmap = bitmap,
                contentDescription = app.label,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = app.label,
            color = if (isFocused) Color.White else Color.White.copy(alpha = 0.65f),
            fontSize = 14.sp,
            fontWeight = if (isFocused) FontWeight.Medium else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
