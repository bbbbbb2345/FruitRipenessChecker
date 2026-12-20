package com.example.fruitripenesschecker.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "scan_records")
data class ScanRecord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val timestamp: Long,
    val imagePath: String,
    val ripenessStage: String,
    val greenPct: Double,
    val yellowPct: Double,
    val brownPct: Double,
    val calibrationFactor: Double,
    val refBrightnessUnit: Double,
    val latitude: Double?,
    val longitude: Double?,
    val note: String = ""
)
