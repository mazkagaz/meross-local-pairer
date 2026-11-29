package org.localpairer;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class MerossUtilsTest {
    @Test
    public void recognizesMerossApNames() {
        assertTrue(MerossUtils.isMerossAp("Meross_AB_1234"));
        assertTrue(MerossUtils.isMerossAp("Meross_RS_chWF_1234"));
        assertFalse(MerossUtils.isMerossAp(null));
        assertFalse(MerossUtils.isMerossAp("Home"));
        assertFalse(MerossUtils.isMerossAp("Meross_"));
    }
}
