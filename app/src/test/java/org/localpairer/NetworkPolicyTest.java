package org.localpairer;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

import java.util.concurrent.atomic.AtomicBoolean;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class NetworkPolicyTest {
    @Test
    public void brokerWorkIsBlockedWithoutAnAllowedNetwork() {
        Context context = RuntimeEnvironment.getApplication();
        context.getSharedPreferences("org.localpairer.shared_preferences",
                Context.MODE_PRIVATE).edit().clear().commit();
        ActivityController<MainActivity> controller =
                Robolectric.buildActivity(MainActivity.class).setup();
        try {
            AtomicBoolean ran = new AtomicBoolean(false);
            NetworkPolicy.ensureCurrentAllowed(controller.get(),
                    () -> ran.set(true));
            assertFalse(ran.get());
        } finally {
            controller.pause().stop().destroy();
        }
    }

    @Test
    public void anExplicitlyAllowedNetworkRunsTheAction() {
        Context context = RuntimeEnvironment.getApplication();
        context.getSharedPreferences("org.localpairer.shared_preferences",
                Context.MODE_PRIVATE).edit().clear().commit();
        AllowedWifiNetworks.add(context, "Home", null);
        ActivityController<MainActivity> controller =
                Robolectric.buildActivity(MainActivity.class).setup();
        try {
            AtomicBoolean ran = new AtomicBoolean(false);
            NetworkPolicy.ensureAllowed(controller.get(), "Home", null,
                    () -> ran.set(true));
            assertTrue(ran.get());
        } finally {
            controller.pause().stop().destroy();
        }
    }
}
