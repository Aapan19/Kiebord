package com.codepotro.borno.feature.ime.ui

import com.codepotro.borno.common.model.KeyRow
import com.codepotro.borno.common.model.KeyType

/** Cuts each key row into a left and a right half for two-thumb typing on wide screens. */
internal object SplitKeyboard {
    /** Smallest width, in key units, that half of a split space bar may get. */
    private const val MIN_SPACE_HALF = 1f

    /** A space bar lying across the middle becomes two space bars, one for each thumb. */
    fun splitSpace(row: KeyRow): KeyRow {
        val middle = middleOf(row)
        var start = row.startPaddingWeight
        row.keys.forEachIndexed { i, key ->
            val end = start + key.widthWeight
            if (key.type == KeyType.SPACE && start < middle && end > middle) {
                val left = middle - start
                val right = end - middle
                if (left < MIN_SPACE_HALF || right < MIN_SPACE_HALF) return row
                val keys = row.keys.toMutableList()
                keys[i] = key.copy(widthWeight = left)
                keys.add(i + 1, key.copy(widthWeight = right))
                return row.copy(keys = keys)
            }
            start = end
        }
        return row
    }

    /** Index of the first key of the right half: the gap goes in front of it. */
    fun gapIndex(row: KeyRow): Int {
        val middle = middleOf(row)
        var start = row.startPaddingWeight
        row.keys.forEachIndexed { i, key ->
            // A key centred exactly on the middle stays with the left half.
            if (start + key.widthWeight / 2f > middle + 0.001f) return i
            start += key.widthWeight
        }
        return row.keys.size
    }

    private fun middleOf(row: KeyRow): Float =
        (row.startPaddingWeight + row.endPaddingWeight + row.keys.sumOf { it.widthWeight.toDouble() }.toFloat()) / 2f
}
