package kolmachikhin.alexander.epictodolist.ui

import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import kolmachikhin.alexander.epictodolist.R
import kolmachikhin.alexander.epictodolist.ui.animations.Animations
import kolmachikhin.alexander.epictodolist.util.ui.Clicks.set

abstract class Dialog<M> : UIFragment {

    protected lateinit var mainLayout: FrameLayout
    protected lateinit var buttonBack: ImageView
    protected var tvTitle: TextView? = null
    private var sideContentInitialized = false
    private var sideContentLeft = 0
    private var sideContentRight = 0

    var model: M? = null

    constructor(layoutRes: Int) : super(layoutRes, MainActivity.dialogContainer!!)

    constructor(layoutRes: Int, container: ViewGroup) : super(layoutRes, container)

    override fun findViews() {
        mainLayout = find(R.id.main_layout)
        tvTitle = find(R.id.title)
        buttonBack = find(R.id.button_back)
    }

    override fun start() {
        set(buttonBack) { closeDialog() }
        updateSideInsets()
        mainLayout.addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
            if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop) {
                updateSideInsets()
            }
        }
    }

    fun updateSideInsets() {
        val left = MainActivity.sideInsetLeft
        val right = MainActivity.sideInsetRight
        for (i in 0 until mainLayout.childCount) {
            val child = mainLayout.getChildAt(i)
            val params = child.layoutParams as? ViewGroup.MarginLayoutParams
            if (params != null &&
                params.width == ViewGroup.LayoutParams.MATCH_PARENT &&
                params.height != ViewGroup.LayoutParams.MATCH_PARENT
            ) {
                if (!sideContentInitialized) {
                    sideContentLeft = params.leftMargin
                    sideContentRight = params.rightMargin
                    sideContentInitialized = true
                }
                val newLeft = maxOf(sideContentLeft, left)
                val newRight = maxOf(sideContentRight, right)
                if (params.leftMargin != newLeft || params.rightMargin != newRight) {
                    params.leftMargin = newLeft
                    params.rightMargin = newRight
                    child.layoutParams = params
                }
            }
        }
    }

    open fun openDialog() {
        add()
        Animations.showView(mainLayout, null)
        MainActivity.ui!!.hideKeyboard()
        MainActivity.ui!!.fragmentStackMaster.add(this)
    }

    open fun closeDialog() {
        buttonBack.isClickable = false
        Animations.hideView(mainLayout) { this.remove() }
        MainActivity.ui!!.hideKeyboard()
    }
}
