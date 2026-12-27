package com.urifridland.crossfitter

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.urifridland.crossfitter.ui.CrossfitterTheme
import com.urifridland.crossfitter.ui.RootView

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) openPrompt(intent)
        setContent { CrossfitterTheme { RootView(appModel) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openPrompt(intent)
    }

    override fun onStart() {
        super.onStart()
        appModel.opened()
    }

    private fun openPrompt(intent: Intent) {
        intent.getStringExtra(PROMPT)?.let(appModel::openPrompt)
    }

    companion object {
        const val PROMPT = "prompt"
    }
}
