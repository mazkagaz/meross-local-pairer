package org.localpairer;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PairingSessionTest {
    @Test
    public void onlyTheLatestSessionIsCurrent() {
        long first = PairingSession.begin();
        assertTrue(PairingSession.isCurrent(first));

        long second = PairingSession.begin();
        assertFalse(PairingSession.isCurrent(first));
        assertTrue(PairingSession.isCurrent(second));
        assertFalse(PairingSession.isCurrent(0));
    }

    @Test
    public void invalidatingTheCurrentSessionRejectsIt() {
        long session = PairingSession.begin();
        PairingSession.invalidate(session);
        assertFalse(PairingSession.isCurrent(session));
    }
}
