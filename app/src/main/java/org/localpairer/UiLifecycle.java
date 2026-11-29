package org.localpairer;

import android.app.Activity;

import androidx.fragment.app.Fragment;

/** Guards asynchronous UI callbacks after a fragment is detached. */
public final class UiLifecycle {
    private UiLifecycle() {
    }

    public static boolean isAlive(Fragment fragment) {
        return fragment != null
                && fragment.isAdded()
                && fragment.getView() != null
                && fragment.getContext() != null;
    }

    public static void runOnUi(Fragment fragment, Runnable action) {
        if (!isAlive(fragment)) {
            return;
        }
        Activity activity = fragment.getActivity();
        if (activity == null) {
            return;
        }
        activity.runOnUiThread(() -> {
            if (isAlive(fragment)) {
                action.run();
            }
        });
    }
}
