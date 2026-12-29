package com.codepotro.borno.feature.ime.ui.toolbar

/** Where an icon dragged from the drawer lands on the toolbar, from the finger's x position. */
internal object ToolbarDrop {
    /** Insert position: after every icon whose centre is left of the finger. */
    fun insertIndex(centersX: List<Float>, fingerX: Float): Int = centersX.count { it < fingerX }

    /** The icon closest to the finger, used when the toolbar is full; -1 when there is none. */
    fun nearestIndex(centersX: List<Float>, fingerX: Float): Int =
        centersX.indices.minByOrNull { kotlin.math.abs(centersX[it] - fingerX) } ?: -1
}
