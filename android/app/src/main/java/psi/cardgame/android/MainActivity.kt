/*
 * =================================================================================================
 *  MainActivity.kt  -  the entry point of the Android app                      Presented by: Franco
 * =================================================================================================
 *  Android starts the app here (see AndroidManifest.xml). The activity only creates the
 *  GameViewModel and shows the screens of GameScreens.kt, with light or dark colours like the phone.
 *  The rules and the AI are not copied into the app: app/build.gradle.kts compiles the folders
 *  src/psi/cardgame/engine and src/psi/cardgame/agents of the terminal version.
 * =================================================================================================
 */
package psi.cardgame.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme

class MainActivity : ComponentActivity() {
    // `by viewModels()`: Android keeps the same model alive when the phone is rotated
    private val model: GameViewModel by viewModels()

    /** Called by Android when the app opens: setContent { ... } draws CardGameApp. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val colors = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()
            MaterialTheme(colorScheme = colors) {
                CardGameApp(model)
            }
        }
    }
}
