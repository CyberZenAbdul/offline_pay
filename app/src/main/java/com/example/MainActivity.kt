package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.ui.navigation.OfflinePayNavHost
import com.example.ui.theme.OfflinePayTheme
import com.example.ui.viewmodel.OfflinePayViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: OfflinePayViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OfflinePayTheme {
                OfflinePayNavHost(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshDeviceState()
        viewModel.scanInboxForConfirmation()
    }
}
