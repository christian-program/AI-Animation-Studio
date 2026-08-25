package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "animation_projects")
data class AnimationProject(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val imageUri: String,
    val userInstructions: String,
    val generatedPrompt: String,
    val videoPath: String,
    val durationSeconds: Int = 5,
    val resolution: String = "1080p",
    val motionStyle: String = "Cinematic Zoom & Pan",
    val stylePreset: String = "Cinematic Realism",
    val timestamp: Long = System.currentTimeMillis(),
    val isFavorite: Boolean = false
)

data class VideoPromptData(
    val title: String = "Cinematic Animation",
    val subjectAnalysis: String = "Central subject with dynamic focus",
    val cameraMovement: String = "Slow cinematic push-in with subtle pan",
    val lightingStyle: String = "Volumetric rim lighting and soft ambient fill",
    val motionDynamics: String = "Natural secondary motion with fluid easing",
    val environmentDynamics: String = "Atmospheric micro-particles and subtle light rays",
    val moodAndTone: String = "Dreamy, high aesthetic quality, evocative",
    val frameComposition: String = "Centered rule-of-thirds, 4k ultra-detailed, 60fps fluid motion",
    val fullPrompt: String = "",
    val technicalTags: List<String> = listOf(
        "4K UHD", "60 FPS", "Volumetric Light", "H.264 MP4", "Photorealistic"
    )
)

enum class MotionPreset(
    val displayName: String,
    val iconName: String,
    val description: String
) {
    CINEMATIC_ZOOM("Cinematic Zoom", "zoom_in", "Smooth camera push-in with soft focus falloff"),
    PARALLAX_3D("3D Parallax", "layers", "Multi-plane depth shift and perspective tilt"),
    PAN_HORIZONTAL("Dynamic Pan", "pan_tool", "Horizontal tracking camera with motion blur"),
    BREATHING_LIFE("Living Portrait", "favorite", "Subtle breathing, eye glint, and ambient breeze"),
    PARTICLE_MAGIC("Particle Glow", "auto_awesome", "Floating embers, ethereal dust motes and aura"),
    NEON_PULSE("Cyber Neon Pulse", "bolt", "Vibrant pulsing lights and futuristic glow")
}

enum class StudioStylePreset(
    val id: String,
    val displayName: String,
    val tag: String,
    val promptModifier: String
) {
    CINEMATIC("cinematic", "Cinematic", "Film 35mm", "Shot on 35mm anamorphic lens, shallow depth of field, dramatic cinematic color grade, volumetric lighting"),
    ANIME("anime", "Anime Flow", "Makoto Shinkai style", "Vibrant anime art style, glowing ethereal clouds, dynamic wind flow, cel-shaded highlights"),
    CYBERPUNK("cyberpunk", "Cyberpunk", "Neon Sci-Fi", "Futuristic neon lighting, holographic chromatic aberration, dark atmospheric rain reflections"),
    FANTASY("fantasy", "Ethereal Fantasy", "Magic Realism", "Bioluminescent glows, enchanted floating sparkles, mystical soft golden hour ambiance"),
    REALISTIC("realistic", "Hyper-Realistic", "Ultra HD", "8K photorealistic texture fidelity, ray-traced natural lighting, true-to-life physics")
}

data class SampleImageItem(
    val id: String,
    val title: String,
    val drawableResId: Int,
    val defaultPrompt: String,
    val suggestedPreset: StudioStylePreset
)
