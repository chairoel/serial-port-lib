package com.mascill.serialport.sample

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.mascill.serialport.sample.ui.SerialSampleScreen
import com.mascill.serialport.sample.ui.SerialSampleViewModel
import com.mascill.serialport.sample.ui.theme.SerialSampleTheme

/**
 * Launcher screen for the serial-port sample, drawn with Jetpack Compose.
 *
 * Hosts [SerialSampleScreen] and keeps [SerialSampleViewModel] across rotation.
 * The previous XML UI remains available as [ClassicMainActivity].
 */
class MainActivity : ComponentActivity() {

    private val viewModel: SerialSampleViewModel by viewModels()

    /**
     * Inflates the Compose tree and wires navigation to [ClassicMainActivity].
     *
     * @param savedInstanceState unused; form state is restored by the ViewModel
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SerialSampleTheme {
                SerialSampleScreen(
                    viewModel = viewModel,
                    onOpenClassic = {
                        viewModel.stopLoopSend()
                        viewModel.disconnect()
                        startActivity(Intent(this, ClassicMainActivity::class.java))
                    },
                )
            }
        }
    }

    /** Stops repeated send and saves the form when the screen leaves the foreground. */
    override fun onPause() {
        viewModel.stopLoopSend()
        viewModel.persistForm()
        super.onPause()
    }
}
