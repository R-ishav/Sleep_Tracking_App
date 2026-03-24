package com.example.sleeptracker

import android.app.TimePickerDialog
import android.content.Context
import android.os.Bundle
import android.os.SystemClock
import android.widget.Button
import android.widget.Chronometer
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.util.Calendar

class MainActivity : AppCompatActivity() {

    private lateinit var chronometer: Chronometer
    private lateinit var btnStart: Button
    private lateinit var btnStop: Button
    private lateinit var btnReset: Button
    private lateinit var btnSettings: Button
    private lateinit var tvSleepStage: TextView
    private lateinit var tvSummary: TextView
    private lateinit var tvGoalStatus: TextView
    private lateinit var tvHistory: TextView

    private var isTracking = false
    private var targetSleepHours: Int = 0 
    private var targetSleepMinutes: Int = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        chronometer = findViewById(R.id.chronometer)
        btnStart = findViewById(R.id.btnStart)
        btnStop = findViewById(R.id.btnStop)
        btnReset = findViewById(R.id.btnReset)
        btnSettings = findViewById(R.id.btnSettings)
        tvSleepStage = findViewById(R.id.tvSleepStage)
        tvSummary = findViewById(R.id.tvSummary)
        tvGoalStatus = findViewById(R.id.tvGoalStatus)
        tvHistory = findViewById(R.id.tvHistory)

        loadGoal()
        updateSummary()
        loadHistory()

        btnStart.setOnClickListener {
            startTracking()
        }

        btnStop.setOnClickListener {
            stopTracking()
        }

        btnReset.setOnClickListener {
            resetTracking()
        }

        btnReset.setOnLongClickListener {
            clearHistory()
            true
        }

        btnSettings.setOnClickListener {
            showTimePickerDialog()
        }

        chronometer.setOnChronometerTickListener {
            val elapsedMillis = SystemClock.elapsedRealtime() - it.base
            updateSleepStage(elapsedMillis)
        }
    }

    private fun startTracking() {
        if (!isTracking) {
            chronometer.base = SystemClock.elapsedRealtime()
            chronometer.start()
            isTracking = true
            btnStart.isEnabled = false
            btnStop.isEnabled = true
            tvSleepStage.text = "Light Sleep"
        }
    }

    private fun stopTracking() {
        if (isTracking) {
            chronometer.stop()
            val elapsedMillis = SystemClock.elapsedRealtime() - chronometer.base
            isTracking = false
            btnStart.isEnabled = true
            btnStop.isEnabled = false

            saveSleepRecord(elapsedMillis)
            updateSummary()
            loadHistory()
            checkGoal(elapsedMillis)
            
            Toast.makeText(this, "Sleep record saved: ${formatTime(elapsedMillis)}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun resetTracking() {
        chronometer.stop()
        chronometer.base = SystemClock.elapsedRealtime()
        isTracking = false
        btnStart.isEnabled = true
        btnStop.isEnabled = false
        tvSleepStage.text = "Awake"
        tvGoalStatus.text = ""
    }

    private fun updateSleepStage(elapsedMillis: Long) {
        // Deep Sleep after 1.5 hours (5400000 ms)
        if (elapsedMillis >= 10000) {
            tvSleepStage.text = "Deep Sleep"
        } else {
            tvSleepStage.text = "Light Sleep"
        }
    }

    private fun showTimePickerDialog() {
        val calendar = Calendar.getInstance()
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        val minute = calendar.get(Calendar.MINUTE)

        TimePickerDialog(this, { _, selectedHour, selectedMinute ->
            targetSleepHours = selectedHour
            targetSleepMinutes = selectedMinute
            saveGoal(selectedHour, selectedMinute)
            Toast.makeText(this, "Sleep goal set to $targetSleepHours h $targetSleepMinutes m", Toast.LENGTH_SHORT).show()
        }, hour, minute, true).show()
    }

    private fun formatTime(millis: Long): String {
        val seconds = (millis / 1000) % 60
        val minutes = (millis / (1000 * 60)) % 60
        val hours = (millis / (1000 * 60 * 60))
        return "${hours}hr ${minutes}min ${seconds}sec"
    }

    private fun saveSleepRecord(durationMillis: Long) {
        val prefs = getSharedPreferences("SleepPrefs", Context.MODE_PRIVATE)
        val totalDuration = prefs.getLong("totalDuration", 0) + durationMillis
        val count = prefs.getInt("recordCount", 0) + 1
        val history = prefs.getString("history", "") ?: ""
        
        val newHistory = "Session $count: ${formatTime(durationMillis)}\n$history"
        
        prefs.edit()
            .putLong("totalDuration", totalDuration)
            .putInt("recordCount", count)
            .putString("history", newHistory)
            .commit()
    }

    private fun saveGoal(h: Int, m: Int) {
        val prefs = getSharedPreferences("SleepPrefs", Context.MODE_PRIVATE)
        prefs.edit()
            .putInt("goalH", h)
            .putInt("goalM", m)
            .apply()
    }

    private fun loadGoal() {
        val prefs = getSharedPreferences("SleepPrefs", Context.MODE_PRIVATE)
        targetSleepHours = prefs.getInt("goalH", 0)
        targetSleepMinutes = prefs.getInt("goalM", 0)
    }

    private fun updateSummary() {
        val prefs = getSharedPreferences("SleepPrefs", Context.MODE_PRIVATE)
        val totalDuration = prefs.getLong("totalDuration", 0)
        val count = prefs.getInt("recordCount", 0)

        if (count > 0) {
            val avgMillis = totalDuration / count
            tvSummary.text = "Avg. Sleep: ${formatTime(avgMillis)}"
        } else {
            tvSummary.text = "Avg. Sleep: 0hr 0min 0sec"
        }
    }

    private fun loadHistory() {
        val prefs = getSharedPreferences("SleepPrefs", Context.MODE_PRIVATE)
        val history = prefs.getString("history", "") ?: ""
        tvHistory.text = "History:\n$history"
    }

    private fun clearHistory() {
        val prefs = getSharedPreferences("SleepPrefs", Context.MODE_PRIVATE)
        prefs.edit().clear().apply()
        targetSleepHours = 0
        targetSleepMinutes = 0
        updateSummary()
        loadHistory()
        Toast.makeText(this, "History and Goals cleared", Toast.LENGTH_SHORT).show()
    }

    private fun checkGoal(elapsedMillis: Long) {
        val goalMillis = (targetSleepHours * 3600000L) + (targetSleepMinutes * 60000L)
        if (goalMillis > 0) {
            val diff = elapsedMillis - goalMillis
            val diffText = formatTime(Math.abs(diff))
            
            if (diff >= 0) {
                tvGoalStatus.text = "Goal met! You slept $diffText more than your goal."
            } else {
                tvGoalStatus.text = "You slept $diffText less than your goal."
            }
        } else {
            tvGoalStatus.text = ""
        }
    }
}