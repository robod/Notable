package com.icechen1.notable.library.utils

import android.view.View

import com.google.android.material.snackbar.Snackbar
import com.icechen1.notable.library.R

/**
 * Shows the "Deleted" message with an Undo action, the same way on every screen.
 */
object UndoSnackbar {

    @JvmStatic
    fun show(root: View, onUndo: Runnable?, onTimeout: Runnable?) {
        val undone = booleanArrayOf(false)
        Snackbar.make(root, R.string.deleted_item, Snackbar.LENGTH_LONG)
            .setAction(R.string.undo) {
                undone[0] = true
                onUndo?.run()
            }
            .setCallback(object : Snackbar.Callback() {
                override fun onDismissed(snackbar: Snackbar, event: Int) {
                    if (!undone[0]) {
                        onTimeout?.run()
                    }
                    super.onDismissed(snackbar, event)
                }
            })
            .show()
    }
}
