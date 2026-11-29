package org.localpairer;

import static org.junit.Assert.assertNotNull;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class PairActivityTest {
    @Test
    public void pairActivityStartsAndStops() {
        ActivityController<PairActivity> controller =
                Robolectric.buildActivity(PairActivity.class).setup();
        try {
            assertNotNull(controller.get().findViewById(R.id.toolbar));
        } finally {
            controller.pause().stop().destroy();
        }
    }

    @Test
    public void blePairActivityStartsAndStops() {
        ActivityController<BlePairActivity> controller =
                Robolectric.buildActivity(BlePairActivity.class).setup();
        try {
            assertNotNull(controller.get());
        } finally {
            controller.pause().stop().destroy();
        }
    }
}
