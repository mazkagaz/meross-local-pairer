package org.localpairer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import android.content.Context;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class TlsPinStoreTest {
    @Test
    public void storesReadsAndClearsPins() {
        Context context = RuntimeEnvironment.getApplication();
        TlsPinStore.clearAll(context);
        assertNull(TlsPinStore.get(context, "host:2004"));

        TlsPinStore.store(context, "host:2004", "abcdef");
        assertEquals("abcdef", TlsPinStore.get(context, "host:2004"));

        TlsPinStore.clear(context, "host:2004");
        assertNull(TlsPinStore.get(context, "host:2004"));
    }

    @Test
    public void clearAllOnlyRemovesTlsPins() {
        Context context = RuntimeEnvironment.getApplication();
        context.getSharedPreferences("org.localpairer.shared_preferences",
                Context.MODE_PRIVATE).edit().putString("unrelated", "keep").commit();
        TlsPinStore.store(context, "host:2004", "abcdef");

        TlsPinStore.clearAll(context);

        assertNull(TlsPinStore.get(context, "host:2004"));
        assertEquals("keep", context.getSharedPreferences(
                "org.localpairer.shared_preferences", Context.MODE_PRIVATE)
                .getString("unrelated", null));
    }

    @Test
    public void emptyStoredPinIsTreatedAsAbsent() {
        Context context = RuntimeEnvironment.getApplication();
        context.getSharedPreferences("org.localpairer.shared_preferences",
                Context.MODE_PRIVATE).edit().putString("tls_pin_empty", "").commit();
        assertNull(TlsPinStore.get(context, "empty"));
    }
}
