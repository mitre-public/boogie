package org.mitre.tdp.boogie;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;

import org.junit.jupiter.api.Test;

class AltitudeLimitsTest {

  @Test
  void limitsAreHeightsOrSayWhyNot() {
    assertAll(
        () -> assertEquals(Optional.of(new AltitudeLimit.Height(0.0, AltitudeReference.AGL)), AltitudeLimit.ground().height()),
        () -> assertEquals(Optional.empty(), AltitudeLimit.none().height()),
        () -> assertTrue(AltitudeLimit.msl(18_000.0).known()),
        () -> assertTrue(AltitudeLimit.none().known(), "no limit is a known answer"),
        () -> assertFalse(AltitudeLimit.notSpecified().known()),
        () -> assertFalse(AltitudeLimit.byNotam().known()),
        () -> assertThrows(IllegalArgumentException.class, () -> AltitudeLimit.agl(Double.NaN)));
  }

  @Test
  void limitsInTheSameReferenceMustBeOrdered() {
    assertAll(
        () -> assertThrows(IllegalArgumentException.class, () -> AltitudeLimits.of(AltitudeLimit.agl(2_000.0), AltitudeLimit.agl(1_000.0))),
        () -> assertEquals(AltitudeLimit.agl(2_000.0), AltitudeLimits.of(AltitudeLimit.agl(2_000.0), AltitudeLimit.msl(1_000.0)).lower(),
            "different references cannot be ordered without terrain"),
        () -> assertEquals(AltitudeLimits.unknown(), AltitudeLimits.published(AltitudeLimit.msl(5_000.0), AltitudeLimit.msl(1_000.0)),
            "published limits that contradict each other are not specified"),
        () -> assertEquals(AltitudeLimits.of(AltitudeLimit.byNotam(), AltitudeLimit.msl(18_000.0)),
            AltitudeLimits.published(AltitudeLimit.byNotam(), AltitudeLimit.msl(18_000.0))));
  }

  @Test
  void knownOnlyWhenBothSidesAre() {
    assertAll(
        () -> assertTrue(AltitudeLimits.of(AltitudeLimit.ground(), AltitudeLimit.none()).known()),
        () -> assertFalse(AltitudeLimits.of(AltitudeLimit.byNotam(), AltitudeLimit.msl(18_000.0)).known()),
        () -> assertFalse(AltitudeLimits.unknown().known()));
  }

  @Test
  void airspacesCarryTheirLimits() {
    AltitudeLimits limits = AltitudeLimits.of(AltitudeLimit.agl(700.0), AltitudeLimit.msl(12_000.0));
    Airspace airspace = Airspace.builder().altitudeLimits(limits).build();
    assertAll(
        () -> assertEquals(limits, airspace.altitudeLimits()),
        () -> assertEquals(limits, Airspace.record("datum", airspace).altitudeLimits()),
        () -> assertEquals(AltitudeLimits.unknown(), Airspace.builder().build().altitudeLimits()),
        () -> assertThrows(NullPointerException.class, () -> Airspace.builder().altitudeLimits(null)));
  }
}
