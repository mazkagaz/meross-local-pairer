package org.localpairer;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class UiLifecycleTest {
    public static class ViewFragment extends Fragment {
        @Nullable
        @Override
        public View onCreateView(@NonNull LayoutInflater inflater,
                                 @Nullable ViewGroup container,
                                 @Nullable Bundle savedInstanceState) {
            return new FrameLayout(requireContext());
        }
    }

    @Test
    public void callbackIsRejectedAfterDestroy() {
        ActivityController<FragmentActivity> controller =
                Robolectric.buildActivity(FragmentActivity.class).setup();
        Fragment fragment = new ViewFragment();
        controller.get().getSupportFragmentManager()
                .beginTransaction().add(fragment, "view").commitNow();

        assertTrue(UiLifecycle.isAlive(fragment));
        controller.destroy();
        assertFalse(UiLifecycle.isAlive(fragment));
    }

    @Test
    public void nullFragmentIsNotAlive() {
        assertFalse(UiLifecycle.isAlive(null));
    }
}
