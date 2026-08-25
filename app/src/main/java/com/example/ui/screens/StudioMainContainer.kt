package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.components.StepIndicator
import com.example.ui.components.StudioHeader
import com.example.ui.theme.DarkBackground
import com.example.ui.viewmodel.AnimationStudioViewModel
import com.example.ui.viewmodel.AppScreen

@Composable
fun StudioMainContainer(
    viewModel: AnimationStudioViewModel = viewModel(),
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val savedProjects by viewModel.savedProjects.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.toastMessage) {
        uiState.toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            StudioHeader(
                currentScreen = uiState.currentScreen,
                savedProjectCount = savedProjects.size,
                onScreenChange = { viewModel.setScreen(it) },
                onResetFlow = { viewModel.resetFlow() }
            )
        },
        containerColor = DarkBackground,
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(DarkBackground)
        ) {
            if (uiState.currentScreen == AppScreen.STUDIO_FLOW) {
                // Step Indicator
                StepIndicator(
                    currentStep = uiState.currentStep,
                    onStepClick = { step -> viewModel.goToStep(step) }
                )

                // Animated step screens
                AnimatedContent(
                    targetState = uiState.currentStep,
                    transitionSpec = {
                        if (targetState > initialState) {
                            (slideInHorizontally { width -> width } + fadeIn()).togetherWith(
                                slideOutHorizontally { width -> -width } + fadeOut()
                            )
                        } else {
                            (slideInHorizontally { width -> -width } + fadeIn()).togetherWith(
                                slideOutHorizontally { width -> width } + fadeOut()
                            )
                        }
                    },
                    label = "step_transition",
                    modifier = Modifier.fillMaxSize()
                ) { step ->
                    when (step) {
                        1 -> Step1UploadScreen(
                            state = uiState,
                            sampleImages = viewModel.sampleImages,
                            onImageSelected = { uri, ctx -> viewModel.selectImageUri(uri, ctx) },
                            onSampleSelected = { sample, ctx -> viewModel.selectSampleImage(sample, ctx) },
                            onNextClicked = { viewModel.goToStep(2) }
                        )

                        2 -> Step2InstructionsScreen(
                            state = uiState,
                            onInstructionsChanged = { viewModel.updateInstructions(it) },
                            onSuggestionAppended = { viewModel.appendSuggestion(it) },
                            onStylePresetSelected = { viewModel.setStylePreset(it) },
                            onMotionPresetSelected = { viewModel.setMotionPreset(it) },
                            onDurationChanged = { viewModel.setDurationSeconds(it) },
                            onWatermarkToggled = { viewModel.setIncludeWatermark(it) },
                            onBackClicked = { viewModel.goToStep(1) },
                            onGeneratePromptClicked = { viewModel.generateVideoPrompt() }
                        )

                        3 -> Step3PromptScreen(
                            state = uiState,
                            onEditablePromptChanged = { viewModel.setEditablePrompt(it) },
                            onRegeneratePrompt = { viewModel.generateVideoPrompt() },
                            onBackClicked = { viewModel.goToStep(2) },
                            onProceedToGeneration = { viewModel.generateAnimatedVideo() }
                        )

                        4 -> Step4GenerationScreen(
                            state = uiState
                        )

                        5 -> Step5ResultScreen(
                            state = uiState,
                            onDownloadClicked = { ctx -> viewModel.exportVideo(ctx) },
                            onShareClicked = { viewModel.getShareUri() },
                            onRegenerateClicked = { viewModel.goToStep(2) },
                            onNewAnimationClicked = { viewModel.resetFlow() },
                            onViewGalleryClicked = { viewModel.setScreen(AppScreen.PROJECTS_GALLERY) }
                        )
                    }
                }
            } else {
                // Projects Gallery
                ProjectsGalleryScreen(
                    projects = savedProjects,
                    onProjectClicked = { proj, ctx -> viewModel.loadProject(proj, ctx) },
                    onDeleteProject = { proj -> viewModel.deleteProject(proj) },
                    onBackToStudio = { viewModel.setScreen(AppScreen.STUDIO_FLOW) }
                )
            }
        }
    }
}
