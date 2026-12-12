package kolmachikhin.alexander.epictodolist.storage.hero

import kolmachikhin.alexander.epictodolist.R
import kolmachikhin.alexander.epictodolist.ui.MainActivity

object EarsStorage {

    fun getList(gender: Int): ArrayList<Int> {
        val l = ArrayList<Int>()
        for (i in 0 until SIZE) l.add(EarsStorage[gender, i])
        return l
    }

    const val SIZE = 3

    @Suppress("CyclomaticComplexMethod")
    operator fun get(
        gender: Int,
        id: Int,
    ): Int = when (gender) {
        0 -> when (id) {
            0 -> R.drawable.man_ears_0
            1 -> R.drawable.man_ears_1
            2 -> R.drawable.man_ears_2
            else -> R.drawable.man_ears_0
        }

        1 -> when (id) {
            0 -> R.drawable.woman_ears_0
            1 -> R.drawable.woman_ears_1
            2 -> R.drawable.woman_ears_2
            else -> R.drawable.woman_ears_0
        }

        else -> when (MainActivity.core?.heroLogic?.hero?.gender) {
            0 -> R.drawable.man_ears_0
            1 -> R.drawable.woman_ears_0
            else -> R.drawable.ic_void
        }
    }
}
