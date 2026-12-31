package com.wanmonitor

import android.os.Bundle
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.DeviceHub
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private enum class AppearanceMode(val label: String) {
    CULTIVATOR("Cultivator"), DARK("Dark"), LIGHT("Light"), SYSTEM("System")
}

private data class Palette(
    val background: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val text: Color,
    val muted: Color,
    val blue: Color,
    val gold: Color,
    val red: Color,
    val outline: Color
)

private val darkPalette = Palette(
    Color(0xFF081020), Color(0xFF111D32), Color(0xFF172640),
    Color(0xFFF4F7FF), Color(0xFF9EACC5), Color(0xFF2D9CFF),
    Color(0xFFFFD700), Color(0xFFE53935), Color(0xFF263A58)
)
private val lightPalette = Palette(
    Color(0xFFF5F8FF), Color(0xFFFFFFFF), Color(0xFFDCEBFF),
    Color(0xFF14213A), Color(0xFF63728B), Color(0xFF1676D2),
    Color(0xFFAD7A00), Color(0xFFC62828), Color(0xFFD5E0F0)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        BatteryMonitoringScheduler.ensureScheduled(applicationContext)
        setContent { WannMonitorApp() }
    }
}

@Composable
private fun WannMonitorApp() {
    val context = LocalContext.current
    var modeName by remember {
        mutableStateOf(
            context.getSharedPreferences("wann_monitor", 0)
                .getString("appearance", AppearanceMode.CULTIVATOR.name)
                ?: AppearanceMode.CULTIVATOR.name
        )
    }
    val mode = AppearanceMode.values().firstOrNull { it.name == modeName } ?: AppearanceMode.CULTIVATOR
    val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
    val isDark = when (mode) {
        AppearanceMode.LIGHT -> false
        AppearanceMode.DARK, AppearanceMode.CULTIVATOR -> true
        AppearanceMode.SYSTEM -> systemDark
    }
    val palette = if (isDark) darkPalette else lightPalette
    MaterialTheme(
        colorScheme = if (isDark) darkColorScheme(
            primary = palette.blue, secondary = palette.gold,
            background = palette.background, surface = palette.surface,
            onBackground = palette.text, onSurface = palette.text
        ) else lightColorScheme(
            primary = palette.blue, secondary = palette.gold,
            background = palette.background, surface = palette.surface,
            onBackground = palette.text, onSurface = palette.text
        )
    ) {
        DashboardScreen(
            mode = mode,
            palette = palette,
            onModeChange = { selected ->
                modeName = selected.name
                context.getSharedPreferences("wann_monitor", 0).edit()
                    .putString("appearance", selected.name).apply()
            }
        )
    }
}

