package com.icechen1.notable.library.utils;

import android.view.View;

import com.google.android.material.snackbar.Snackbar;
import com.icechen1.notable.library.R;

/**
 * Shows the "Deleted" message with an Undo action, the same way on every screen.
 */
public final class UndoSnackbar {

    private UndoSnackbar() {
    }

    public static void show(final View root, final Runnable onUndo, final Runnable onTimeout) {
        final boolean[] undone = {false};
        Snackbar.make(root, R.string.deleted_item, Snackbar.LENGTH_LONG)
                .setAction(R.string.undo, new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        undone[0] = true;
                        if (onUndo != null) {
                            onUndo.run();
                        }
                    }
                })
                .setCallback(new Snackbar.Callback() {
                    @Override
                    public void onDismissed(Snackbar snackbar, int event) {
                        if (!undone[0] && onTimeout != null) {
                            onTimeout.run();
                        }
                        super.onDismissed(snackbar, event);
                    }
                })
                .show();
    }
}
