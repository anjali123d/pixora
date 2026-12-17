package com.example.core.engine

data class HistoryEntry(
    val id: String = newId("h"),
    val label: String,
    val timestamp: Long = System.currentTimeMillis(),
    val snapshot: PixoraDocument
)

class HistoryManager(private val maxEntries: Int = 50) {
    private val _entries = mutableListOf<HistoryEntry>()
    var currentIndex: Int = -1
        private set

    val entries: List<HistoryEntry> get() = _entries.toList()
    val canUndo: Boolean get() = currentIndex > 0
    val canRedo: Boolean get() = currentIndex in 0 until _entries.lastIndex

    fun reset(initial: PixoraDocument, label: String = "Opened Project") {
        _entries.clear()
        _entries.add(HistoryEntry(label = label, snapshot = initial))
        currentIndex = 0
    }

    fun push(document: PixoraDocument, label: String) {
        if (currentIndex < _entries.lastIndex) {
            _entries.subList(currentIndex + 1, _entries.size).clear()
        }
        _entries.add(HistoryEntry(label = label, snapshot = document))
        if (_entries.size > maxEntries) {
            _entries.removeAt(0)
        } else {
            currentIndex++
        }
    }

    fun undo(): PixoraDocument? {
        if (!canUndo) return null
        currentIndex--
        return _entries[currentIndex].snapshot
    }

    fun redo(): PixoraDocument? {
        if (!canRedo) return null
        currentIndex++
        return _entries[currentIndex].snapshot
    }

    fun jumpTo(index: Int): PixoraDocument? {
        if (index !in _entries.indices) return null
        currentIndex = index
        return _entries[currentIndex].snapshot
    }

    fun revertToOriginal(): PixoraDocument? = jumpTo(0)
}
