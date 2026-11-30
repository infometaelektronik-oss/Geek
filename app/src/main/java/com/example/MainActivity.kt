package com.example

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.hardware.InputModeController
import com.example.ui.JohfBridgeApp
import com.example.ui.MainViewModel
import com.example.ui.theme.JohfBridgeTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check before UI, ViewModels, or Firebase operations
        configureAppCheck(this, intent)

        // STEP 2: Enable Edge-to-Edge and render adaptive Compose UI
        enableEdgeToEdge()
        setContent {
            JohfBridgeTheme {
                JohfBridgeApp(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshSystemDiagnostics()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (InputModeController.handleHardwareKeyEvent(event)) {
            return true
        }
        return super.dispatchKeyEvent(event)
    }
}
