package jatx.megafon.subscriptions.disabler

import android.Manifest
import android.content.Context
import android.content.Context.MODE_PRIVATE
import android.content.pm.PackageManager
import android.os.Bundle
import android.telephony.SmsManager
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import jatx.megafon.subscriptions.disabler.ui.theme.MegafonSubscriptionsDisablerTheme
import java.util.Date
import java.util.concurrent.TimeUnit

const val minutesKey = "MINUTES"
const val lastTimeKey = "LAST_TIME"

class MainActivity : ComponentActivity() {
    private val minutes = mutableIntStateOf(5)
    private val lastTime = mutableLongStateOf(System.currentTimeMillis())

    val sp by lazy {
        getSharedPreferences("my_prefs", MODE_PRIVATE)
    }

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission() // For multiple permissions, use RequestMultiplePermissions()
    ) { isGranted: Boolean ->
        if (isGranted) {
            // Permission granted. You can now send the SMS.
            scheduleTask()
        } else {
            // Permission denied. Explain to user that the feature won't work.
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MegafonSubscriptionsDisablerTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    MainScreen(
                        onButtonClick = ::onClickSendSms,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        minutes = minutes,
                        lastTime = lastTime
                    )
                }
            }
        }
        // интервал по умолчанию - 10 суток:
        minutes.intValue = sp.getInt(minutesKey, 14400)
        lastTime.longValue = sp.getLong(lastTimeKey, System.currentTimeMillis())
    }

    private fun onClickSendSms() {
        when {
            ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED -> {
                // Permission is already granted.
                scheduleTask()
            }
            ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.SEND_SMS) -> {
                // Show an educational UI to the user explaining why you need this permission.
                // After they acknowledge, call requestPermissionLauncher.launch(Manifest.permission.SEND_SMS)
            }
            else -> {
                // Request the permission. The launcher handles the result.
                requestPermissionLauncher.launch(Manifest.permission.SEND_SMS)
            }
        }
    }

    private fun scheduleTask() {
//        sendSms()
        scheduleTaskWithWorkManager()
    }

    private fun scheduleTaskWithWorkManager() {
        val constraints = Constraints.Builder().build()
        val smsWorkRequest =
            PeriodicWorkRequestBuilder<SMSWorker>(
                minutes.intValue.toLong(), TimeUnit.MINUTES, // repeatInterval - интервал
                5, TimeUnit.MINUTES  // flexInterval - окно для выполнения
            )
//                 ignored:
//                .setInitialDelay(5, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
        WorkManager
            .getInstance(applicationContext)
            .enqueueUniquePeriodicWork(
                "megafon_sms_work",
                ExistingPeriodicWorkPolicy.REPLACE,  // Cancels existing and adds new
                smsWorkRequest
            )
        Log.e("schedule", "fuck")
        val time = System.currentTimeMillis()
        lastTime.longValue = time
        sp.edit {
            putInt(minutesKey, minutes.intValue)
            putLong(lastTimeKey, time)
            commit()
        }
    }
}

class SMSWorker(
    private val appContext: Context,
    workerParams: WorkerParameters
):
    Worker(appContext, workerParams) {
    override fun doWork(): Result {
        Log.e("worker", "fuck")

        val sp = appContext.getSharedPreferences("my_prefs", MODE_PRIVATE)
        sp.edit {
            putLong(lastTimeKey, System.currentTimeMillis())
            commit()
        }

        sendSms()

        return Result.success()
    }
}

private fun sendSms() {
    val smsManager: SmsManager = SmsManager.getDefault()
    val phoneNumber = "5151"
    val messages = listOf(
        "УСТЗАПРЕТ1",
        "НЕТКЛИК1",
        "УСТПБК1",
        "УСТЗАПРЕТСП",
        "УСТЗАПРЕТВП"
    )
    for (msg in messages) {
        smsManager.sendTextMessage(phoneNumber, null, msg, null, null)
        Log.e("sent", msg)
    }
}

@Composable
fun MainScreen(onButtonClick: () -> Unit, modifier: Modifier = Modifier, minutes: MutableIntState, lastTime: MutableLongState) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        TextField(
            value = minutes.intValue.toString(),
            onValueChange = { minutes.intValue = it.toIntOrNull() ?: 0 },
            label = { Text("Интервал в минутах") },
            keyboardOptions = KeyboardOptions.Default.copy(keyboardType = KeyboardType.Number),
        )
        Button(
            onClick = onButtonClick
        ) {
            Text("Запретить подписки")
        }
        val date = Date()
        date.time = lastTime.longValue
        Text(text = date.toLocaleString())
    }
}


