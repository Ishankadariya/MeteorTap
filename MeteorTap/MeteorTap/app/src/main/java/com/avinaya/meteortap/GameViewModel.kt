package com.avinaya.meteortap

import androidx.lifecycle.ViewModel

/** Survives screen rotation, so the meteors, score and lives are not lost. */
class GameViewModel : ViewModel() {
    var state: GameState? = null
        private set

    /** True once the results screen has been opened for the current round. */
    var resultShown = false

    fun newGame(difficulty: Int, cheatMode: Boolean) {
        state = GameState(difficulty, cheatMode)
        resultShown = false
    }
}
