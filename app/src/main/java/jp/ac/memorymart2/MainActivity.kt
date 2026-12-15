package jp.ac.memorymart2

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import jp.ac.memorymart2.ui.*
import jp.ac.memorymart2.ui.theme.MemoryMartTheme

class MainActivity : ComponentActivity() {
    private val model by viewModels<MartModel> {
        viewModelFactory { initializer { MartModel((application as MartApplication).container.repo) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT,android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT,android.graphics.Color.TRANSPARENT)
        )
        setContent { MemoryMartTheme { Store(model) } }
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        model.touch()
    }
}
