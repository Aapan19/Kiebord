package com.codepotro.borno.feature.ime.translit

/**
 * Which language the বর্ণ ফোনেটিক layout types by default when multilingual typing is on.
 * It changes only when the user picks a suggestion.
 */
class MultilingualState {
    var isEnglish: Boolean = false
        private set

    fun onSuggestionPicked(word: String, isEnglishCandidate: Boolean) {
        if (isEnglishCandidate) {
            isEnglish = true
        } else if (word.any { it in '\u0980'..'\u09FF' }) {
            isEnglish = false
        }
    }

    fun reset() {
        isEnglish = false
    }
}
