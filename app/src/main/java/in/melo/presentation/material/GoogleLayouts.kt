/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.material

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import `in`.melo.sharedui.adaptive.PagesLaneMinWidth
import `in`.melo.sharedui.components.SegmentPlace
import `in`.melo.sharedui.components.segmentPlace

/*
 * The Google theme's layout rules, as plain functions so they can be tested without a screen.
 */

/** Where the tabs are drawn. */
enum class GoogleNavigation { BAR, RAIL }

val GoogleRailWidth: Dp = 80.dp

/** From this width a window holds a rail beside its pages. */
val GoogleRailMinWindow: Dp = 600.dp

/**
 * A rail on a wide window or a phone on its side ([short]), the bottom bar otherwise. With the side
 * player docked ([pane] wide) the rail appears only while the pages keep [PagesLaneMinWidth].
 */
fun googleNavigation(window: Dp, short: Boolean, pane: Dp?): GoogleNavigation = when {
    pane != null -> if (window - pane - GoogleRailWidth >= PagesLaneMinWidth) GoogleNavigation.RAIL else GoogleNavigation.BAR
    short || window >= GoogleRailMinWindow -> GoogleNavigation.RAIL
    else -> GoogleNavigation.BAR
}

/** How a page of the Google Speed Dial is laid out. */
enum class GoogleDialShape {
    /** The large tile and two square ones on top, the compact tiles under them. */
    UPRIGHT,

    /** The large and square tiles at the start, the compact ones beside them. */
    WIDE,
}

val GoogleDialWideLane: Dp = 720.dp
val GoogleDialMaxWidth: Dp = 840.dp
val GoogleDialHeroMaxHeight: Dp = 240.dp

/** [lane] is the full width the pages have, margins included. */
fun googleDialShape(lane: Dp, short: Boolean): GoogleDialShape =
    if (short || lane >= GoogleDialWideLane) GoogleDialShape.WIDE else GoogleDialShape.UPRIGHT

/** The large tile and the two square ones that lead every page. */
const val GOOGLE_DIAL_LEAD = 3

/** Rows of compact tiles for the "rows" setting: today's four rows make three here, three make two. */
fun googleDialPillRows(rows: Int): Int = (rows - 1).coerceIn(2, 3)

/** Places on a page: nine for four rows, seven for three. */
fun googleDialPageSize(rows: Int): Int = GOOGLE_DIAL_LEAD + googleDialPillRows(rows) * 2

/** Suggestions stop at this many pages; pins add as many as they need. */
const val GOOGLE_DIAL_MAX_PAGES = 4

const val GOOGLE_SLOT_BLANK = -1
const val GOOGLE_SLOT_LUCKY = -2
const val GOOGLE_SLOT_HISTORY = -3

/**
 * What is in each place of the Google Speed Dial, page after page: an entry's index, or one of the
 * GOOGLE_SLOT_ values. Entries keep their order. The dice take the first page's last place and
 * History the last page's (just before the dice on a one-page dial). A last page that would be
 * partly empty is left off with the suggestions on it, unless that would drop a pin or leave
 * nothing. A one-page dial ends where its tiles do, with no gaps before the actions.
 */
fun googleDialSlots(
    count: Int,
    lucky: Boolean,
    history: Boolean,
    rows: Int,
    isPinned: (Int) -> Boolean = { false },
): IntArray {
    val page = googleDialPageSize(rows)
    val actions = (if (lucky) 1 else 0) + (if (history) 1 else 0)
    val lastPin = (count - 1 downTo 0).firstOrNull(isPinned) ?: -1
    var items = count.coerceAtMost(maxOf(page * GOOGLE_DIAL_MAX_PAGES - actions, lastPin + 1)).coerceAtLeast(0)
    var needed = items + actions
    if (needed == 0) return IntArray(0)
    val spill = needed % page
    if (needed > page && spill != 0) {
        val trimmed = items - spill
        if (trimmed > 0 && trimmed > lastPin) {
            items = trimmed
            needed = items + actions
        }
    }
    if (needed <= page) {
        // One page: the entries, then History, then the dice, with nothing between.
        return IntArray(needed) { at ->
            when {
                at < items -> at
                history && at == items -> GOOGLE_SLOT_HISTORY
                else -> GOOGLE_SLOT_LUCKY
            }
        }
    }
    val pages = (needed + page - 1) / page
    val slots = IntArray(pages * page) { GOOGLE_SLOT_BLANK }
    if (lucky) slots[page - 1] = GOOGLE_SLOT_LUCKY
    if (history) slots[slots.lastIndex] = GOOGLE_SLOT_HISTORY
    var next = 0
    for (slot in slots.indices) {
        if (next >= items) break
        if (slots[slot] == GOOGLE_SLOT_BLANK) slots[slot] = next++
    }
    return slots
}

/**
 * Where each entry of a mixed list falls in its group of rows. [isRow] is false for a heading,
 * which has no place and ends the group above it; [startsGroup] begins a new group at a row.
 */
fun googleRowPlaces(count: Int, isRow: (Int) -> Boolean, startsGroup: (Int) -> Boolean = { false }): List<SegmentPlace?> {
    val places = arrayOfNulls<SegmentPlace>(count)
    var at = 0
    while (at < count) {
        if (!isRow(at)) { at++; continue }
        var end = at + 1
        while (end < count && isRow(end) && !startsGroup(end)) end++
        for (row in at until end) places[row] = segmentPlace(row - at, end - at)
        at = end
    }
    return places.asList()
}

/** A page of the Speed Dial: the entries in its large and square tiles, and what its compact tiles hold. */
class GoogleDialPage(val lead: List<Int>, val compact: List<Int>)

/** Splits a page's [slots]. The dice and History are always compact, and an empty place is not drawn. */
fun googleDialPage(slots: List<Int>): GoogleDialPage {
    val lead = slots.take(GOOGLE_DIAL_LEAD).takeWhile { it >= 0 }
    return GoogleDialPage(lead, slots.drop(lead.size).filter { it != GOOGLE_SLOT_BLANK })
}
