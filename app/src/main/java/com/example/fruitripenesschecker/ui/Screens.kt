package com.example.fruitripenesschecker.ui

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import coil.compose.AsyncImage
import com.example.fruitripenesschecker.data.ScanRecord
import com.example.fruitripenesschecker.utils.CsvExporter
import com.example.fruitripenesschecker.utils.LocationHelper
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

sealed class Screen(val route: String, val label: String) {
    object Home : Screen("home", "Home")
    object Camera : Screen("camera", "Camera")
    object Result : Screen("result", "Analyze")
    object History : Screen("history", "History")
    object Export : Screen("export", "Export")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppScaffold(viewModel: RipenessViewModel) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val items = listOf(Screen.Home, Screen.Camera, Screen.Result, Screen.History, Screen.Export)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Fruit Ripeness Checker", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            )
        },
        bottomBar = {
            NavigationBar {
                items.forEach { screen ->
                    NavigationBarItem(
                        selected = currentRoute == screen.route,
                        onClick = {
                            navController.navigate(screen.route) {
                                popUpTo(navController.graph.startDestinationId) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = when (screen) {
                                    Screen.Home -> Icons.Default.Home
                                    Screen.Camera -> Icons.Default.CameraAlt
                                    Screen.Result -> Icons.Default.Analytics
                                    Screen.History -> Icons.Default.History
                                    Screen.Export -> Icons.Default.Share
                                },
                                contentDescription = screen.label
                            )
                        },
                        label = { Text(screen.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Home.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Screen.Home.route) { HomeScreen(navController, viewModel) }
            composable(Screen.Camera.route) { CameraScreen(navController, viewModel) }
            composable(Screen.Result.route) { ResultScreen(viewModel) }
            composable(Screen.History.route) { HistoryScreen(viewModel) }
            composable(Screen.Export.route) { ExportScreen(viewModel) }
        }
    }
}

@Composable
fun HomeScreen(navController: NavHostController, viewModel: RipenessViewModel) {
    val records by viewModel.records.collectAsState()
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.copyUriToInternalStorage(uri)
            navController.navigate(Screen.Result.route)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Banana Ripeness Analyzer", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    "Place the banana on a white/light surface (top strip used as white-balance reference) and capture or pick an image to classify ripeness stages.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    "Total Saved Scans: ${records.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Button(
            onClick = { navController.navigate(Screen.Camera.route) },
            modifier = Modifier.fillMaxWidth().height(54.dp)
        ) {
            Icon(Icons.Default.CameraAlt, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("1. Capture Banana Photo (CameraX)")
        }

        OutlinedButton(
            onClick = { galleryLauncher.launch("image/*") },
            modifier = Modifier.fillMaxWidth().height(54.dp)
        ) {
            Icon(Icons.Default.PhotoLibrary, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("2. Pick Banana Photo from Gallery")
        }

        Divider()

        // Skill 11: Automated Python Tests Runner
        Text("Developer & Lab Verification (Python Tests)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        OutlinedButton(
            onClick = { viewModel.runPythonTests() },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.BugReport, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Run Automated NumPy / Python Tests")
        }

        viewModel.testReport?.let { report ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = report,
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
fun CameraScreen(navController: NavHostController, viewModel: RipenessViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    if (!hasCameraPermission) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("Camera permission is required to capture banana images.")
            Spacer(Modifier.height(12.dp))
            Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                Text("Grant Camera Permission")
            }
        }
        return
    }

    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var captureError by remember { mutableStateOf<String?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                val previewView = PreviewView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                cameraProviderFuture.addListener({
                    val cameraProvider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }
                    val capture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build()
                    imageCapture = capture

                    try {
                        cameraProvider.unbindAll()
                        cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            capture
                        )
                    } catch (e: Exception) {
                        captureError = "Camera bind failed: ${e.message}"
                    }
                }, ContextCompat.getMainExecutor(ctx))
                previewView
            },
            modifier = Modifier.fillMaxSize()
        )

        // Reference strip guide overlay
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .background(Color.White.copy(alpha = 0.35f))
                .align(Alignment.TopCenter),
            contentAlignment = Alignment.Center
        ) {
            Text("Keep white background in top reference strip", color = Color.Black, fontWeight = FontWeight.Bold)
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            captureError?.let {
                Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.background(Color.White).padding(4.dp))
            }
            Button(
                onClick = {
                    val capture = imageCapture ?: return@Button
                    val photoFile = File(context.filesDir, "banana_${System.currentTimeMillis()}.jpg")
                    val outputOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()
                    capture.takePicture(
                        outputOptions,
                        ContextCompat.getMainExecutor(context),
                        object : ImageCapture.OnImageSavedCallback {
                            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                viewModel.onImageSelected(photoFile.absolutePath)
                                navController.navigate(Screen.Result.route)
                            }

                            override fun onError(exception: ImageCaptureException) {
                                captureError = "Capture failed: ${exception.message}"
                            }
                        }
                    )
                },
                modifier = Modifier.fillMaxWidth().height(56.dp)
            ) {
                Icon(Icons.Default.Camera, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Capture & Proceed to Analysis")
            }
        }
    }
}

