package com.vendsar.venos.navigation

/** What to do with a reconnect that removed VenOS from the accessibility list and may not have added it back. */
internal enum class InterruptedReconnect {
    /** No reconnect was interrupted. */
    None,
    /** Add VenOS back to the accessibility list, then forget the reconnect. */
    AddBack,
    /** Forget the reconnect without changing the list. */
    Forget,
    /** Keep the reconnect for a later check, because the list cannot be changed now. */
    Wait,
}

/**
 * Decides how to finish a reconnect after the process may have died between removing VenOS from the accessibility
 * list and adding it back. VenOS is only added back when it removed itself: the user has not withdrawn consent,
 * banking has not paused navigation on purpose, and VenOS is still missing from the list.
 */
internal fun interruptedReconnect(
    pending: Boolean,
    registered: Boolean,
    consent: Boolean,
    bankingPaused: Boolean,
    canWriteSettings: Boolean,
): InterruptedReconnect = when {
    !pending -> InterruptedReconnect.None
    registered || !consent || bankingPaused -> InterruptedReconnect.Forget
    !canWriteSettings -> InterruptedReconnect.Wait
    else -> InterruptedReconnect.AddBack
}
