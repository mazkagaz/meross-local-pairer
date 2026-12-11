package org.localpairer.ui.fragments.pair;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import android.content.Context;
import android.view.ContextThemeWrapper;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;

import com.google.android.material.textfield.TextInputLayout;

import org.localpairer.R;

import org.junit.Test;
import org.robolectric.RuntimeEnvironment;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class ConfigureMqttFragmentTest {
    @Test
    public void customUserKeyIsMaskedByDefault() {
        Context context = new ContextThemeWrapper(
                RuntimeEnvironment.getApplication(), R.style.AppTheme);
        View view = LayoutInflater.from(context)
                .inflate(R.layout.fragment_mqtt_config, null);
        TextInputLayout key = view.findViewById(R.id.customMqttKey);
        org.junit.Assert.assertNotNull(key);
        org.junit.Assert.assertNotNull(key.getEditText());
        org.junit.Assert.assertEquals(InputType.TYPE_CLASS_TEXT
                        | InputType.TYPE_TEXT_VARIATION_PASSWORD,
                key.getEditText().getInputType());
    }

    @Test
    public void probeErrorsDistinguishTlsAndMqttFailures() {
        org.junit.Assert.assertNotNull(ConfigureMqttFragment.probeError(
                org.localpairer.TlsProbe.Result.NOT_TLS));
        org.junit.Assert.assertNotNull(ConfigureMqttFragment.probeError(
                org.localpairer.TlsProbe.Result.NOT_MQTT));
        org.junit.Assert.assertNull(ConfigureMqttFragment.probeError(
                org.localpairer.TlsProbe.Result.OK));
    }

    @Test
    public void apiPinTakesPrecedenceOverTheMqttPin() {
        assertEquals("api", ConfigureMqttFragment.resolveExpectedPin("api", "mqtt"));
        assertEquals("mqtt", ConfigureMqttFragment.resolveExpectedPin(null, "mqtt"));
        assertNull(ConfigureMqttFragment.resolveExpectedPin(null, null));
    }
}