@Composable
fun ResultScreen(viewModel: RipenessViewModel) {
    val context = LocalContext.current
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { /* Permission handled gracefully in LocationHelper */ }

    LaunchedEffect(viewModel.includeLocation) {
        if (viewModel.includeLocation && !LocationHelper.hasLocationPermission(context)) {
            locationPermissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Image Analysis & Calibration", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

        if (viewModel.currentImagePath != null) {
            AsyncImage(
                model = File(viewModel.currentImagePath!!),
                contentDescription = "Selected Banana",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(12.dp)),
                contentScale = ContentScale.Crop
            )
        } else {
            Card(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "No image selected. Capture a photo or choose from gallery first.",
                    modifier = Modifier.padding(16.dp)
                )
            }
        }

        // Skill 6: Validated calibration input (invalidates previous result on change)
        OutlinedTextField(
            value = viewModel.refBrightnessInput,
            onValueChange = { viewModel.onRefBrightnessChanged(it) },
            label = { Text("White Reference Brightness (50 - 255 lum)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = { viewModel.runAnalysis() },
            enabled = !viewModel.isAnalyzing && viewModel.currentImagePath != null,
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            if (viewModel.isAnalyzing) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("Analyzing with Python NumPy...")
            } else {
                Text("Analyze Ripeness")
            }
        }

        viewModel.errorMessage?.let { err ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Text(err, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(12.dp))
            }
        }

        viewModel.analysisResult?.let { res ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Result: ${res.stage}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("• Green (Unripe): ${res.greenPct}%")
                    Text("• Yellow (Ripe): ${res.yellowPct}%")
                    Text("• Brown (Overripe): ${res.brownPct}%")
                    Divider(modifier = Modifier.padding(vertical = 4.dp))
                    Text(
                        "Calibration Factor: ${res.calibrationFactor}x (Measured Ref: ${res.measuredRef} lum | Pixels: ${res.pixelCount})",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            OutlinedTextField(
                value = viewModel.noteInput,
                onValueChange = { viewModel.onNoteChanged(it) },
                label = { Text("Optional Note (e.g., Batch A, Market Stall 3)") },
                modifier = Modifier.fillMaxWidth()
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = viewModel.includeLocation,
                    onCheckedChange = { viewModel.onIncludeLocationChanged(it) }
                )
                Text("Attach Device GPS Location (if available)")
            }

            Button(
                onClick = { viewModel.saveCurrentResult() },
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Save Record to Database")
            }
        }

        viewModel.statusMessage?.let { msg ->
            Text(msg, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun HistoryScreen(viewModel: RipenessViewModel) {
    val records by viewModel.records.collectAsState()
    var selectedFilter by remember { mutableStateOf("All") }
    var recordToDelete by remember { mutableStateOf<ScanRecord?>(null) }
    var selectedDetailRecord by remember { mutableStateOf<ScanRecord?>(null) }

    val filters = listOf("All", "Unripe", "Semi-Ripe", "Ripe", "Overripe")
    val filteredRecords = remember(records, selectedFilter) {
        if (selectedFilter == "All") records
        else records.filter { it.ripenessStage.contains(selectedFilter, ignoreCase = true) }
    }

    val sdf = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Scan History (${filteredRecords.size})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))

        // Filter chips (Skill 9)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            filters.forEach { f ->
                FilterChip(
                    selected = selectedFilter == f,
                    onClick = { selectedFilter = f },
                    label = { Text(f, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        if (filteredRecords.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No scan records found for filter: $selectedFilter")
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filteredRecords, key = { it.id }) { rec ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedDetailRecord = rec }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = File(rec.imagePath),
                                contentDescription = null,
                                modifier = Modifier.size(64.dp).clip(RoundedCornerShape(8.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rec.ripenessStage, fontWeight = FontWeight.Bold)
                                Text(
                                    "G: ${rec.greenPct}% | Y: ${rec.yellowPct}% | B: ${rec.brownPct}%",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(sdf.format(Date(rec.timestamp)), style = MaterialTheme.typography.labelSmall)
                            }
                            IconButton(onClick = { recordToDelete = rec }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }

    // Delete Confirmation Dialog (Skill 9)
    recordToDelete?.let { rec ->
        AlertDialog(
            onDismissRequest = { recordToDelete = null },
            title = { Text("Delete Record?") },
            text = { Text("Are you sure you want to delete this ${rec.ripenessStage} scan record?") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteRecord(rec)
                    recordToDelete = null
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { recordToDelete = null }) { Text("Cancel") }
            }
        )
    }

    // Record Details Dialog (Skill 9)
    selectedDetailRecord?.let { rec ->
        AlertDialog(
            onDismissRequest = { selectedDetailRecord = null },
            title = { Text("Scan Details #${rec.id}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Stage: ${rec.ripenessStage}", fontWeight = FontWeight.Bold)
                    Text("Date: ${sdf.format(Date(rec.timestamp))}")
                    Text("Green: ${rec.greenPct}% | Yellow: ${rec.yellowPct}% | Brown: ${rec.brownPct}%")
                    Text("Reference Unit: ${rec.refBrightnessUnit} lum | Factor: ${rec.calibrationFactor}x")
                    val locText = if (rec.latitude != null && rec.longitude != null) {
                        "${rec.latitude}, ${rec.longitude}"
                    } else {
                        "Unavailable"
                    }
                    Text("GPS Location: $locText")
                    if (rec.note.isNotBlank()) Text("Note: ${rec.note}")
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedDetailRecord = null }) { Text("Close") }
            }
        )
    }
}

@Composable
fun ExportScreen(viewModel: RipenessViewModel) {
    val context = LocalContext.current
    val records by viewModel.records.collectAsState()
    var selectedIds by remember(records) { mutableStateOf(records.map { it.id }.toSet()) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Export & Share CSV (Skill 10)", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("Select records to include in the CSV file (Headers include explicit units: %, lum, deg).")

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { selectedIds = records.map { it.id }.toSet() }) {
                Text("Select All")
            }
            OutlinedButton(onClick = { selectedIds = emptySet() }) {
                Text("Clear")
            }
        }

        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(records, key = { it.id }) { rec ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            selectedIds = if (rec.id in selectedIds) selectedIds - rec.id else selectedIds + rec.id
                        }
                        .padding(vertical = 4.dp)
                ) {
                    Checkbox(
                        checked = rec.id in selectedIds,
                        onCheckedChange = { checked ->
                            selectedIds = if (checked) selectedIds + rec.id else selectedIds - rec.id
                        }
                    )
                    Text("#${rec.id} - ${rec.ripenessStage} (Y: ${rec.yellowPct}%)")
                }
            }
        }

        Button(
            onClick = {
                val chosen = records.filter { it.id in selectedIds }
                CsvExporter.exportAndShare(context, chosen)
            },
            enabled = selectedIds.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().height(54.dp)
        ) {
            Icon(Icons.Default.Share, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Export & Share Selected (${selectedIds.size}) as CSV")
        }
    }
}
