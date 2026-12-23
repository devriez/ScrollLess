package com.devriez.blackwhite

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.devriez.blackwhite.ui.ScrollLessApp
import com.devriez.blackwhite.ui.theme.BlackWhiteTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            BlackWhiteTheme {
                ScrollLessApp()
            }
        }
    }
}
