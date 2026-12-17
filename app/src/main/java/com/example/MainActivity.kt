package com.example

import android.os.Bundle
import android.os.Build
import android.view.Surface
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import com.example.input.TiltController
import com.example.ui.CandyRushApp
import com.example.ui.GameViewModel
import com.example.ui.theme.CandyRushTheme

class MainActivity : ComponentActivity() {
    private val viewModel: GameViewModel by viewModels()

    private enum class ImagePickPurpose { ALBEDO, ROUGHNESS, IMAGE_TO_3D }
    private var tilt: TiltController? = null
    private var pickPurpose = ImagePickPurpose.ALBEDO

    private fun currentDisplayRotation(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display?.rotation ?: Surface.ROTATION_0
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.rotation
        }

    private val pickMediaLauncher = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            when (pickPurpose) {
                ImagePickPurpose.ALBEDO -> viewModel.loadMakerImage(uri, isAlbedo = true)
                ImagePickPurpose.ROUGHNESS -> viewModel.loadMakerImage(uri, isAlbedo = false)
                ImagePickPurpose.IMAGE_TO_3D -> viewModel.loadImageFor3DCharacter(uri)
            }
        }
    }

    private val pickModelLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            viewModel.loadCustom3DModel(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tilt = TiltController(this, currentDisplayRotation()) { viewModel.engine.onTilt(it) }
        enableEdgeToEdge()
        setContent {
            CandyRushTheme {
                CandyRushApp(
                    viewModel = viewModel,
                    onPickAlbedoImage = {
                        pickPurpose = ImagePickPurpose.ALBEDO
                        pickMediaLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onPickRoughnessImage = {
                        pickPurpose = ImagePickPurpose.ROUGHNESS
                        pickMediaLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onPickImageTo3D = {
                        pickPurpose = ImagePickPurpose.IMAGE_TO_3D
                        pickMediaLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onPick3DModel = {
                        pickModelLauncher.launch(arrayOf("*/*"))
                    }
                )
            }
        }
    }

    override fun onPause() {
        tilt?.stop()
        viewModel.pauseIfPlaying()
        viewModel.setAppVisible(false)
        super.onPause()
    }

    override fun onResume() {
        tilt?.start()
        super.onResume()
        viewModel.setAppVisible(true)
    }
}
