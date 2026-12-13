package jp.m.multi.security;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class SessionActivityTest {
    @Test void backgroundWeatherRequestsDoNotExtendTwentyMinutes() {
        var activity = new SessionActivity(1200, 0);
        assertTrue(activity.accept("/weather/forecast", 900_000L));
        assertTrue(activity.accept("/weather/forecast", 1_199_999L));
        assertFalse(activity.accept("/academic/me", 1_200_000L));
    }

    @Test void interactingRestartsIdlePeriod() {
        var activity = new SessionActivity(1200, 0);
        assertTrue(activity.accept("/academic/me", 1_199_999L));
        assertTrue(activity.accept("/weather/forecast", 1_200_000L));
        assertFalse(activity.accept("/weather/forecast", 2_399_999L));
    }
}
