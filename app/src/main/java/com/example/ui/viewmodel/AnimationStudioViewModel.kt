package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.model.AnimationProject
import com.example.data.model.MotionPreset
import com.example.data.model.SampleImageItem
import com.example.data.model.StudioStylePreset
import com.example.data.model.VideoPromptData
import com.example.data.remote.GeminiPromptService
import com.example.data.repository.AnimationRepository
import com.example.engine.VideoAnimationEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

enum class AppScreen {
    STUDIO_FLOW,
    PROJECTS_GALLERY
}

data class StudioUiState(
    val currentStep: Int = 1, // 1 to 5
    val currentScreen: AppScreen = AppScreen.STUDIO_FLOW,

    // Step 1: Image Upload
    val imageUri: Uri? = null,
    val imageBitmap: Bitmap? = null,
    val imageName: String? = null,
    val imageSizeMb: Float = 0f,
    val imageValidationError: String? = null,
    val isImageLoading: Boolean = false,

    // Step 2: Instructions
    val userInstructions: String = "",
    val selectedStylePreset: StudioStylePreset = StudioStylePreset.CINEMATIC,
    val selectedMotionPreset: MotionPreset = MotionPreset.CINEMATIC_ZOOM,
    val durationSeconds: Int = 5,
    val includeWatermark: Boolean = true,

    // Step 3: Video Prompt
    val isGeneratingPrompt: Boolean = false,
    val videoPromptData: VideoPromptData? = null,
    val editablePrompt: String = "",
    val promptError: String? = null,

    // Step 4: Video Generation
    val isGeneratingVideo: Boolean = false,
    val videoProgress: Float = 0f,
    val videoProgressStatus: String = "Initializing video generator...",
    val videoError: String? = null,

    // Step 5: Result
    val generatedVideoFile: File? = null,
    val isSavedToHistory: Boolean = false,
    val exportedUri: Uri? = null,
    val toastMessage: String? = null
)

class AnimationStudioViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AnimationRepository(AppDatabase.getDatabase(application).animationDao())
    private val geminiService = GeminiPromptService()
    private val videoEngine = VideoAnimationEngine(application)

    val savedProjects: StateFlow<List<AnimationProject>> = repository.allProjects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    val sampleImages = listOf(
        SampleImageItem(
            id = "sample_city",
            title = "Cyberpunk City",
            drawableResId = R.drawable.sample_cyberpunk_city,
            defaultPrompt = "Make the neon signs flicker, rain ripples splash on the street, and camera slowly zoom in with soft anamorphic flare.",
            suggestedPreset = StudioStylePreset.CYBERPUNK
        ),
        SampleImageItem(
            id = "sample_portrait",
            title = "Anime Character",
            drawableResId = R.drawable.sample_portrait,
            defaultPrompt = "Make the character smile gently with luminous eye sparkles, soft hair breeze blowing, and ethereal glowing aura in the background.",
            suggestedPreset = StudioStylePreset.ANIME
        )
    )

    fun setScreen(screen: AppScreen) {
        _uiState.value = _uiState.value.copy(currentScreen = screen)
    }

    fun goToStep(step: Int) {
        if (step in 1..5) {
            _uiState.value = _uiState.value.copy(currentStep = step)
        }
    }

    fun selectImageUri(uri: Uri, context: Context) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isImageLoading = true, imageValidationError = null)
            try {
                val (bitmap, name, sizeMb) = loadBitmapAndMetadata(uri, context)
                if (sizeMb > 10f) {
                    _uiState.value = _uiState.value.copy(
                        isImageLoading = false,
                        imageValidationError = "File size exceeds 10MB limit (${String.format("%.1f", sizeMb)}MB). Please choose a smaller image."
                    )
                    return@launch
                }

                _uiState.value = _uiState.value.copy(
                    imageUri = uri,
                    imageBitmap = bitmap,
                    imageName = name,
                    imageSizeMb = sizeMb,
                    imageValidationError = null,
                    isImageLoading = false
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isImageLoading = false,
                    imageValidationError = "Failed to load selected image: ${e.localizedMessage}"
                )
            }
        }
    }

    fun selectSampleImage(sample: SampleImageItem, context: Context) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isImageLoading = true, imageValidationError = null)
            try {
                val bitmap = BitmapFactory.decodeResource(context.resources, sample.drawableResId)
                val tempFile = File(context.cacheDir, "sample_${sample.id}.jpg")
                FileOutputStream(tempFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
                }
                val uri = Uri.fromFile(tempFile)
                val sizeMb = tempFile.length().toFloat() / (1024f * 1024f)

                _uiState.value = _uiState.value.copy(
                    imageUri = uri,
                    imageBitmap = bitmap,
                    imageName = sample.title,
                    imageSizeMb = sizeMb,
                    imageValidationError = null,
                    isImageLoading = false,
                    userInstructions = sample.defaultPrompt,
                    selectedStylePreset = sample.suggestedPreset
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isImageLoading = false,
                    imageValidationError = "Could not load sample asset"
                )
            }
        }
    }

    fun updateInstructions(text: String) {
        _uiState.value = _uiState.value.copy(userInstructions = text)
    }

    fun appendSuggestion(suggestion: String) {
        val current = _uiState.value.userInstructions.trim()
        val updated = if (current.isBlank()) {
            suggestion
        } else if (current.endsWith(".")) {
            "$current $suggestion"
        } else {
            "$current, $suggestion"
        }
        _uiState.value = _uiState.value.copy(userInstructions = updated)
    }

    fun setStylePreset(preset: StudioStylePreset) {
        _uiState.value = _uiState.value.copy(selectedStylePreset = preset)
    }

    fun setMotionPreset(preset: MotionPreset) {
        _uiState.value = _uiState.value.copy(selectedMotionPreset = preset)
    }

    fun setDurationSeconds(duration: Int) {
        _uiState.value = _uiState.value.copy(durationSeconds = duration.coerceIn(3, 10))
    }

    fun setIncludeWatermark(include: Boolean) {
        _uiState.value = _uiState.value.copy(includeWatermark = include)
    }

    fun setEditablePrompt(prompt: String) {
        _uiState.value = _uiState.value.copy(editablePrompt = prompt)
    }

    fun generateVideoPrompt() {
        val state = _uiState.value
        if (state.imageBitmap == null) {
            _uiState.value = _uiState.value.copy(promptError = "Please select an image first")
            return
        }
        if (state.userInstructions.trim().length < 10) {
            _uiState.value = _uiState.value.copy(promptError = "Please provide at least 10 characters of animation instructions")
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isGeneratingPrompt = true,
                promptError = null,
                currentStep = 3
            )

            try {
                val result = geminiService.generateDetailedVideoPrompt(
                    bitmap = state.imageBitmap,
                    userInstructions = state.userInstructions,
                    preset = state.selectedStylePreset,
                    cameraPresetName = state.selectedMotionPreset.displayName
                )

                _uiState.value = _uiState.value.copy(
                    isGeneratingPrompt = false,
                    videoPromptData = result,
                    editablePrompt = result.fullPrompt,
                    promptError = null
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isGeneratingPrompt = false,
                    promptError = "Failed to generate prompt: ${e.localizedMessage}"
                )
            }
        }
    }

    fun generateAnimatedVideo() {
        val state = _uiState.value
        val bitmap = state.imageBitmap ?: return

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isGeneratingVideo = true,
                videoProgress = 0.05f,
                videoProgressStatus = "Starting AI Animation Engine...",
                videoError = null,
                currentStep = 4
            )

            try {
                val videoFile = videoEngine.generateAnimationVideo(
                    sourceBitmap = bitmap,
                    durationSeconds = state.durationSeconds,
                    motionPreset = state.selectedMotionPreset,
                    stylePreset = state.selectedStylePreset,
                    includeWatermark = state.includeWatermark,
                    onProgress = { progress, status ->
                        _uiState.value = _uiState.value.copy(
                            videoProgress = progress,
                            videoProgressStatus = status
                        )
                    }
                )

                _uiState.value = _uiState.value.copy(
                    isGeneratingVideo = false,
                    videoProgress = 1.0f,
                    videoProgressStatus = "Animation Rendered Successfully!",
                    generatedVideoFile = videoFile,
                    currentStep = 5,
                    isSavedToHistory = false
                )

                // Auto-save to history database
                saveCurrentProject()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isGeneratingVideo = false,
                    videoError = "Video generation failed: ${e.localizedMessage}"
                )
            }
        }
    }

    fun saveCurrentProject() {
        val state = _uiState.value
        val videoFile = state.generatedVideoFile ?: return
        val imageUri = state.imageUri ?: return

        viewModelScope.launch {
            try {
                val project = AnimationProject(
                    title = state.videoPromptData?.title ?: "AI Animation",
                    imageUri = imageUri.toString(),
                    userInstructions = state.userInstructions,
                    generatedPrompt = state.editablePrompt.ifBlank { state.videoPromptData?.fullPrompt ?: "" },
                    videoPath = videoFile.absolutePath,
                    durationSeconds = state.durationSeconds,
                    resolution = "720p HD",
                    motionStyle = state.selectedMotionPreset.displayName,
                    stylePreset = state.selectedStylePreset.displayName,
                    timestamp = System.currentTimeMillis()
                )
                repository.saveProject(project)
                _uiState.value = _uiState.value.copy(isSavedToHistory = true)
            } catch (e: Exception) {
                // Log silently
            }
        }
    }

    fun exportVideo(context: Context) {
        val file = _uiState.value.generatedVideoFile ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val uri = videoEngine.exportVideoToGallery(file)
            withContext(Dispatchers.Main) {
                if (uri != null) {
                    Toast.makeText(context, "Video downloaded to Movies/AIAnimationStudio", Toast.LENGTH_LONG).show()
                    _uiState.value = _uiState.value.copy(
                        exportedUri = uri,
                        toastMessage = "Video downloaded to device!"
                    )
                } else {
                    Toast.makeText(context, "Failed to save video to storage", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun getShareUri(): Uri? {
        val file = _uiState.value.generatedVideoFile ?: return null
        return videoEngine.getShareableUri(file)
    }

    fun loadProject(project: AnimationProject, context: Context) {
        viewModelScope.launch {
            try {
                val videoFile = File(project.videoPath)
                val imgUri = Uri.parse(project.imageUri)
                val bitmap = if (imgUri.scheme == "android.resource" || imgUri.scheme == "file" || imgUri.scheme == "content") {
                    try {
                        loadBitmapFromUri(imgUri, context)
                    } catch (e: Exception) {
                        null
                    }
                } else null

                val motionPreset = MotionPreset.entries.find { it.displayName == project.motionStyle } ?: MotionPreset.CINEMATIC_ZOOM
                val stylePreset = StudioStylePreset.entries.find { it.displayName == project.stylePreset } ?: StudioStylePreset.CINEMATIC

                _uiState.value = _uiState.value.copy(
                    currentScreen = AppScreen.STUDIO_FLOW,
                    currentStep = 5,
                    imageUri = imgUri,
                    imageBitmap = bitmap,
                    imageName = project.title,
                    userInstructions = project.userInstructions,
                    editablePrompt = project.generatedPrompt,
                    videoPromptData = VideoPromptData(
                        title = project.title,
                        fullPrompt = project.generatedPrompt
                    ),
                    selectedMotionPreset = motionPreset,
                    selectedStylePreset = stylePreset,
                    durationSeconds = project.durationSeconds,
                    generatedVideoFile = if (videoFile.exists()) videoFile else null,
                    isSavedToHistory = true
                )
            } catch (e: Exception) {
                Toast.makeText(context, "Could not load project", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun deleteProject(project: AnimationProject) {
        viewModelScope.launch {
            repository.deleteProject(project)
        }
    }

    fun resetFlow() {
        _uiState.value = StudioUiState()
    }

    fun clearToast() {
        _uiState.value = _uiState.value.copy(toastMessage = null)
    }

    private suspend fun loadBitmapAndMetadata(uri: Uri, context: Context): Triple<Bitmap, String, Float> = withContext(Dispatchers.IO) {
        var name = "Uploaded Image"
        var sizeBytes = 0L

        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIndex != -1) name = cursor.getString(nameIndex) ?: name
                if (sizeIndex != -1) sizeBytes = cursor.getLong(sizeIndex)
            }
        }

        val bitmap = loadBitmapFromUri(uri, context)
        val sizeMb = if (sizeBytes > 0) sizeBytes.toFloat() / (1024f * 1024f) else (bitmap.byteCount.toFloat() / (1024f * 1024f))
        Triple(bitmap, name, sizeMb)
    }

    private fun loadBitmapFromUri(uri: Uri, context: Context): Bitmap {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                decoder.isMutableRequired = true
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it)
            } ?: throw IllegalStateException("Cannot open input stream")
        }
    }
}
