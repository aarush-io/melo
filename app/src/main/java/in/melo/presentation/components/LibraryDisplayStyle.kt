package `in`.melo.presentation.components

/**
 * Ten library presentation styles, ordered from compact lists to large grids.
 * The index is used for progressive pinch-to-zoom navigation.
 */
enum class LibraryDisplayStyle(
    val index: Int,
    val isGrid: Boolean,
    val columns: Int,
) {
    LIST_COMPACT(0, false, 1),
    LIST_DENSE(1, false, 1),
    LIST_STANDARD(2, false, 1),
    LIST_LARGE(3, false, 1),
    LIST_EXTRA_LARGE(4, false, 1),
    LIST_COVER(5, false, 1),
    GRID_FOUR(6, true, 4),
    GRID_THREE(7, true, 3),
    GRID_TWO(8, true, 2),
    GRID_ONE(9, true, 1);

    companion object {
        fun fromIndex(index: Int): LibraryDisplayStyle =
            entries.firstOrNull { it.index == index } ?: LIST_STANDARD
    }

    fun next(): LibraryDisplayStyle = fromIndex((index + 1).coerceAtMost(9))
    fun previous(): LibraryDisplayStyle = fromIndex((index - 1).coerceAtLeast(0))
}
