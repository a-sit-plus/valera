package ui.presentation

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.saveable.listSaver
import io.github.aakira.napier.Napier

class PresentationSelectionGraphViewNavigationManager(
    initialStack: List<PresentationSelectionGraphViewNavigationAction>
) {
    private val navigationStack = mutableStateListOf<PresentationSelectionGraphViewNavigationAction>().apply {
        addAll(initialStack)
    }

    /**
     * pointing to the *next* action index
     */
    val selectionStack: List<PresentationSelectionGraphViewModelSelection>
        get() = navigationStack.fold(listOf<PresentationSelectionGraphViewModelSelection>()) { privateSelectionStack, it ->
            when (it) {
                PresentationSelectionGraphViewNavigationAction.PopSelection -> privateSelectionStack.subList(
                    0,
                    privateSelectionStack.lastIndex
                )

                PresentationSelectionGraphViewNavigationAction.PopSelectionsUntilConfirmationInclusive -> {
                    val latestContinueIndex = privateSelectionStack.lastIndexOf(
                        PresentationSelectionGraphViewModelSelection.ContinueWithSelection
                    )
                    if(latestContinueIndex == -1) {
                        privateSelectionStack
                    } else {
                        privateSelectionStack.subList(
                            0, privateSelectionStack.lastIndexOf(
                                PresentationSelectionGraphViewModelSelection.ContinueWithSelection
                            ).coerceAtLeast(0)
                        )
                    }
                }

                is PresentationSelectionGraphViewNavigationAction.PushSelection -> privateSelectionStack + it.action
            }
        }

    fun pushSelection(selection: PresentationSelectionGraphViewModelSelection) {
        // back and then continue are inverse, we want to be able to go back and verify our selections
        //  -> this inverse relation is the only reason for making this so complicated
        if (navigationStack.lastOrNull() == PresentationSelectionGraphViewNavigationAction.PopSelectionsUntilConfirmationInclusive && selection == PresentationSelectionGraphViewModelSelection.ContinueWithSelection) {
            navigationStack.removeLast()
        } else if(navigationStack.lastOrNull() != selection) {
            navigationStack.add(PresentationSelectionGraphViewNavigationAction.PushSelection(selection))
        }
    }

    fun popSelection() {
        navigationStack.add(PresentationSelectionGraphViewNavigationAction.PopSelection)
    }

    fun popSelectionsUntilConfirmationInclusive(onNoSuchElement: () -> Unit) {
        if(selectionStack.any { it is PresentationSelectionGraphViewModelSelection.ContinueWithSelection }) {
            navigationStack.add(PresentationSelectionGraphViewNavigationAction.PopSelectionsUntilConfirmationInclusive)
        } else {
            onNoSuchElement()
        }
    }

    companion object {
        val Saver = listSaver(
            save = { state ->
                state.navigationStack.toList().map { navigationAction ->
                    PresentationSelectionGraphViewNavigationAction.Saver.run {
                        save(navigationAction)!!.also {
                            Napier.d("Saving entry $navigationAction as $it")
                        }
                    }
                }
            },
            restore = { restoredStack ->
                PresentationSelectionGraphViewNavigationManager(restoredStack.map {
                    PresentationSelectionGraphViewNavigationAction.Saver.restore(it)!!.also { navigationAction ->
                        Napier.d("Restoring entry $it as $navigationAction")
                    }
                })
            }
        )
    }
}
