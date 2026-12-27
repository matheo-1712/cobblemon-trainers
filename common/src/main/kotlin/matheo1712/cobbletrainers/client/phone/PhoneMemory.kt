package matheo1712.cobbletrainers.client.phone

import matheo1712.cobbletrainers.phone.PhoneFilter

/**
 * Where the player left the phone, so that it opens there again. Kept for one world only: the
 * next has its own trainers.
 */
internal object PhoneMemory {

    /** The pack on show, null for all of them. */
    var pack: String? = null
    var filter = PhoneFilter.ALL
    var query = ""
    var scroll = 0

    /** The last trainer looked at, outlined in the roster. */
    var trainer: String? = null

    /** Whether the phone was put away on that trainer's own page. */
    var onTrainer = false
    var onLeagues = false

    fun clear() {
        pack = null
        filter = PhoneFilter.ALL
        query = ""
        scroll = 0
        trainer = null
        onTrainer = false
        onLeagues = false
    }
}
