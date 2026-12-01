package com.sebas.musicplayer.ui

import android.os.Bundle
import com.sebas.musicplayer.MusicApp
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        (application as MusicApp).container.startPlayTracking()
        setContent { MusicPlayerApp() }
    }
}
