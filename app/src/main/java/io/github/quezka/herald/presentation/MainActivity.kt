package io.github.quezka.herald.presentation

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import io.github.quezka.herald.domain.CallTarget
import io.github.quezka.herald.domain.ResolvedCall
import io.github.quezka.herald.presentation.entry.IncomingRequest
import io.github.quezka.herald.presentation.ui.HeraldTheme
import io.github.quezka.herald.presentation.ui.MainViewModel
import io.github.quezka.herald.presentation.ui.Root

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()
    private val missing = mutableStateOf(false)
    private val permissions = ActivityResultContracts.RequestMultiplePermissions()
    private val ask = registerForActivityResult(permissions) { refreshPermissions() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        refreshPermissions()
        setContent {
            HeraldTheme { Root(vm, missing.value) { ask.launch(NEEDED) } }
        }
        if (savedInstanceState == null) handle(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    override fun onResume() {
        super.onResume()
        refreshPermissions()
        vm.refreshSpeech()
    }

    private fun refreshPermissions() {
        missing.value = NEEDED.any { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
    }

    private fun handle(intent: Intent?) {
        when (val r = IncomingRequest.from(intent)) {
            is IncomingRequest.Submit -> vm.submit(r.request)
            is IncomingRequest.Confirm -> vm.askConfirm(ResolvedCall(CallTarget(r.name, r.number, r.label), r.goal))
            is IncomingRequest.ShowRecord -> vm.openRecord.value = r.id
            IncomingRequest.None -> Unit
        }
    }

    companion object {
        val NEEDED: Array<String> = buildList {
            add(Manifest.permission.CALL_PHONE)
            add(Manifest.permission.RECORD_AUDIO)
            add(Manifest.permission.READ_CONTACTS)
            add(Manifest.permission.READ_PHONE_STATE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) add(Manifest.permission.ANSWER_PHONE_CALLS)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
        }.toTypedArray()
    }
}
