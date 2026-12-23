package ui.presentation

import androidx.compose.runtime.saveable.listSaver

sealed interface PresentationSelectionGraphViewNavigationAction {
    data class PushSelection(
        val action: PresentationSelectionGraphViewModelSelection
    ) : PresentationSelectionGraphViewNavigationAction

    data object PopSelection : PresentationSelectionGraphViewNavigationAction

    data object PopSelectionsUntilConfirmationInclusive : PresentationSelectionGraphViewNavigationAction

    companion object {
        val Saver = listSaver(
            save = { action ->
                when (action) {
                    PopSelection -> listOf(0)
                    PopSelectionsUntilConfirmationInclusive -> listOf(1)
                    is PushSelection -> listOf(
                        2,
                        PresentationSelectionGraphViewModelSelection.Saver.run {
                            save(action.action)!!
                        }
                    )
                }
            },
            restore = { data ->
                when (data[0] as Int) {
                    0 -> PopSelection
                    1 -> PopSelectionsUntilConfirmationInclusive
                    2 -> PushSelection(
                        PresentationSelectionGraphViewModelSelection.Saver.restore(data[1]) as PresentationSelectionGraphViewModelSelection
                    )

                    else -> error("Unknown NavigationAction")
                }
            }
        )
    }
}