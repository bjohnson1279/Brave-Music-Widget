package com.bravemusicwidget

/**
 * Chooses which of Brave's tabs to show. Each tab has its own media session, and one the user has
 * left can still claim to be playing, so "playing" alone is not enough: the newest track wins.
 */
class SessionPicker {
    data class Session(val key: Any, val title: String?, val isPlaying: Boolean)

    private class Track(val title: String, val order: Int)

    private val tracks = mutableMapOf<Any, Track>()
    private var counter = 0
    private var shown: Any? = null

    /** The tab the user paused from the widget, and the tabs that claimed to be playing then. */
    private var held: Any? = null
    private var playingWhenHeld: Set<Any>? = null

    /** Call before pausing [key], so that the widget stays on it and can resume it. */
    @Synchronized
    fun pausedByUser(key: Any) {
        held = key
        playingWhenHeld = null
    }

    /** [sessions] is in Android's order, which decides when there is no history. */
    @Synchronized
    fun pick(sessions: List<Session>): Any? {
        val keys = sessions.map { it.key }.toSet()
        tracks.keys.retainAll(keys)

        var newTrack = false
        for (session in sessions.asReversed()) {
            val title = session.title ?: continue
            if (!session.isPlaying || tracks[session.key]?.title == title) continue
            tracks[session.key] = Track(title, ++counter)
            newTrack = true
        }

        val playing = sessions.filter { it.isPlaying }.map { it.key }
        updateHold(keys, playing.toSet(), newTrack)
        shown = held
            ?: playing.maxByOrNull { tracks[it]?.order ?: 0 }
            ?: shown?.takeIf { it in keys }
            ?: sessions.firstOrNull()?.key
        return shown
    }

    /** The hold ends when the tab closes, or another tab starts playing or changes track. */
    private fun updateHold(keys: Set<Any>, playing: Set<Any>, newTrack: Boolean) {
        val current = held ?: return
        val others = playing - current
        val known = playingWhenHeld ?: others
        if (current !in keys || newTrack || !known.containsAll(others)) held = null
        else playingWhenHeld = known intersect others
    }
}
