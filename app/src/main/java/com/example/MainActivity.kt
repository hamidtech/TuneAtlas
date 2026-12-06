package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.tuneatlas.TuneAtlasApplication
import com.example.tuneatlas.ui.TuneAtlasApp
import com.example.tuneatlas.ui.viewmodel.TuneAtlasViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: TuneAtlasViewModel by viewModels {
        val container = (application as TuneAtlasApplication).container
        TuneAtlasViewModel.Factory(
            repository = container.repository,
            playbackController = container.playbackController
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TuneAtlasApp(viewModel = viewModel)
        }
    }
}