@Composable
private fun DashboardScreen(
    mode: AppearanceMode,
    palette: Palette,
    onModeChange: (AppearanceMode) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showThemePicker by remember { mutableStateOf(false) }
    val tabs = listOf("Beranda", "Penggunaan", "Riwayat", "Pengaturan")
    val context = LocalContext.current
    val deviceStats by produceState(initialValue = DeviceStatsReader.read(context), context) {
        while (true) {
            value = DeviceStatsReader.read(context)
            delay(3_000)
        }
    }
    val cpuUsage by produceState<Float?>(initialValue = null, context) {
        val history = BatteryHistoryRepository(context)
        var lastSavedAt = 0L
        while (true) {
            val measured = withContext(Dispatchers.IO) { CpuStatsReader.readUsagePercent() }
            value = measured
            val now = System.currentTimeMillis()
            if (measured != null && now - lastSavedAt >= 60_000L) {
                withContext(Dispatchers.IO) { history.recordCpuUsage(measured, now) }
                lastSavedAt = now
            }
            delay(3_000)
        }
    }
    val cpuSamples by produceState(
        initialValue = emptyList<CpuSampleEntity>(),
        context
    ) {
        val history = BatteryHistoryRepository(context)
        value = withContext(Dispatchers.IO) { history.recentCpuSamples() }
        while (true) {
            delay(60_000)
            value = withContext(Dispatchers.IO) { history.recentCpuSamples() }
        }
    }
    val chargingSessions by produceState(
        initialValue = emptyList<ChargingSessionEntity>(),
        context
    ) {
        val history = BatteryHistoryRepository(context)
        while (true) {
            history.record(DeviceStatsReader.read(context))
            value = history.recentSessions()
            delay(60_000)
        }
    }
    val batterySamples by produceState(
        initialValue = emptyList<BatterySampleEntity>(),
        context
    ) {
        val history = BatteryHistoryRepository(context)
        value = history.recentSamples()
        while (true) {
            value = history.recentSamples()
            delay(60_000)
        }
    }
    val networkSamples by produceState(
        initialValue = emptyList<NetworkSampleEntity>(),
        context
    ) {
        val history = BatteryHistoryRepository(context)
        value = history.latestNetworkSamples()
        while (true) {
            history.recordNetwork(NetworkStatsReader.read())
            value = history.latestNetworkSamples()
            delay(60_000)
        }
    }
    val networkSpeed by produceState(
        initialValue = NetworkSpeed(null, null),
        context
    ) {
        var previous = NetworkStatsReader.read()
        var previousAt = System.currentTimeMillis()
        while (true) {
            delay(1_000)
            val current = withContext(Dispatchers.IO) { NetworkStatsReader.read() }
            val now = System.currentTimeMillis()
            val elapsedSeconds = ((now - previousAt).coerceAtLeast(1L)) / 1_000.0
            val download = if (previous.totalRxBytes != null && current.totalRxBytes != null &&
                current.totalRxBytes >= previous.totalRxBytes) {
                ((current.totalRxBytes - previous.totalRxBytes) / elapsedSeconds).toLong()
            } else null
            val upload = if (previous.totalTxBytes != null && current.totalTxBytes != null &&
                current.totalTxBytes >= previous.totalTxBytes) {
                ((current.totalTxBytes - previous.totalTxBytes) / elapsedSeconds).toLong()
            } else null
            value = NetworkSpeed(download, upload)
            previous = current
            previousAt = now
        }
    }
    Scaffold(
        containerColor = palette.background,
        bottomBar = {
            NavigationBar(containerColor = palette.surface) {
                val icons = listOf(Icons.Default.Widgets, Icons.Default.NetworkCheck, Icons.Default.BatteryChargingFull, Icons.Default.Settings)
                tabs.forEachIndexed { index, title ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(icons[index], contentDescription = title) },
                        label = { Text(title, fontSize = 10.sp) }
                    )
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text("WANN MONITOR", color = palette.gold, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                        Text(if (selectedTab == 0) "Ringkasan perangkat" else tabs[selectedTab], color = palette.text, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                    }
                    Surface(
                        color = palette.surfaceAlt,
                        shape = CircleShape,
                        modifier = Modifier.size(46.dp).clickable { showThemePicker = true }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Settings, contentDescription = "Tema", tint = palette.gold)
                        }
                    }
                }
            }
            item {
                HeroCard(mode, palette, onThemeClick = { showThemePicker = true })
            }
            item {
                Text("Kondisi perangkat", color = palette.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricCard(
                        "Baterai",
                        deviceStats.batteryPercent?.let { "$it%" } ?: "—",
                        when (deviceStats.isCharging) {
                            true -> "Sedang mengisi daya"
                            false -> "Tidak mengisi daya"
                            null -> "Status tidak tersedia"
                        },
                        Icons.Default.BatteryChargingFull, palette, Modifier.weight(1f)
                    )
                    MetricCard(
                        "Suhu baterai",
                        deviceStats.batteryTemperatureC?.let { "%.1f°C".format(it) } ?: "—",
                        "Dari sensor baterai",
                        Icons.Default.Thermostat, palette, Modifier.weight(1f)
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricCard(
                        "RAM",
                        deviceStats.ramUsedBytes?.let { formatBytes(it) } ?: "—",
                        deviceStats.ramTotalBytes?.let { "dari ${formatBytes(it)}" } ?: "Data tidak tersedia",
                        Icons.Default.Memory, palette, Modifier.weight(1f)
                    )
                    MetricCard(
                        "Penyimpanan",
                        deviceStats.storageUsedBytes?.let { formatBytes(it) } ?: "—",
                        deviceStats.storageTotalBytes?.let { "dari ${formatBytes(it)}" } ?: "Data tidak tersedia",
                        Icons.Default.Storage, palette, Modifier.weight(1f)
                    )
                }
            }
            item {
                MetricCard(
                    "Penggunaan CPU",
                    cpuUsage?.let { "%.1f%%".format(it) } ?: "Mengukur…",
                    "Estimasi seluruh inti perangkat · diperbarui tiap 3 detik",
                    Icons.Default.Memory, palette, Modifier.fillMaxWidth()
                )
            }
            item {
                Text("Pemantauan jaringan", color = palette.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                val latestNetwork = networkSamples.getOrNull(0)
                val previousNetwork = networkSamples.getOrNull(1)
                val mobileTotal = latestNetwork?.let {
                    if (it.mobileRxBytes != null && it.mobileTxBytes != null) it.mobileRxBytes + it.mobileTxBytes else null
                }
                val wifiTotal = latestNetwork?.let {
                    val rx = if (it.totalRxBytes != null && it.mobileRxBytes != null) (it.totalRxBytes - it.mobileRxBytes).coerceAtLeast(0L) else null
                    val tx = if (it.totalTxBytes != null && it.mobileTxBytes != null) (it.totalTxBytes - it.mobileTxBytes).coerceAtLeast(0L) else null
                    if (rx != null && tx != null) rx + tx else null
                }
                val mobileDelta = if (latestNetwork != null && previousNetwork != null &&
                    latestNetwork.mobileRxBytes != null && latestNetwork.mobileTxBytes != null &&
                    previousNetwork.mobileRxBytes != null && previousNetwork.mobileTxBytes != null &&
                    latestNetwork.mobileRxBytes >= previousNetwork.mobileRxBytes &&
                    latestNetwork.mobileTxBytes >= previousNetwork.mobileTxBytes
                ) (latestNetwork.mobileRxBytes - previousNetwork.mobileRxBytes) +
                    (latestNetwork.mobileTxBytes - previousNetwork.mobileTxBytes) else null
                val totalDelta = if (latestNetwork != null && previousNetwork != null &&
                    latestNetwork.totalRxBytes != null && latestNetwork.totalTxBytes != null &&
                    previousNetwork.totalRxBytes != null && previousNetwork.totalTxBytes != null &&
                    latestNetwork.totalRxBytes >= previousNetwork.totalRxBytes &&
                    latestNetwork.totalTxBytes >= previousNetwork.totalTxBytes
                ) (latestNetwork.totalRxBytes - previousNetwork.totalRxBytes) +
                    (latestNetwork.totalTxBytes - previousNetwork.totalTxBytes) else null
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricCard(
                            "Seluler · sejak boot",
                            if (latestNetwork == null) "—" else formatNetworkBytes(mobileTotal),
                            "Terima + kirim",
                            Icons.Default.NetworkCheck, palette, Modifier.weight(1f)
                        )
                        MetricCard(
                            "Wi-Fi/lainnya · sejak boot",
                            if (latestNetwork == null) "—" else formatNetworkBytes(wifiTotal),
                            "Estimasi dari total dikurangi seluler",
                            Icons.Default.NetworkCheck, palette, Modifier.weight(1f)
                        )
                    }
                    Surface(color = palette.surface, shape = RoundedCornerShape(18.dp), border = androidx.compose.foundation.BorderStroke(1.dp, palette.outline)) {
                        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text("Pemakaian sejak sampel sebelumnya", color = palette.text, fontWeight = FontWeight.SemiBold)
                            Text("Seluler: ${formatNetworkBytes(mobileDelta)}", color = palette.muted, fontSize = 12.sp)
                            Text("Total perangkat: ${formatNetworkBytes(totalDelta)}", color = palette.muted, fontSize = 12.sp)
                            Text(
                                if (latestNetwork == null) "Menunggu sampel jaringan pertama."
                                else "Sampel: ${formatTimestamp(latestNetwork.recordedAt)}",
                                color = palette.muted, fontSize = 10.sp
                            )
                        }
                    }
                }
            }
            item {
                Surface(color = palette.surface, shape = RoundedCornerShape(18.dp), border = androidx.compose.foundation.BorderStroke(1.dp, palette.outline)) {
                    Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Kecepatan internet realtime", color = palette.text, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricCard("Download", networkSpeed.downloadBytesPerSecond?.let { formatNetworkRate(it) } ?: "—", "Kecepatan unduh", Icons.Default.NetworkCheck, palette, Modifier.weight(1f))
                            MetricCard("Upload", networkSpeed.uploadBytesPerSecond?.let { formatNetworkRate(it) } ?: "—", "Kecepatan unggah", Icons.Default.NetworkCheck, palette, Modifier.weight(1f))
                        }
                        Text("Diperbarui tiap detik · berdasarkan penghitung trafik perangkat Android sejak boot.", color = palette.muted, fontSize = 10.sp)
                    }
                }
            }
            if (selectedTab == 1) {
                item {
                    Text("Riwayat penggunaan jaringan", color = palette.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    NetworkHistoryChart(networkSamples, palette)
                    Text(
                        "Grafik menampilkan perubahan total data diterima + dikirim di antara sampel yang berurutan. Hingga 60 sampel terakhir disimpan; jarak waktu mengikuti kondisi aplikasi dan Android.",
                        color = palette.muted, fontSize = 11.sp, lineHeight = 16.sp
                    )
                }
                item {
                    Text("Riwayat penggunaan CPU", color = palette.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    CpuHistoryChart(cpuSamples, palette)
                    Text(
                        "Sampel CPU disimpan setiap sekitar 1 menit saat aplikasi terbuka. Grafik menunjukkan estimasi seluruh perangkat, bukan penggunaan per aplikasi.",
                        color = palette.muted, fontSize = 11.sp, lineHeight = 16.sp
                    )
                }
            }
            if (selectedTab == 2) {
                item {
                    Text("Grafik level baterai", color = palette.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    BatteryHistoryChart(batterySamples, palette)
                    Surface(color = palette.surface, shape = RoundedCornerShape(18.dp), border = androidx.compose.foundation.BorderStroke(1.dp, palette.outline)) {
                        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Estimasi waktu baterai tersisa", color = palette.text, fontWeight = FontWeight.SemiBold)
                            Text(
                                estimateBatteryRemaining(batterySamples, deviceStats.batteryPercent, deviceStats.isCharging),
                                color = palette.gold, fontSize = 22.sp, fontWeight = FontWeight.Bold
                            )
                            Text("Estimasi dihitung dari tren penurunan level baterai yang tersimpan. Akurasi bergantung pada jumlah dan jarak sampel.", color = palette.muted, fontSize = 10.sp)
                        }
                    }
                    Text(
                        "Grafik berdasarkan sampel yang tersimpan saat aplikasi aktif atau pemantauan latar belakang berjalan. Maksimal 120 sampel terakhir.",
                        color = palette.muted, fontSize = 11.sp, lineHeight = 16.sp
                    )
                }
                item {
                    Text("Aplikasi yang menggunakan baterai", color = palette.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Surface(color = palette.surface, shape = RoundedCornerShape(18.dp), border = androidx.compose.foundation.BorderStroke(1.dp, palette.outline)) {
                        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Lihat peringkat konsumsi baterai aplikasi dari catatan resmi Android.", color = palette.muted, fontSize = 12.sp)
                            Button(onClick = {
                                try {
                                    context.startActivity(Intent("android.intent.action.POWER_USAGE_SUMMARY"))
                                } catch (_: Exception) {
                                    context.startActivity(Intent(android.provider.Settings.ACTION_BATTERY_SAVER_SETTINGS))
                                }
                            }) {
                                Text("Buka penggunaan baterai Android")
                            }
                            Text("Android tidak menyediakan API publik untuk membaca angka konsumsi baterai setiap aplikasi secara langsung. Halaman sistem menampilkan data yang dihitung oleh Android.", color = palette.muted, fontSize = 10.sp)
                        }
                    }
                }
                item {
                    Text("Riwayat pengisian daya", color = palette.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    if (chargingSessions.isEmpty()) {
                        Text("Belum ada sesi pengisian yang tercatat. Biarkan aplikasi terbuka agar pemantauan dapat merekam perubahan status daya.", color = palette.muted, fontSize = 12.sp, lineHeight = 18.sp)
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            chargingSessions.forEach { session ->
                                Surface(color = palette.surface, shape = RoundedCornerShape(16.dp), border = androidx.compose.foundation.BorderStroke(1.dp, palette.outline)) {
                                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Text(if (session.endedAt == null) "Sedang mengisi daya" else "Sesi pengisian selesai", color = palette.text, fontWeight = FontWeight.SemiBold)
                                        Text("Mulai: " + formatTimestamp(session.startedAt) + " · Baterai " + (session.startBatteryPercent?.let { "$it%" } ?: "—"), color = palette.muted, fontSize = 11.sp)
                                        Text(if (session.endedAt == null) "Belum selesai" else "Selesai: " + formatTimestamp(session.endedAt) + " · Baterai " + (session.endBatteryPercent?.let { "$it%" } ?: "—"), color = palette.muted, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item {
                Text("Catatan", color = palette.gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text("Data baterai, RAM, dan penyimpanan dibaca dari Android. Riwayat tersimpan lokal. Saat aplikasi tidak dibuka, WorkManager mengambil sampel berkala (minimal 15 menit, dapat ditunda Android) dan receiver mencatat peristiwa sambung/lepas charger.", color = palette.muted, fontSize = 12.sp, lineHeight = 18.sp)
            }
        }
    }
    if (showThemePicker) {
        ThemePickerDialog(mode, palette, onModeChange) { showThemePicker = false }
    }
}


@Composable
private fun CpuHistoryChart(samples: List<CpuSampleEntity>, palette: Palette) {
    val points = samples.sortedBy { it.recordedAt }
        .filter { it.usagePercent.isFinite() && it.usagePercent in 0f..100f }
    val latest = points.lastOrNull()
    Surface(
        color = palette.surface,
        shape = RoundedCornerShape(18.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, palette.outline)
    ) {
        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                latest?.let { "CPU terbaru: %.1f%%".format(it.usagePercent) } ?: "Belum ada data CPU",
                color = palette.text, fontWeight = FontWeight.SemiBold
            )
            Canvas(Modifier.fillMaxWidth().height(140.dp)) {
                val chartHeight = size.height
                val chartWidth = size.width
                for (percent in listOf(0, 25, 50, 75, 100)) {
                    val y = chartHeight - (percent / 100f * chartHeight)
                    drawLine(
                        color = palette.outline,
                        start = Offset(0f, y),
                        end = Offset(chartWidth, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }
                if (points.size >= 2) {
                    val xStep = chartWidth / (points.size - 1).toFloat()
                    val coordinates = points.mapIndexed { index, sample ->
                        Offset(index * xStep, chartHeight - (sample.usagePercent / 100f * chartHeight))
                    }
                    coordinates.zipWithNext().forEach { (start, end) ->
                        drawLine(color = palette.blue, start = start, end = end, strokeWidth = 2.5.dp.toPx())
                    }
                    coordinates.forEach { drawCircle(color = palette.gold, radius = 3.dp.toPx(), center = it) }
                } else if (points.size == 1) {
                    val y = chartHeight - (points.first().usagePercent / 100f * chartHeight)
                    drawCircle(color = palette.gold, radius = 4.dp.toPx(), center = Offset(chartWidth / 2f, y))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Lama", color = palette.muted, fontSize = 10.sp)
                Text("Terbaru", color = palette.muted, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun BatteryHistoryChart(samples: List<BatterySampleEntity>, palette: Palette) {
    val points = samples.sortedBy { it.recordedAt }
        .filter { it.batteryPercent in 0..100 }
    val latest = points.lastOrNull()
    Surface(
        color = palette.surface,
        shape = RoundedCornerShape(18.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, palette.outline)
    ) {
        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                latest?.let { "Level terbaru: ${it.batteryPercent}%" } ?: "Belum ada data baterai",
                color = palette.text, fontWeight = FontWeight.SemiBold
            )
            Canvas(Modifier.fillMaxWidth().height(150.dp)) {
                val chartHeight = size.height
                val chartWidth = size.width
                for (percent in listOf(0, 25, 50, 75, 100)) {
                    val y = chartHeight - (percent / 100f * chartHeight)
                    drawLine(
                        color = palette.outline,
                        start = Offset(0f, y),
                        end = Offset(chartWidth, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }
                if (points.size >= 2) {
                    val xStep = chartWidth / (points.size - 1).toFloat()
                    val coordinates = points.mapIndexed { index, sample ->
                        Offset(
                            x = index * xStep,
                            y = chartHeight - (sample.batteryPercent / 100f * chartHeight)
                        )
                    }
                    coordinates.zipWithNext().forEach { (start, end) ->
                        drawLine(color = palette.blue, start = start, end = end, strokeWidth = 2.5.dp.toPx())
                    }
                    coordinates.forEach { point ->
                        drawCircle(color = palette.gold, radius = 3.dp.toPx(), center = point)
                    }
                } else if (points.size == 1) {
                    val y = chartHeight - (points.first().batteryPercent / 100f * chartHeight)
                    drawCircle(color = palette.gold, radius = 4.dp.toPx(), center = Offset(chartWidth / 2f, y))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Lama", color = palette.muted, fontSize = 10.sp)
                Text("Terbaru", color = palette.muted, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun NetworkHistoryChart(samples: List<NetworkSampleEntity>, palette: Palette) {
    val ordered = samples.sortedBy { it.recordedAt }
    val intervals = ordered.zipWithNext().mapNotNull { (before, after) ->
        val beforeRx = before.totalRxBytes
        val beforeTx = before.totalTxBytes
        val afterRx = after.totalRxBytes
        val afterTx = after.totalTxBytes
        if (beforeRx == null || beforeTx == null || afterRx == null || afterTx == null ||
            afterRx < beforeRx || afterTx < beforeTx
        ) null else (afterRx - beforeRx) + (afterTx - beforeTx)
    }
    val maxBytes = (intervals.maxOrNull() ?: 0L).coerceAtLeast(1L)
    Surface(
        color = palette.surface,
        shape = RoundedCornerShape(18.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, palette.outline)
    ) {
        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Lalu lintas antar-sampel", color = palette.text, fontWeight = FontWeight.SemiBold)
            Text(
                if (intervals.isEmpty()) "Belum cukup data untuk membuat grafik."
                else "Puncak interval: ${formatNetworkBytes(intervals.maxOrNull())}",
                color = palette.muted, fontSize = 11.sp
            )
            Canvas(Modifier.fillMaxWidth().height(150.dp)) {
                val chartHeight = size.height
                val chartWidth = size.width
                for (grid in 0..3) {
                    val y = chartHeight * grid / 3f
                    drawLine(
                        color = palette.outline,
                        start = Offset(0f, y),
                        end = Offset(chartWidth, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }
                if (intervals.isNotEmpty()) {
                    val slot = chartWidth / intervals.size
                    val barWidth = (slot * 0.55f).coerceAtLeast(2.dp.toPx())
                    intervals.forEachIndexed { index, bytes ->
                        val barHeight = (bytes.toDouble() / maxBytes.toDouble()).toFloat() * (chartHeight - 8.dp.toPx())
                        val x = slot * index + slot / 2f
                        drawLine(
                            color = palette.blue,
                            start = Offset(x, chartHeight),
                            end = Offset(x, chartHeight - barHeight),
                            strokeWidth = barWidth
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Lama", color = palette.muted, fontSize = 10.sp)
                Text("Terbaru", color = palette.muted, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun HeroCard(
    mode: AppearanceMode,
    palette: Palette,
    onThemeClick: () -> Unit
) {
    val cultivator = mode == AppearanceMode.CULTIVATOR
    val brush = if (cultivator) Brush.linearGradient(listOf(Color(0xFF102C53), Color(0xFF10182B), Color(0xFF3A172A)))
        else Brush.linearGradient(listOf(palette.surfaceAlt, palette.surface))
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(brush)
    ) {
        if (cultivator) {
            Image(
                painter = painterResource(R.drawable.cultivator_portrait),
                contentDescription = "Ilustrasi pendekar kultivator Wann Monitor",
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
                alpha = 0.34f
            )
            Box(Modifier.matchParentSize().background(
                Brush.horizontalGradient(listOf(Color(0xFF081020).copy(alpha = 0.58f), Color(0xFF081020).copy(alpha = 0.10f)))
            ))
        }
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = palette.gold.copy(alpha = 0.16f), shape = RoundedCornerShape(50)) {
                    Text(if (cultivator) "✦  XIANXIA EDITION" else "DEVICE MONITOR", color = palette.gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                }
                Spacer(Modifier.weight(1f))
                Icon(Icons.Default.DeviceHub, contentDescription = null, tint = palette.blue)
            }
            Text("Pantau. Pahami. Optimalkan.", color = palette.text, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            Text(
                if (cultivator) "Energi perangkatmu, dalam keseimbangan." else "Semua ringkasan perangkat dalam satu tempat.",
                color = palette.muted, fontSize = 13.sp
            )
            OutlinedButton(onClick = onThemeClick, border = androidx.compose.foundation.BorderStroke(1.dp, palette.gold), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
                Text("Tema: ${mode.label}", color = palette.gold, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun MetricCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    palette: Palette,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = palette.surface,
        shape = RoundedCornerShape(20.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, palette.outline)
    ) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, contentDescription = null, tint = palette.blue, modifier = Modifier.size(23.dp))
            Text(value, color = palette.text, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Text(title, color = palette.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text(subtitle, color = palette.muted, fontSize = 10.sp, lineHeight = 14.sp)
        }
    }
}

private fun estimateBatteryRemaining(
    samples: List<BatterySampleEntity>,
    currentPercent: Int?,
    isCharging: Boolean?
): String {
    if (isCharging == true) return "Sedang mengisi daya"
    if (currentPercent == null) return "Data baterai tidak tersedia"
    val ordered = samples.sortedBy { it.recordedAt }
    val lastChargingIndex = ordered.indexOfLast { it.isCharging }
    val discharge = ordered.drop(lastChargingIndex + 1).filter { !it.isCharging }
    if (discharge.size < 2) return "Mengumpulkan data pemakaian"
    val first = discharge.first()
    val last = discharge.last()
    val elapsedMs = last.recordedAt - first.recordedAt
    val percentDrop = first.batteryPercent - last.batteryPercent
    if (elapsedMs < 5 * 60_000L || percentDrop <= 0) return "Belum cukup data untuk estimasi"
    val percentPerHour = percentDrop / (elapsedMs / 3_600_000.0)
    if (!percentPerHour.isFinite() || percentPerHour <= 0.0) return "Belum cukup data untuk estimasi"
    val remainingMinutes = (currentPercent / percentPerHour * 60.0).toLong().coerceAtLeast(0L)
    val hours = remainingMinutes / 60
    val minutes = remainingMinutes % 60
    return if (hours > 0) "± ${hours} jam ${minutes} menit" else "± ${minutes} menit"
}

private fun formatTimestamp(timestamp: Long): String {
    return java.text.SimpleDateFormat("dd MMM yyyy, HH:mm", java.util.Locale.getDefault())
        .format(java.util.Date(timestamp))
}

private fun formatBytes(bytes: Long): String {
    val gib = bytes / (1024.0 * 1024.0 * 1024.0)
    return if (gib >= 1.0) "%.1f GB".format(gib)
    else "%.0f MB".format(bytes / (1024.0 * 1024.0))
}

@Composable
private fun ThemePickerDialog(
    current: AppearanceMode,
    palette: Palette,
    onModeChange: (AppearanceMode) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        title = { Text("Pilih tampilan", color = palette.text, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AppearanceMode.values().forEach { option ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .clickable { onModeChange(option) }.padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = current == option, onClick = { onModeChange(option) })
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(option.label, color = palette.text, fontWeight = FontWeight.SemiBold)
                            Text(
                                when (option) {
                                    AppearanceMode.CULTIVATOR -> "Biru, emas, merah dan nuansa xianxia"
                                    AppearanceMode.DARK -> "Gelap minimalis tanpa ilustrasi karakter"
                                    AppearanceMode.LIGHT -> "Terang minimalis tanpa ilustrasi karakter"
                                    AppearanceMode.SYSTEM -> "Mengikuti mode perangkat"
                                },
                                color = palette.muted, fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Selesai") } }
    )
}
