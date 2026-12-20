package com.example.fruitripenesschecker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.example.fruitripenesschecker.ui.MainAppScaffold
import com.example.fruitripenesschecker.ui.RipenessViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: RipenessViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface {
                    MainAppScaffold(viewModel = viewModel)
                }
            }
        }
    }
}
