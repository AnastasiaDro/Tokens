package navigation

import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
/** Completion belongs to one opening, including when a new entry has the same route. */
fun NavController.popEntryIfCurrent(entry: NavBackStackEntry): Boolean =
    isCurrentEntry(entry.id) && popBackStack()

internal fun NavController.isCurrentEntry(entryId: String): Boolean =
    currentBackStackEntry?.id == entryId
