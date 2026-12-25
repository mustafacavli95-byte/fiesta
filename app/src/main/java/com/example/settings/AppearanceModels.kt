package com.example.settings

data class AppearanceSettings(
    val cardOpacity: Float = DEFAULT_CARD_OPACITY,
    val barOpacity: Float = DEFAULT_BAR_OPACITY,
    val backgroundDim: Float = DEFAULT_BG_DIM,
    val nightMode: Boolean = false,
    val keepScreenOn: Boolean = true,
    val backgroundPhotoPath: String? = null
) {
    companion object {
        const val DEFAULT_CARD_OPACITY = 0.78f
        const val DEFAULT_BAR_OPACITY = 0.85f
        const val DEFAULT_BG_DIM = 0.45f
    }
}
