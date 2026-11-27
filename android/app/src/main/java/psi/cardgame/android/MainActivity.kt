/*
 * =================================================================================================
 *  MainActivity.kt  -  the entry point of the Android app                   Presented by: Franco
 * =================================================================================================
 *  WHAT IT IS
 *    Android starts the app from here (see AndroidManifest.xml). The activity only creates the
 *    GameViewModel and shows the screens of GameScreens.kt, with light or dark colours
 *    following the settings of the phone.
 *
 *  VARIABLES
 *    model        the GameViewModel. `by viewModels()` asks Android to keep the same model alive
 *                 when the phone is rotated (the activity is recreated, the model is not)
 *
 *  FUNCTIONS
 *    onCreate()   called by Android when the app opens: setContent { ... } draws CardGameApp
 *
 *  The game rules and the AI are not copied into the app: app/build.gradle.kts compiles the
 *  folders src/psi/cardgame/engine and src/psi/cardgame/agents of the terminal version.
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
    private val model: GameViewModel by viewModels()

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
