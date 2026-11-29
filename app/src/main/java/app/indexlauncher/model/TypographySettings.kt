package app.indexlauncher.model

/** A single profile for all launcher-owned text. Optical size is a design axis, not text size. */
data class TypographySettings(
    val baseWeight: Int = 400,
    val roundness: Int = 50,
    val automaticOpticalSize: Boolean = true,
    val opticalSize: Int = 14,
) {
    init {
        require(baseWeight in MIN_WEIGHT..MAX_WEIGHT)
        require(roundness in MIN_ROUNDNESS..MAX_ROUNDNESS)
        require(opticalSize in MIN_OPTICAL_SIZE..MAX_OPTICAL_SIZE)
    }

    /** Keep the existing Material hierarchy while shifting the base weight. */
    fun weightFor(semanticWeight: Int): Int =
        (baseWeight + semanticWeight - 400).coerceIn(MIN_WEIGHT, MAX_WEIGHT)

    fun opticalSizeFor(renderedSize: Float): Float =
        if (automaticOpticalSize) renderedSize.coerceIn(MIN_OPTICAL_SIZE.toFloat(), MAX_OPTICAL_SIZE.toFloat())
        else opticalSize.toFloat()

    companion object {
        const val MIN_WEIGHT = 100
        const val MAX_WEIGHT = 900
        const val MIN_ROUNDNESS = 0
        const val MAX_ROUNDNESS = 100
        const val MIN_OPTICAL_SIZE = 9
        const val MAX_OPTICAL_SIZE = 32
        val Default = TypographySettings()

        fun fromValues(weight: Int, roundness: Int, automatic: Boolean, opticalSize: Int) = TypographySettings(
            baseWeight = weight.coerceIn(MIN_WEIGHT, MAX_WEIGHT),
            roundness = roundness.coerceIn(MIN_ROUNDNESS, MAX_ROUNDNESS),
            automaticOpticalSize = automatic,
            opticalSize = opticalSize.coerceIn(MIN_OPTICAL_SIZE, MAX_OPTICAL_SIZE),
        )
    }
}
