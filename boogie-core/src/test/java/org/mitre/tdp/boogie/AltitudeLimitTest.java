package org.mitre.tdp.boogie;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class AltitudeLimitTest {

  @Test
  void pressureTakesFeetAndFlightLevelTakesHundreds() {
    assertAll(
        () -> assertEquals(new AltitudeLimit.Height(18_000.0, AltitudeReference.PRESSURE), AltitudeLimit.pressure(18_000.0)),
        () -> assertEquals(AltitudeLimit.pressure(18_000.0), AltitudeLimit.flightLevel(180.0)));
  }
}
