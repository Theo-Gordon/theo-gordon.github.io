package com.theogordon.commutenow

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.theogordon.commutenow.ui.CommuteScreen
import com.theogordon.commutenow.ui.CommuteViewModel
import com.theogordon.commutenow.ui.theme.CommuteNowTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CommuteNowTheme {
                val viewModel: CommuteViewModel = viewModel(factory = CommuteViewModel.Factory)
                CommuteScreen(viewModel)
            }
        }
    }
}
