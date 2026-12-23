package org.mitre.boogie.xml.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.mitre.tdp.boogie.MagneticVariation;

class MagneticVariationConverterTest {

  @Test
  void trueReferenceConvertsToZeroVariation() {
    assertEquals(MagneticVariation.ZERO, MagneticVariationConverter.INSTANCE.apply(MagVar.from("TRUE", 0.0)).orElseThrow());
  }

  @Test
  void eastIsPositiveAndWestNegativeLikeTheCoreVariation() {
    // A WEST 13 variation (e.g. New York) makes a 100 magnetic course 87 true.
    MagneticVariation west = MagneticVariationConverter.INSTANCE.apply(MagVar.from("WEST", 13.0)).orElseThrow();
    MagneticVariation east = MagneticVariationConverter.INSTANCE.apply(MagVar.from("EAST", 4.0)).orElseThrow();
    assertEquals(MagneticVariation.ofDegrees(-13.0), west);
    assertEquals(87.0, west.magneticToTrue(100.0), 1e-9);
    assertEquals(MagneticVariation.ofDegrees(4.0), east);
  }
}
