package kolmachikhin.alexander.epictodolist.ui.challenges

import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import kolmachikhin.alexander.epictodolist.R
import kolmachikhin.alexander.epictodolist.database.challenges.ChallengeModel
import kolmachikhin.alexander.epictodolist.logic.Observer
import kolmachikhin.alexander.epictodolist.logic.challenges.ChallengesLogic
import kolmachikhin.alexander.epictodolist.storage.creator.learning.LearnMessageStorage
import kolmachikhin.alexander.epictodolist.storage.products.FeaturesStorage
import kolmachikhin.alexander.epictodolist.ui.MainActivity
import kolmachikhin.alexander.epictodolist.ui.UIFragment
import kolmachikhin.alexander.epictodolist.ui.animations.Animations
import kolmachikhin.alexander.epictodolist.ui.creator.CreatorLearnDialog.Companion.openIfNotLearned
import kolmachikhin.alexander.epictodolist.ui.drag.DragHelper.addDrag
import kolmachikhin.alexander.epictodolist.ui.drag.ModelOrderManager
import kolmachikhin.alexander.epictodolist.ui.products.LockedProductFragment.Companion.open
import kolmachikhin.alexander.epictodolist.util.ui.Clicks.set
import java.lang.ref.WeakReference

class ChallengesFragment(container: ViewGroup) :
    UIFragment(R.layout.challenges_fragment, container) {

    private val orderManager = ModelOrderManager<ChallengeModel>(context, "ChallengesFragment")
    private lateinit var buttonCreate: ImageView
    private lateinit var unlockContainer: FrameLayout
    private lateinit var rvContainer: FrameLayout
    private lateinit var challengesRVFragment: ChallengesRVFragment
    private var refreshListener: Observer.Listener<ChallengeModel>? = null

    override fun findViews() {
        buttonCreate = find(R.id.button_create)
        rvContainer = find(R.id.rv_container)
        unlockContainer = find(R.id.unlock_container)
    }

    override fun start() {
        set(buttonCreate) {
            ChallengeMakerDialog.open {}
        }

        if (MainActivity.core!!.productsLogic.isChallengesUnlocked) {
            setChallenges()
        } else {
            buttonCreate.visibility = View.GONE
            open(
                MainActivity.core!!.productsLogic.getFeature(FeaturesStorage.CHALLENGES_ID),
                unlockContainer,
            ) {
                if (MainActivity.core!!.productsLogic.isChallengesUnlocked) {
                    setChallenges()
                    unlockContainer.visibility = View.GONE
                    buttonCreate.visibility = View.VISIBLE
                }
            }
        }

        openIfNotLearned(LearnMessageStorage.CHALLENGES_FRAGMENT)
    }

    private fun setChallenges() {
        challengesRVFragment = ChallengesRVFragment(rvContainer)
        challengesRVFragment.list =
            orderManager.sorted(MainActivity.core!!.challengesLogic.getChallenges())
        challengesRVFragment.replace()
        addDrag(challengesRVFragment, orderManager)
        registerObserver()
    }

    private fun registerObserver() {
        refreshListener?.let { removeObserver(it) }
        val reference = WeakReference(this)
        val listener = Observer.Listener<ChallengeModel> { reference.get()?.refreshChallenges() }
        refreshListener = listener
        MainActivity.core!!.challengesLogic.observer
            .addListener(ChallengesLogic.CHALLENGE_CHECK_DAY, listener)
            .addListener(ChallengesLogic.CHALLENGE_DAY_COMPLETED, listener)
            .addListener(ChallengesLogic.CHALLENGE_COMPLETED, listener)
            .addListener(ChallengesLogic.CHALLENGE_FAILED, listener)
            .addListener(ChallengesLogic.CHALLENGE_DELETED, listener)
    }

    private fun removeObserver(listener: Observer.Listener<ChallengeModel>) {
        MainActivity.core?.challengesLogic?.observer
            ?.removeListener(ChallengesLogic.CHALLENGE_CHECK_DAY, listener)
        MainActivity.core?.challengesLogic?.observer
            ?.removeListener(ChallengesLogic.CHALLENGE_DAY_COMPLETED, listener)
        MainActivity.core?.challengesLogic?.observer
            ?.removeListener(ChallengesLogic.CHALLENGE_COMPLETED, listener)
        MainActivity.core?.challengesLogic?.observer
            ?.removeListener(ChallengesLogic.CHALLENGE_FAILED, listener)
        MainActivity.core?.challengesLogic?.observer
            ?.removeListener(ChallengesLogic.CHALLENGE_DELETED, listener)
    }

    private fun refreshChallenges() {
        if (!::challengesRVFragment.isInitialized) return
        challengesRVFragment.replaceList(
            orderManager.sorted(MainActivity.core!!.challengesLogic.getChallenges()),
        )
    }

    override fun remove() {
        refreshListener?.let { removeObserver(it) }
        refreshListener = null
        Animations.hideView(container) { super.remove() }
    }

    override fun replace() {
        Animations.hideView(container) { super.replace() }
    }

    override fun add() {
        super.add()
        Animations.showView(container, null)
    }
}
