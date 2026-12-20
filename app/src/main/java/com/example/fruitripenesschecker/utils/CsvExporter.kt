package com.example.fruitripenesschecker.utils

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.fruitripenesschecker.data.ScanRecord
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

object CsvExporter {
    fun exportAndShare(context: Context, records: List<ScanRecord>) {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val sb = StringBuilder()
        // Clear headers with explicit units (Skill 10)
        sb.appendLine("Record_ID,Timestamp_Local,Ripeness_Stage,Green_Pct(%),Yellow_Pct(%),Brown_Pct(%),Ref_Brightness(0-255_lum),Calibration_Factor,Latitude(deg),Longitude(deg),Note")

        for (r in records) {
            val dateStr = sdf.format(Date(r.timestamp))
            val latStr = r.latitude?.toString() ?: "Unavailable"
            val lonStr = r.longitude?.toString() ?: "Unavailable"
            val cleanNote = r.note.replace(",", ";").replace("\n", " ")
            sb.appendLine("${r.id},\"$dateStr\",\"${r.ripenessStage}\",${r.greenPct},${r.yellowPct},${r.brownPct},${r.refBrightnessUnit},${r.calibrationFactor},$latStr,$lonStr,\"$cleanNote\"")
        }

        val csvFile = File(context.cacheDir, "fruit_ripeness_records_${System.currentTimeMillis()}.csv")
        csvFile.writeText(sb.toString())

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            csvFile
        )

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Fruit Ripeness Scan Records (CSV)")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        context.startActivity(Intent.createChooser(shareIntent, "Export & Share CSV"))
    }
}
