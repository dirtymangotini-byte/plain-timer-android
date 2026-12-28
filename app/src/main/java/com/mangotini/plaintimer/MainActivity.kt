package com.mangotini.plaintimer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mangotini.plaintimer.ui.PlainTimerRoot
import com.mangotini.plaintimer.ui.theme.PlainTimerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PlainTimerTheme {
                val viewModel: MainViewModel = viewModel()
                PlainTimerRoot(viewModel)
            }
        }
    }
}
