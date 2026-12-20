package com.example.fruitripenesschecker.ui

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chaquo.python.Python
import com.example.fruitripenesschecker.data.AppDatabase
import com.example.fruitripenesschecker.data.ScanRecord
import com.example.fruitripenesschecker.utils.LocationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

data class AnalysisResultUi(
    val stage: String,
    val greenPct: Double,
    val yellowPct: Double,
    val brownPct: Double,
    val calibrationFactor: Double,
    val measuredRef: Double,
    val pixelCount: Int
)

class RipenessViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = AppDatabase.getDatabase(application).scanDao()

    val records: StateFlow<List<ScanRecord>> = dao.getAllRecords()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    var currentImagePath by mutableStateOf<String?>(null)
        private set

    var refBrightnessInput by mutableStateOf("240")
        private set

    var noteInput by mutableStateOf("")
        private set

    var includeLocation by mutableStateOf(true)
        private set

    var isAnalyzing by mutableStateOf(false)
        private set

    var analysisResult by mutableStateOf<AnalysisResultUi?>(null)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    var statusMessage by mutableStateOf<String?>(null)
        private set

    var testReport by mutableStateOf<String?>(null)
        private set

    // Skill 6: Invalidate old results whenever image or calibration input changes
    fun onImageSelected(newPath: String) {
        currentImagePath = newPath
        analysisResult = null
        errorMessage = null
        statusMessage = null
    }

    fun copyUriToInternalStorage(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val context = getApplication<Application>()
                val inputStream = context.contentResolver.openInputStream(uri) ?: return@launch
                val destFile = File(context.filesDir, "banana_${System.currentTimeMillis()}.jpg")
                FileOutputStream(destFile).use { out ->
                    inputStream.copyTo(out)
                }
                withContext(Dispatchers.Main) {
                    onImageSelected(destFile.absolutePath)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    errorMessage = "Failed to load selected image: ${e.message}"
                }
            }
        }
    }

    fun onRefBrightnessChanged(newValue: String) {
        refBrightnessInput = newValue
        // Invalidate previous result when input changes (Skill 6)
        analysisResult = null
        errorMessage = null
        statusMessage = null
    }

    fun onNoteChanged(newNote: String) {
        noteInput = newNote
    }

    fun onIncludeLocationChanged(enabled: Boolean) {
        includeLocation = enabled
    }

    fun runAnalysis() {
        val path = currentImagePath
        if (path.isNullOrBlank()) {
            errorMessage = "Please capture or pick a banana photo first."
            return
        }

        val refVal = refBrightnessInput.toDoubleOrNull()
        if (refVal == null || refVal < 50.0 || refVal > 255.0) {
            errorMessage = "Enter a valid white-reference brightness between 50 and 255."
            analysisResult = null
            return
        }

        isAnalyzing = true
        errorMessage = null
        statusMessage = null

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val py = Python.getInstance()
                val module = py.getModule("ripeness_analyzer")
                val jsonStr = module.callAttr("analyze_banana", path, refVal).toString()
                val obj = JSONObject(jsonStr)

                withContext(Dispatchers.Main) {
                    isAnalyzing = false
                    if (obj.optBoolean("success", false)) {
                        analysisResult = AnalysisResultUi(
                            stage = obj.getString("stage"),
                            greenPct = obj.getDouble("green_pct"),
                            yellowPct = obj.getDouble("yellow_pct"),
                            brownPct = obj.getDouble("brown_pct"),
                            calibrationFactor = obj.getDouble("calibration_factor"),
                            measuredRef = obj.getDouble("measured_ref"),
                            pixelCount = obj.getInt("pixel_count")
                        )
                    } else {
                        analysisResult = null
                        errorMessage = obj.optString("error", "Unknown analysis error")
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    isAnalyzing = false
                    analysisResult = null
                    errorMessage = "Python execution error: ${e.message}"
                }
            }
        }
    }

    fun saveCurrentResult() {
        val res = analysisResult ?: return
        val path = currentImagePath ?: return
        val refVal = refBrightnessInput.toDoubleOrNull() ?: 240.0

        viewModelScope.launch(Dispatchers.IO) {
            val context = getApplication<Application>()
            // Skill 8: Never invent coordinates if location is disabled or unavailable
            val coords: Pair<Double, Double>? = if (includeLocation) {
                LocationHelper.getCurrentCoordinates(context)
            } else {
                null
            }

            val record = ScanRecord(
                timestamp = System.currentTimeMillis(),
                imagePath = path,
                ripenessStage = res.stage,
                greenPct = res.greenPct,
                yellowPct = res.yellowPct,
                brownPct = res.brownPct,
                calibrationFactor = res.calibrationFactor,
                refBrightnessUnit = refVal,
                latitude = coords?.first,
                longitude = coords?.second,
                note = noteInput.trim()
            )
            dao.insertRecord(record)

            withContext(Dispatchers.Main) {
                statusMessage = if (coords != null) {
                    "Saved with GPS (${String.format("%.4f", coords.first)}, ${String.format("%.4f", coords.second)})"
                } else {
                    "Saved (Location unavailable / not attached)"
                }
            }
        }
    }

    fun deleteRecord(record: ScanRecord) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deleteRecord(record)
        }
    }

    fun runPythonTests() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val py = Python.getInstance()
                val module = py.getModule("ripeness_analyzer")
                val res = JSONObject(module.callAttr("run_automated_tests").toString())
                val passed = res.getInt("passed")
                val total = res.getInt("total")
                val arr = res.getJSONArray("details")
                val sb = StringBuilder("Passed $passed / $total tests:\n")
                for (i in 0 until arr.length()) {
                    sb.appendLine("• ${arr.getString(i)}")
                }
                withContext(Dispatchers.Main) {
                    testReport = sb.toString()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    testReport = "Test error: ${e.message}"
                }
            }
        }
    }
}
